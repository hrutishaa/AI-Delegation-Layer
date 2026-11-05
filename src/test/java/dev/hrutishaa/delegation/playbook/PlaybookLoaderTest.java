package dev.hrutishaa.delegation.playbook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.hrutishaa.delegation.config.DelegationProperties;
import dev.hrutishaa.delegation.support.RuntimeHarness;
import dev.hrutishaa.delegation.tool.ToolRegistry;
import dev.hrutishaa.delegation.tool.impl.BriefComposeTool;
import dev.hrutishaa.delegation.tool.impl.CodeLookupTool;
import dev.hrutishaa.delegation.tool.impl.CodeReviewTool;
import dev.hrutishaa.delegation.tool.impl.KnowledgeCiteTool;
import dev.hrutishaa.delegation.tool.impl.KnowledgeSearchTool;
import dev.hrutishaa.delegation.tool.impl.TicketClassifyTool;
import dev.hrutishaa.delegation.tool.impl.TicketDraftReplyTool;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.hrutishaa.delegation.corpus.CorpusStore;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PlaybookLoaderTest {

    @Test
    void loadsShippedYamlPlaybooks() {
        Playbook research = RuntimeHarness.shipped("research.yaml");
        Playbook coding = RuntimeHarness.shipped("coding.yaml");
        Playbook triage = RuntimeHarness.shipped("support-triage.yaml");

        assertThat(research.id()).isEqualTo("research");
        assertThat(research.taskType()).isEqualTo("research");
        assertThat(research.goal()).contains("cite");
        assertThat(research.toolsAllowed()).containsExactly("knowledge.search", "knowledge.cite", "brief.compose");
        assertThat(research.steps()).extracting(PlaybookStep::id).containsExactly("retrieve", "cite", "compose");
        assertThat(research.steps().getFirst().args()).containsEntry("query", "{{input.question}}");
        assertThat(research.stopConditions()).extracting(StopCondition::type)
                .containsExactly(
                        StopConditionType.MAX_STEPS,
                        StopConditionType.EMPTY_RESULT,
                        StopConditionType.SIGNAL,
                        StopConditionType.TOOL_ERROR,
                        StopConditionType.TOOL_DENIED);

        assertThat(coding.toolsAllowed()).containsExactly("code.lookup", "code.review");
        assertThat(triage.id()).isEqualTo("support-triage");
        assertThat(triage.stopConditions()).filteredOn(condition -> "needs.escalation".equals(condition.signal()))
                .singleElement()
                .extracting(StopCondition::action)
                .isEqualTo(StopAction.HALT);
    }

    @Test
    void loadsJsonPlaybook() {
        Playbook playbook = RuntimeHarness.load("mini.json", """
                {
                  "id": "mini",
                  "name": "Mini",
                  "taskType": "research",
                  "version": "1",
                  "goal": "Show that JSON playbooks load.",
                  "toolsAllowed": ["demo.work"],
                  "inputs": [{"name": "question", "required": true, "description": "Question"}],
                  "steps": [{
                    "id": "only",
                    "instruction": "Run the only step.",
                    "tool": "demo.work",
                    "required": true,
                    "args": {"note": "{{input.question}}"}
                  }],
                  "stopConditions": [
                    {"type": "max_steps", "maxSteps": 2, "action": "halt"},
                    {"type": "goal_satisfied", "signal": "demo.done", "action": "complete"}
                  ]
                }
                """);

        assertThat(playbook.id()).isEqualTo("mini");
        assertThat(playbook.steps()).singleElement().extracting(PlaybookStep::tool).isEqualTo("demo.work");
        assertThat(playbook.stopConditions()).extracting(StopCondition::type)
                .contains(StopConditionType.SIGNAL);
    }

    @Test
    void loadsYamlExtension() {
        Playbook playbook = RuntimeHarness.load("mini.yml", minimal("mini-yml", "demo.work"));
        assertThat(playbook.id()).isEqualTo("mini-yml");
    }

    @Test
    void rejectsUnknownExtension() {
        assertThatThrownBy(() -> RuntimeHarness.load("notes.txt", "id: mini"))
                .isInstanceOf(PlaybookException.class)
                .hasMessageContaining("must end in");
    }

    @Test
    void rejectsMalformedYaml() {
        assertThatThrownBy(() -> RuntimeHarness.load("bad.yaml", "id: ["))
                .isInstanceOf(PlaybookException.class)
                .hasMessageContaining("Could not read");
    }

    @Test
    void rejectsUnknownProperty() {
        assertThatThrownBy(() -> RuntimeHarness.load("extra.yaml", minimal("extra", "demo.work") + "owner: someone\n"))
                .isInstanceOf(PlaybookException.class)
                .hasMessageContaining("Could not read");
    }

    @Test
    void rejectsMissingGoal() {
        String yaml = """
                id: sample
                name: Sample
                taskType: research
                version: "1"
                toolsAllowed:
                  - demo.work
                steps:
                  - id: only
                    instruction: Run it.
                    tool: demo.work
                    required: true
                stopConditions:
                  - type: max_steps
                    maxSteps: 1
                    action: halt
                """;
        assertThatThrownBy(() -> RuntimeHarness.load("sample.yaml", yaml))
                .isInstanceOf(PlaybookException.class)
                .hasMessageContaining("goal is required");
    }

    @Test
    void rejectsDuplicateStepIds() {
        String yaml = """
                id: sample
                name: Sample
                taskType: research
                version: "1"
                goal: Do the work.
                toolsAllowed:
                  - demo.work
                steps:
                  - id: only
                    instruction: Run it.
                    tool: demo.work
                    required: true
                  - id: only
                    instruction: Run it again.
                    tool: demo.work
                    required: true
                stopConditions:
                  - type: max_steps
                    maxSteps: 2
                    action: halt
                """;
        assertThatThrownBy(() -> RuntimeHarness.load("sample.yaml", yaml))
                .isInstanceOf(PlaybookException.class)
                .hasMessageContaining("duplicate step id 'only'");
    }

    @Test
    void rejectsStepToolOutsideAllowlist() {
        String yaml = """
                id: sample
                name: Sample
                taskType: research
                version: "1"
                goal: Do the work.
                toolsAllowed:
                  - demo.work
                steps:
                  - id: only
                    instruction: Run a tool the playbook did not allow.
                    tool: demo.other
                    required: true
                stopConditions:
                  - type: max_steps
                    maxSteps: 1
                    action: halt
                """;
        assertThatThrownBy(() -> RuntimeHarness.load("sample.yaml", yaml))
                .isInstanceOf(PlaybookException.class)
                .hasMessageContaining("is not on the allowlist");
    }

    @Test
    void rejectsForwardReferenceAndBadStopCondition() {
        assertThatThrownBy(() -> RuntimeHarness.load("forward.yaml", """
                id: sample
                name: Sample
                taskType: research
                version: "1"
                goal: Do the work.
                toolsAllowed:
                  - demo.work
                inputs:
                  - name: question
                    required: true
                steps:
                  - id: first
                    instruction: Read the later step.
                    tool: demo.work
                    required: true
                    args:
                      note: "{{steps.second.note}}"
                  - id: second
                    instruction: Produce a note.
                    tool: demo.work
                    required: true
                stopConditions:
                  - type: max_steps
                    maxSteps: 2
                    action: halt
                """))
                .isInstanceOf(PlaybookException.class)
                .hasMessageContaining("before that step has run");

        assertThatThrownBy(() -> RuntimeHarness.load("complete-budget.yaml", """
                id: sample
                name: Sample
                taskType: research
                version: "1"
                goal: Do the work.
                toolsAllowed:
                  - demo.work
                steps:
                  - id: only
                    instruction: Run it.
                    tool: demo.work
                    required: true
                stopConditions:
                  - type: max_steps
                    maxSteps: 1
                    action: complete
                """))
                .isInstanceOf(PlaybookException.class)
                .hasMessageContaining("max_steps action must be halt");
    }

    @Test
    void rejectsDuplicatePlaybookIds() {
        Playbook first = RuntimeHarness.load("one.yaml", minimal("same", "demo.work"));
        Playbook second = RuntimeHarness.load("two.yaml", minimal("same", "demo.work"));
        Map<String, Playbook> indexed = new LinkedHashMap<>();
        PlaybookCatalog.register(indexed, "one.yaml", first);
        assertThatThrownBy(() -> PlaybookCatalog.register(indexed, "two.yaml", second))
                .isInstanceOf(PlaybookException.class)
                .hasMessageContaining("duplicate playbook id 'same'");
    }

    @Test
    void catalogLoadsOnlyTheShippedPlaybooksAndTheirToolsExist() {
        PlaybookCatalog catalog = new PlaybookCatalog(new PlaybookLoader(), new DelegationProperties(null, null));
        assertThat(catalog.ids()).containsExactly("coding", "research", "support-triage");

        CorpusStore corpus = new CorpusStore(new ObjectMapper());
        ToolRegistry registry = new ToolRegistry(List.of(
                new KnowledgeSearchTool(corpus),
                new KnowledgeCiteTool(),
                new BriefComposeTool(),
                new CodeLookupTool(corpus),
                new CodeReviewTool(),
                new TicketClassifyTool(),
                new TicketDraftReplyTool()));
        catalog.assertToolsRegistered(registry);
    }

    private static String minimal(String id, String tool) {
        return """
                id: %s
                name: Sample
                taskType: research
                version: "1"
                goal: Do the work.
                toolsAllowed:
                  - %s
                steps:
                  - id: only
                    instruction: Run it.
                    tool: %s
                    required: true
                stopConditions:
                  - type: max_steps
                    maxSteps: 1
                    action: halt
                """.formatted(id, tool, tool);
    }
}
