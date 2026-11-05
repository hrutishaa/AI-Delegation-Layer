package dev.hrutishaa.delegation.corpus;

import java.util.List;

public record Snippet(String id, String title, String language, List<String> tags, String body) {

    public Snippet {
        tags = tags == null ? List.of() : List.copyOf(tags);
        if (id == null) {
            id = "";
        }
        if (title == null) {
            title = "";
        }
        if (language == null) {
            language = "";
        }
        if (body == null) {
            body = "";
        }
    }
}
