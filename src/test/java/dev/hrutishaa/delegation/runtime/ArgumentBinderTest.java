package dev.hrutishaa.delegation.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ArgumentBinderTest {

    @Test
    void preservesObjectsForWholeTemplatesAndLeavesLiteralsAlone() {
        AgentState state = new AgentState(Map.of("question", "hello"));
        state.recordSuccess("retrieve", Map.of("passages", List.of("a", "b")), List.of("retrieval.hit"));

        Map<String, Object> bound = new ArgumentBinder().bind(Map.of(
                "query", "{{input.question}}",
                "passages", "{{steps.retrieve.passages}}",
                "limit", 3,
                "note", "prefix {{input.question}}"), state);

        assertThat(bound.get("query")).isEqualTo("hello");
        assertThat(bound.get("passages")).isEqualTo(List.of("a", "b"));
        assertThat(bound.get("limit")).isEqualTo(3);
        assertThat(bound.get("note")).isEqualTo("prefix hello");
    }

    @Test
    void missingPathFailsBeforeAToolRuns() {
        AgentState state = new AgentState(Map.of("question", "hello"));

        assertThatThrownBy(() -> new ArgumentBinder().bind(
                Map.of("passages", "{{steps.retrieve.passages}}"), state))
                .isInstanceOf(BindingException.class)
                .hasMessageContaining("Missing value for steps.retrieve.passages");
    }
}
