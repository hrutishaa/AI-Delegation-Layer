package dev.hrutishaa.delegation.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.hrutishaa.delegation.audit.AuditEntry;
import dev.hrutishaa.delegation.audit.AuditKind;
import dev.hrutishaa.delegation.playbook.Playbook;
import dev.hrutishaa.delegation.runtime.AgentRuntime;
import dev.hrutishaa.delegation.runtime.AgentState;
import dev.hrutishaa.delegation.runtime.PlaybookToolSelector;
import dev.hrutishaa.delegation.runtime.RunResult;
import dev.hrutishaa.delegation.runtime.RunStatus;
import dev.hrutishaa.delegation.runtime.ToolSelector;
import dev.hrutishaa.delegation.support.CountingTool;
import dev.hrutishaa.delegation.support.RuntimeHarness;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ToolAllowlistTest {

    @Test
    void guardRejectsBlankDisallowedAndUnregisteredTools() {
        Playbook playbook = RuntimeHarness.load("guard.yaml", """
                id: guard
                name: Guard
                taskType: research
                version: "1"
                goal: Exercise the guard.
                toolsAllowed:
                  - demo.work
                  - demo.missing
                steps:
                  - id: only
                    instruction: Run the registered tool.
                    tool: demo.work
                    required: true
                stopConditions:
                  - type: max_steps
                    maxSteps: 2
                    action: halt
                """);
        ToolRegistry registry = new ToolRegistry(List.of(worker("demo.work")));
        ToolGuard guard = new ToolGuard(registry);

        guard.check(playbook, "demo.work");

        assertThatThrownBy(() -> guard.check(playbook, " "))
                .isInstanceOf(ToolNotAllowedException.class)
                .extracting(ex -> ((ToolNotAllowedException) ex).reason())
                .isEqualTo(ToolNotAllowedException.Reason.BLANK);
        assertThatThrownBy(() -> guard.check(playbook, "ticket.classify"))
                .isInstanceOf(ToolNotAllowedException.class)
                .hasMessageContaining("not on the allowlist")
                .extracting(ex -> ((ToolNotAllowedException) ex).reason())
                .isEqualTo(ToolNotAllowedException.Reason.NOT_ON_ALLOWLIST);
        assertThatThrownBy(() -> guard.check(playbook, "demo.missing"))
                .isInstanceOf(ToolNotAllowedException.class)
                .extracting(ex -> ((ToolNotAllowedException) ex).reason())
                .isEqualTo(ToolNotAllowedException.Reason.NOT_REGISTERED);
    }

    @Test
    void runtimeDoesNotInvokeAToolTheSelectorPicksOutsideTheAllowlist() {
        CountingTool allowed = worker("demo.work");
        CountingTool secret = worker("ticket.classify");
        AgentRuntime runtime = RuntimeHarness.runtime(selector("ticket.classify"), allowed, secret);
        Playbook playbook = RuntimeHarness.load("rogue.yaml", """
                id: rogue
                name: Rogue
                taskType: research
                version: "1"
                goal: Stay inside the allowlist.
                toolsAllowed:
                  - demo.work
                steps:
                  - id: first
                    instruction: Do the work.
                    tool: demo.work
                    required: true
                  - id: second
                    instruction: Do more work.
                    tool: demo.work
                    required: true
                stopConditions:
                  - type: max_steps
                    maxSteps: 4
                    action: halt
                  - type: tool_denied
                    action: halt
                """);

        RunResult result = runtime.run(playbook, Map.of(), "run-rogue");

        assertThat(secret.calls()).isZero();
        assertThat(allowed.calls()).isZero();
        assertThat(result.status()).isEqualTo(RunStatus.HALTED);
        assertThat(result.reason()).contains("tool denied");
        assertThat(result.audit()).extracting(AuditEntry::kind)
                .contains(AuditKind.DECISION, AuditKind.TOOL_DENIED, AuditKind.STOP);
        assertThat(result.audit()).filteredOn(entry -> entry.kind() == AuditKind.DECISION)
                .allSatisfy(entry -> assertThat(entry.detail()).containsEntry("allowlisted", false));
        assertThat(result.audit()).filteredOn(entry -> entry.kind() == AuditKind.TOOL_DENIED)
                .singleElement()
                .extracting(entry -> entry.detail().get("reason"))
                .isEqualTo("NOT_ON_ALLOWLIST");
    }

    @Test
    void runtimeDeniesAnAllowlistedToolThatIsNotRegistered() {
        CountingTool other = worker("demo.other");
        AgentRuntime runtime = RuntimeHarness.runtime(selector("demo.missing"), other);
        Playbook playbook = RuntimeHarness.load("missing.yaml", playbook("missing", "demo.missing", "demo.missing", true, true));

        RunResult result = runtime.run(playbook, Map.of(), "run-missing");

        assertThat(other.calls()).isZero();
        assertThat(result.status()).isEqualTo(RunStatus.HALTED);
        assertThat(result.reason()).contains("not registered");
        assertThat(result.audit()).extracting(AuditEntry::kind).contains(AuditKind.TOOL_DENIED);
        assertThat(result.audit()).extracting(AuditEntry::kind).doesNotContain(AuditKind.TOOL_RESULT);
    }

    @Test
    void requiredStepStopsEvenWithoutAToolDeniedCondition() {
        CountingTool allowed = worker("demo.work");
        CountingTool secret = worker("ticket.classify");
        AgentRuntime runtime = RuntimeHarness.runtime(selector("ticket.classify"), allowed, secret);
        Playbook playbook = RuntimeHarness.load("required.yaml", playbook("required", "demo.work", "demo.work", true, false));

        RunResult result = runtime.run(playbook, Map.of(), "run-required");

        assertThat(secret.calls()).isZero();
        assertThat(allowed.calls()).isZero();
        assertThat(result.status()).isEqualTo(RunStatus.HALTED);
        assertThat(result.reason()).contains("required step 'only'");
    }

    @Test
    void optionalDenialDoesNotBlockALaterAllowlistedStep() {
        CountingTool allowed = worker("demo.work");
        CountingTool secret = worker("ticket.classify");
        ToolSelector selector = (playbook, step, state) -> "skip".equals(step.id()) ? "ticket.classify" : "demo.work";
        AgentRuntime runtime = RuntimeHarness.runtime(selector, allowed, secret);
        Playbook playbook = RuntimeHarness.load("optional.yaml", """
                id: optional
                name: Optional
                taskType: research
                version: "1"
                goal: Continue after an optional denial.
                toolsAllowed:
                  - demo.work
                steps:
                  - id: skip
                    instruction: This step may be denied.
                    tool: demo.work
                    required: false
                  - id: keep
                    instruction: This step must still run.
                    tool: demo.work
                    required: true
                stopConditions:
                  - type: max_steps
                    maxSteps: 4
                    action: halt
                  - type: signal
                    signal: demo.done
                    action: complete
                """);

        RunResult result = runtime.run(playbook, Map.of(), "run-optional");

        assertThat(secret.calls()).isZero();
        assertThat(allowed.calls()).isEqualTo(1);
        assertThat(result.status()).isEqualTo(RunStatus.COMPLETED);
        assertThat(result.reason()).contains("demo.done");
    }

    @Test
    void autoSelectionStaysInsideTheAllowlist() {
        CountingTool search = new CountingTool(
                "knowledge.search",
                "Search the knowledge base for passages relevant to a query.",
                ToolResult.ok(Map.of("ok", true), List.of(), "searched"));
        CountingTool cite = new CountingTool(
                "knowledge.cite",
                "Format citations from passages that were already retrieved.",
                ToolResult.ok(Map.of("ok", true), List.of(), "cited"));
        CountingTool draft = new CountingTool(
                "ticket.draft_reply",
                "Draft a support reply from a classification. Refuses critical tickets.",
                ToolResult.ok(Map.of("ok", true), List.of(), "drafted"));
        ToolRegistry registry = new ToolRegistry(List.of(search, cite, draft));
        PlaybookToolSelector selector = new PlaybookToolSelector(registry);
        Playbook playbook = RuntimeHarness.load("choose.yaml", """
                id: choose
                name: Choose
                taskType: research
                version: "1"
                goal: Pick only an allowlisted tool.
                toolsAllowed:
                  - knowledge.search
                  - knowledge.cite
                steps:
                  - id: pick
                    instruction: Draft a ticket reply for the customer.
                    tool: auto
                    required: true
                stopConditions:
                  - type: max_steps
                    maxSteps: 2
                    action: halt
                  - type: tool_denied
                    action: halt
                """);

        String selected = selector.select(playbook, playbook.steps().getFirst(), new AgentState(Map.of()));
        RunResult result = RuntimeHarness.runtime(registry, selector).run(playbook, Map.of(), "run-auto");

        assertThat(selected).isEqualTo("knowledge.search");
        assertThat(search.calls()).isEqualTo(1);
        assertThat(cite.calls()).isZero();
        assertThat(draft.calls()).isZero();
        assertThat(result.audit()).filteredOn(entry -> entry.tool() != null)
                .allSatisfy(entry -> assertThat(entry.tool()).isIn("knowledge.search", "knowledge.cite"));
    }

    private static ToolSelector selector(String toolName) {
        return (playbook, step, state) -> toolName;
    }

    private static CountingTool worker(String name) {
        return new CountingTool(
                name,
                "Demo tool " + name,
                ToolResult.ok(Map.of("ok", true), List.of("demo.done"), "done"));
    }

    private static String playbook(String id, String allowed, String tool, boolean required, boolean denyStop) {
        String denial = denyStop ? """
                  - type: tool_denied
                    action: halt
                """ : "";
        return """
                id: %s
                name: Sample
                taskType: research
                version: "1"
                goal: Exercise the allowlist.
                toolsAllowed:
                  - %s
                steps:
                  - id: only
                    instruction: Run the step.
                    tool: %s
                    required: %s
                stopConditions:
                  - type: max_steps
                    maxSteps: 3
                    action: halt
                  - type: signal
                    signal: demo.done
                    action: complete
                %s""".formatted(id, allowed, tool, required, denial);
    }
}
