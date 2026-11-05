package dev.hrutishaa.delegation.tool.impl;

import dev.hrutishaa.delegation.corpus.Article;
import dev.hrutishaa.delegation.corpus.CorpusStore;
import dev.hrutishaa.delegation.tool.Args;
import dev.hrutishaa.delegation.tool.Tokens;
import dev.hrutishaa.delegation.tool.Tool;
import dev.hrutishaa.delegation.tool.ToolResult;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public final class KnowledgeSearchTool implements Tool {

    private final CorpusStore corpus;

    public KnowledgeSearchTool(CorpusStore corpus) {
        this.corpus = corpus;
    }

    @Override
    public String name() {
        return "knowledge.search";
    }

    @Override
    public String description() {
        return "Search the knowledge base for passages relevant to a query.";
    }

    @Override
    public ToolResult invoke(Map<String, Object> arguments) {
        String query = Args.text(arguments, "query");
        int limit = Args.limit(arguments, "limit", 3);
        List<Map<String, Object>> passages = new ArrayList<>();
        for (Article article : corpus.articles()) {
            double score = Tokens.score(query, article.title() + " " + article.text());
            if (score <= 0.0) {
                continue;
            }
            Map<String, Object> passage = new LinkedHashMap<>();
            passage.put("id", article.id());
            passage.put("title", article.title());
            passage.put("source", article.source());
            passage.put("text", article.text());
            passage.put("score", round(score));
            passages.add(Map.copyOf(passage));
        }
        passages.sort(Comparator
                .comparingDouble((Map<String, Object> passage) -> ((Number) passage.get("score")).doubleValue())
                .reversed()
                .thenComparing(passage -> String.valueOf(passage.get("id"))));
        if (passages.size() > limit) {
            passages = new ArrayList<>(passages.subList(0, limit));
        }
        List<String> signals = passages.isEmpty() ? List.of("retrieval.empty") : List.of("retrieval.hit");
        return ToolResult.ok(
                Map.of("query", query, "passages", List.copyOf(passages)),
                signals,
                "Retrieved " + passages.size() + " passage(s).");
    }

    private static double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }
}
