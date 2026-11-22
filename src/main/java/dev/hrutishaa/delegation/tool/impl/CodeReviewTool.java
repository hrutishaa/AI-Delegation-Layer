package dev.hrutishaa.delegation.tool.impl;

import dev.hrutishaa.delegation.tool.Args;
import dev.hrutishaa.delegation.tool.Tool;
import dev.hrutishaa.delegation.tool.ToolExecutionException;
import dev.hrutishaa.delegation.tool.ToolResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public final class CodeReviewTool implements Tool {

    @Override
    public String name() {
        return "code.review";
    }

    @Override
    public String description() {
        return "Review code snippets and record concrete notes.";
    }

    @Override
    public ToolResult invoke(Map<String, Object> arguments) {
        List<Map<String, Object>> snippets = Args.objectList(arguments, "snippets");
        if (snippets.isEmpty()) {
            return ToolResult.fail("No snippets to review");
        }
        List<Map<String, Object>> findings = new ArrayList<>();
        for (Map<String, Object> snippet : snippets) {
            String id = String.valueOf(snippet.getOrDefault("id", "unknown"));
            Object bodyValue = snippet.get("body");
            if (!(bodyValue instanceof String body) || body.isBlank()) {
                throw new ToolExecutionException("Snippet '" + id + "' has no body");
            }
            List<String> notes = new ArrayList<>();
            if (body.contains("System.out.println")) {
                notes.add("Replace System.out.println with a logger.");
            }
            if (body.contains("catch (") && body.contains("{}")) {
                notes.add("Empty catch blocks hide failures.");
            }
            if (notes.isEmpty()) {
                notes.add("No issues found.");
            }
            findings.add(Map.of("id", id, "notes", List.copyOf(notes)));
        }
        return ToolResult.ok(
                Map.of("findings", List.copyOf(findings), "snippetCount", snippets.size()),
                List.of("review.completed"),
                "Reviewed " + snippets.size() + " snippet(s).");
    }
}
