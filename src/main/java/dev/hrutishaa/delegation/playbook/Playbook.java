package dev.hrutishaa.delegation.playbook;

import java.util.List;

public record Playbook(
        String id,
        String name,
        String taskType,
        String version,
        String goal,
        List<String> toolsAllowed,
        List<PlaybookStep> steps,
        List<StopCondition> stopConditions,
        List<InputSpec> inputs) {

    public Playbook {
        if (id == null) {
            id = "";
        }
        if (name == null) {
            name = "";
        }
        if (taskType == null) {
            taskType = "";
        }
        if (version == null) {
            version = "";
        }
        if (goal == null) {
            goal = "";
        }
        toolsAllowed = toolsAllowed == null ? List.of() : List.copyOf(toolsAllowed);
        steps = steps == null ? List.of() : List.copyOf(steps);
        stopConditions = stopConditions == null ? List.of() : List.copyOf(stopConditions);
        inputs = inputs == null ? List.of() : List.copyOf(inputs);
    }

    public boolean allows(String toolName) {
        return toolsAllowed.contains(toolName);
    }
}
