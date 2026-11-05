package dev.hrutishaa.delegation.corpus;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public final class CorpusStore {

    private final List<Article> articles;
    private final List<Snippet> snippets;

    public CorpusStore(ObjectMapper mapper) {
        this.articles = List.copyOf(read(mapper, "corpus/research-articles.json", new TypeReference<List<Article>>() {}));
        this.snippets = List.copyOf(read(mapper, "corpus/code-snippets.json", new TypeReference<List<Snippet>>() {}));
        if (this.articles.isEmpty() || this.snippets.isEmpty()) {
            throw new IllegalStateException("Corpus is empty");
        }
    }

    public List<Article> articles() {
        return articles;
    }

    public List<Snippet> snippets() {
        return snippets;
    }

    private static <T> T read(ObjectMapper mapper, String path, TypeReference<T> type) {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        try (InputStream input = loader.getResourceAsStream(path)) {
            if (input == null) {
                throw new IllegalStateException("Missing corpus resource " + path);
            }
            return mapper.readValue(input, type);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read " + path, exception);
        }
    }
}
