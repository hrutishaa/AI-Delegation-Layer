package dev.hrutishaa.delegation.runtime;

import static org.assertj.core.api.Assertions.assertThat;

import dev.hrutishaa.delegation.audit.AuditEntry;
import dev.hrutishaa.delegation.audit.AuditKind;
import dev.hrutishaa.delegation.playbook.Playbook;
import dev.hrutishaa.delegation.support.CountingTool;
import dev.hrutishaa.delegation.support.RuntimeHarness;
import dev.hrutishaa.delegation.tool.Tool;
import dev.hrutishaa.delegation.tool.ToolResult;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StopConditionTest {

    private static AgentRuntime real;

    @BeforeAll
    static void loadRealTools() {
        real = RuntimeHarness.realTools();
    }

    @Test
    void maxStepsStopsBeforeTheNextStep() {
        CountingTool work = doneTool();
        Playbook playbook = RuntimeHarness.load("budget.yaml", twoSteps(1));

        RunResult result = RuntimeHarness.runtime((playbook1, step, state) -> "demo.work", work)
                .run(playbook, Map.of(), "run-budget");

        assertThat(work.calls()).isEqualTo(1);
        assertThat(result.status()).isEqualTo(RunStatus.HALTED);
        assertThat(result.reason()).contains("max_steps reached (1/1)");
        assertThat(result.audit().getFirst().timestamp()).isEqualTo(RuntimeHarness.CLOCK.instant());
    }

    @Test
    void budgetThatFitsThePlaybookStillCompletesOnTheGoalSignal() {
        SecondCallSignals work = new SecondCallSignals();
        Playbook playbook = RuntimeHarness.load("budget-fits.yaml", twoSteps(2));

        RunResult result = RuntimeHarness.runtime((playbook1, step, state) -> "demo.work", work)
                .run(playbook, Map.of(), "run-fits");

        assertThat(work.calls()).isEqualTo(2);
        assertThat(result.status()).isEqualTo(RunStatus.COMPLETED);
        assertThat(result.reason()).contains("goal signal 'work.done'");
    }

    @Test
    void toolErrorHaltsBeforeLaterSteps() {
        CountingTool work = new CountingTool(
                "demo.work",
                "Do a unit of work.",
                ToolResult.fail("boom"));
        Playbook playbook = RuntimeHarness.load("error.yaml", twoSteps(4));

        RunResult result = RuntimeHarness.runtime((playbook1, step, state) -> "demo.work", work)
                .run(playbook, Map.of(), "run-error");

        assertThat(work.calls()).isEqualTo(1);
        assertThat(result.status()).isEqualTo(RunStatus.HALTED);
        assertThat(result.reason()).contains("tool error: boom");
        assertThat(result.audit()).extracting(AuditEntry::kind).contains(AuditKind.TOOL_ERROR);
    }

    @Test
    void goalSignalCompletesBeforeALaterStep() {
        CountingTool first = new CountingTool(
                "demo.first",
                "Finish the goal.",
                ToolResult.ok(Map.of("ok", true), List.of("work.done"), "done"));
        CountingTool second = new CountingTool(
                "demo.second",
                "Should not run.",
                ToolResult.ok(Map.of("ok", true), List.of(), "late"));
        Playbook playbook = RuntimeHarness.load("goal.yaml", """
                id: goal
                name: Goal
                taskType: research
                version: "1"
                goal: Stop when the goal signal is present.
                toolsAllowed:
                  - demo.first
                  - demo.second
                steps:
                  - id: first
                    instruction: Produce the goal signal.
                    tool: demo.first
                    required: true
                  - id: second
                    instruction: This step is past the goal.
                    tool: demo.second
                    required: true
                stopConditions:
                  - type: signal
                    signal: work.done
                    action: complete
                  - type: max_steps
                    maxSteps: 5
                    action: halt
                """);

        RunResult result = RuntimeHarness.runtime(
                (loaded, step, state) -> step.tool(), first, second).run(playbook, Map.of(), "run-goal");

        assertThat(first.calls()).isEqualTo(1);
        assertThat(second.calls()).isZero();
        assertThat(result.status()).isEqualTo(RunStatus.COMPLETED);
        assertThat(result.reason()).isEqualTo("goal signal 'work.done'");
    }

    @Test
    void missingGoalSignalHaltsAfterTheSteps() {
        CountingTool work = new CountingTool(
                "demo.work",
                "Do a unit of work.",
                ToolResult.ok(Map.of("ok", true), List.of(), "partial"));
        Playbook playbook = RuntimeHarness.load("no-goal.yaml", """
                id: no-goal
                name: No goal
                taskType: research
                version: "1"
                goal: Require a goal signal.
                toolsAllowed:
                  - demo.work
                steps:
                  - id: only
                    instruction: Run without emitting the goal.
                    tool: demo.work
                    required: true
                stopConditions:
                  - type: max_steps
                    maxSteps: 3
                    action: halt
                  - type: signal
                    signal: work.done
                    action: complete
                """);

        RunResult result = RuntimeHarness.runtime((loaded, step, state) -> "demo.work", work)
                .run(playbook, Map.of(), "run-no-goal");

        assertThat(work.calls()).isEqualTo(1);
        assertThat(result.status()).isEqualTo(RunStatus.HALTED);
        assertThat(result.reason()).contains("without a goal signal");
    }

    @Test
    void emptyRetrievalHaltsTheResearchPlaybook() {
        Playbook research = RuntimeHarness.shipped("research.yaml");

        RunResult result = real.run(
                research,
                Map.of("question", "xylophone quasar nebula"),
                "run-empty");

        assertThat(result.status()).isEqualTo(RunStatus.HALTED);
        assertThat(result.reason()).contains("empty result at steps.retrieve.passages");
        assertThat(tools(result)).contains("knowledge.search").doesNotContain("knowledge.cite", "brief.compose");
    }

    @Test
    void researchGoalCompletesWithABrief() {
        Playbook research = RuntimeHarness.shipped("research.yaml");

        RunResult result = real.run(
                research,
                Map.of("question", "How does a playbook stop a run?"),
                "run-research");

        assertThat(result.status()).isEqualTo(RunStatus.COMPLETED);
        assertThat(result.reason()).contains("brief.composed");
        assertThat(tools(result)).contains("knowledge.search", "knowledge.cite", "brief.compose");
        assertThat(step(result, "compose").get("brief").toString()).contains("stop");
    }

    @Test
    void criticalTicketHaltsBeforeAReplyIsDrafted() {
        Playbook triage = RuntimeHarness.shipped("support-triage.yaml");

        RunResult result = real.run(
                triage,
                Map.of("ticket", "Production is down for all customers and we have data loss"),
                "run-sev1");

        assertThat(result.status()).isEqualTo(RunStatus.HALTED);
        assertThat(result.reason()).contains("needs.escalation");
        assertThat(tools(result)).contains("ticket.classify").doesNotContain("ticket.draft_reply");
        assertThat(step(result, "classify")).containsEntry("priority", "critical");
    }

    private static CountingTool doneTool() {
        return new CountingTool(
                "demo.work",
                "Do a unit of work.",
                ToolResult.ok(Map.of("ok", true), List.of("work.done"), "done"));
    }

    private static String twoSteps(int maxSteps) {
        return """
                id: budget
                name: Budget
                taskType: research
                version: "1"
                goal: Respect the step budget.
                toolsAllowed:
                  - demo.work
                steps:
                  - id: first
                    instruction: Do the first unit of work.
                    tool: demo.work
                    required: true
                  - id: second
                    instruction: Do the second unit of work.
                    tool: demo.work
                    required: true
                stopConditions:
                  - type: max_steps
                    maxSteps: %d
                    action: halt
                  - type: signal
                    signal: work.done
                    action: complete
                  - type: tool_error
                    action: halt
                """.formatted(maxSteps);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> step(RunResult result, String id) {
        Map<String, Object> steps = (Map<String, Object>) result.output().get("steps");
        return (Map<String, Object>) steps.get(id);
    }

    private static List<String> tools(RunResult result) {
        return result.audit().stream().map(AuditEntry::tool).toList();
    }

    private static final class SecondCallSignals implements Tool {
        private int calls;

        @Override
        public String name() {
            return "demo.work";
        }

        @Override
        public String description() {
            return "Emit the goal signal on the second call.";
        }

        @Override
        public ToolResult invoke(Map<String, Object> arguments) {
            calls++;
            List<String> signals = calls == 2 ? List.of("work.done") : List.of();
            return ToolResult.ok(Map.of("call", calls), signals, "call " + calls);
        }

        int calls() {
            return calls;
        }
    }
}
