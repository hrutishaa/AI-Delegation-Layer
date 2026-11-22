package dev.hrutishaa.delegation.tool.impl;

import dev.hrutishaa.delegation.tool.Args;
import dev.hrutishaa.delegation.tool.Tool;
import dev.hrutishaa.delegation.tool.ToolResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public final class TicketClassifyTool implements Tool {

    private record Rule(String queue, String category, String priority, double weight, List<String> keywords) {
    }

    private static final List<String> CRITICAL = List.of(
            "outage", "sev-1", "sev1", "data loss", "production is down", "all customers");

    private static final List<Rule> RULES = List.of(
            new Rule("engineering", "bug", "high", 1.5, List.of("crash", "exception", "stacktrace", "status 500", "500")),
            new Rule("billing", "billing", "medium", 1.4, List.of("invoice", "refund", "charged", "billing", "payment", "subscription")),
            new Rule("access", "account", "medium", 1.4, List.of("password", "login", "locked", "mfa", "2fa")),
            new Rule("support", "how-to", "low", 1.0, List.of("how do i", "how to", "help", "where is")));

    @Override
    public String name() {
        return "ticket.classify";
    }

    @Override
    public String description() {
        return "Classify a support ticket into a queue, priority, and category.";
    }

    @Override
    public ToolResult invoke(Map<String, Object> arguments) {
        String ticket = Args.text(arguments, "ticket");
        String haystack = ticket.toLowerCase(Locale.ROOT);
        List<String> criticalHits = hits(haystack, CRITICAL);
        if (!criticalHits.isEmpty()) {
            double confidence = criticalHits.size() >= 2 ? 0.93 : 0.84;
            return classified("engineering", "outage", "critical", confidence, criticalHits, true);
        }

        Rule best = null;
        List<String> bestHits = List.of();
        double bestScore = 0.0;
        for (Rule rule : RULES) {
            List<String> matched = hits(haystack, rule.keywords());
            double score = matched.size() * rule.weight();
            if (score > bestScore) {
                best = rule;
                bestHits = matched;
                bestScore = score;
            }
        }
        if (best == null) {
            return classified("general", "general", "low", 0.2, List.of(), false);
        }
        double confidence = Math.min(0.9, 0.35 + (0.15 * bestHits.size()));
        return classified(best.queue(), best.category(), best.priority(), round(confidence), bestHits, false);
    }

    private static ToolResult classified(
            String queue,
            String category,
            String priority,
            double confidence,
            List<String> matched,
            boolean escalate) {
        List<String> signals = new ArrayList<>();
        signals.add("ticket.classified");
        if (escalate) {
            signals.add("needs.escalation");
        }
        return ToolResult.ok(
                Map.of(
                        "queue", queue,
                        "category", category,
                        "priority", priority,
                        "confidence", confidence,
                        "matched", List.copyOf(matched)),
                signals,
                "Classified ticket as " + category + "/" + priority + ".");
    }

    private static List<String> hits(String haystack, List<String> keywords) {
        List<String> matched = new ArrayList<>();
        for (String keyword : keywords) {
            if (haystack.contains(keyword)) {
                matched.add(keyword);
            }
        }
        return List.copyOf(matched);
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
