package dev.hrutishaa.delegation.tool;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

public final class Tokens {

    private static final Set<String> STOP = Set.of(
            "a", "an", "the", "of", "to", "and", "or", "for", "in", "on", "with", "from", "by",
            "is", "are", "was", "be", "how", "what", "why", "does", "do", "can", "we", "it",
            "that", "this", "when", "where", "which", "into", "about", "not");

    private Tokens() {
    }

    public static Set<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return Set.of();
        }
        Set<String> tokens = new LinkedHashSet<>();
        for (String part : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (part.length() < 3 || STOP.contains(part)) {
                continue;
            }
            tokens.add(part);
        }
        return tokens;
    }

    public static int overlap(String query, String document) {
        Set<String> left = tokenize(query);
        if (left.isEmpty()) {
            return 0;
        }
        Set<String> right = tokenize(document);
        int hits = 0;
        for (String token : left) {
            if (right.contains(token)) {
                hits++;
            }
        }
        return hits;
    }

    public static double score(String query, String document) {
        Set<String> left = tokenize(query);
        if (left.isEmpty()) {
            return 0.0;
        }
        return (double) overlap(query, document) / left.size();
    }
}
