package dev.hrutishaa.delegation.tool;

import java.util.List;
import java.util.Map;

public record ToolResult(boolean success, Map<String, Object> output, List<String> signals, String summary) {

    public ToolResult {
        output = output == null ? Map.of() : Map.copyOf(output);
        signals = signals == null ? List.of() : List.copyOf(signals);
        if (summary == null || summary.isBlank()) {
            summary = success ? "ok" : "failed";
        }
    }

    public static ToolResult ok(Map<String, Object> output, List<String> signals, String summary) {
        return new ToolResult(true, output, signals, summary);
    }

    public static ToolResult fail(String summary) {
        return new ToolResult(false, Map.of(), List.of(), summary);
    }
}
