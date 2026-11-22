package dev.hrutishaa.delegation.playbook;

public record StopCondition(
        StopConditionType type,
        StopAction action,
        Integer maxSteps,
        String signal,
        String path) {
}
