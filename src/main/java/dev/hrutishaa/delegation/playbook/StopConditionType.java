package dev.hrutishaa.delegation.playbook;

import com.fasterxml.jackson.annotation.JsonCreator;
import java.util.Locale;

public enum StopConditionType {
    MAX_STEPS,
    SIGNAL,
    EMPTY_RESULT,
    TOOL_ERROR,
    TOOL_DENIED;

    @JsonCreator
    public static StopConditionType fromJson(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("stop condition type is required");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        return switch (normalized) {
            case "max_steps" -> MAX_STEPS;
            case "signal", "goal_satisfied" -> SIGNAL;
            case "empty_result" -> EMPTY_RESULT;
            case "tool_error" -> TOOL_ERROR;
            case "tool_denied" -> TOOL_DENIED;
            default -> throw new IllegalArgumentException("unknown stop condition type '" + raw + "'");
        };
    }
}
