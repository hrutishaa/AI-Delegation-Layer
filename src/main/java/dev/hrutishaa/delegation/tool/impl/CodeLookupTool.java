package dev.hrutishaa.delegation.tool.impl;

import dev.hrutishaa.delegation.corpus.CorpusStore;
import dev.hrutishaa.delegation.corpus.Snippet;
import dev.hrutishaa.delegation.tool.Args;
import dev.hrutishaa.delegation.tool.Tokens;
import dev.hrutishaa.delegation.tool.Tool;
import dev.hrutishaa.delegation.tool.ToolResult;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public final class CodeLookupTool implements Tool {

    private final CorpusStore corpus;

    public CodeLookupTool(CorpusStore corpus) {
        this.corpus = corpus;
    }

    @Override
    public String name() {
        return "code.lookup";
    }

    @Override
    public String description() {
        return "Look up catalog snippets that match a coding task.";
    }

    @Override
    public ToolResult invoke(Map<String, Object> arguments) {
        String query = Args.text(arguments, "query");
        int limit = Args.limit(arguments, "limit", 2);
        List<Map<String, Object>> matches = new ArrayList<>();
        for (Snippet snippet : corpus.snippets()) {
            String haystack = snippet.title() + " " + String.join(" ", snippet.tags()) + " " + snippet.body();
            double score = Tokens.score(query, haystack);
            if (score <= 0.0) {
                continue;
            }
            matches.add(Map.of(
                    "id", snippet.id(),
                    "title", snippet.title(),
                    "language", snippet.language(),
                    "tags", snippet.tags(),
                    "body", snippet.body(),
                    "score", Math.round(score * 1000.0) / 1000.0));
        }
        matches.sort(Comparator
                .comparingDouble((Map<String, Object> snippet) -> ((Number) snippet.get("score")).doubleValue())
                .reversed()
                .thenComparing(snippet -> String.valueOf(snippet.get("id"))));
        if (matches.size() > limit) {
            matches = new ArrayList<>(matches.subList(0, limit));
        }
        List<String> signals = matches.isEmpty() ? List.of("snippets.empty") : List.of("snippets.found");
        return ToolResult.ok(
                Map.of("query", query, "snippets", List.copyOf(matches)),
                signals,
                "Found " + matches.size() + " snippet(s).");
    }
}
