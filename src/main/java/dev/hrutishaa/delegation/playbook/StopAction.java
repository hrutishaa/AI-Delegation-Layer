package dev.hrutishaa.delegation.playbook;

import com.fasterxml.jackson.annotation.JsonCreator;
import java.util.Locale;

public enum StopAction {
    HALT,
    COMPLETE;

    @JsonCreator
    public static StopAction fromJson(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("stop condition action is required");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "halt" -> HALT;
            case "complete" -> COMPLETE;
            default -> throw new IllegalArgumentException("unknown stop action '" + raw + "'");
        };
    }
}
