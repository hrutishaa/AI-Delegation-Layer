package dev.hrutishaa.delegation.playbook;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Objects;
import org.springframework.stereotype.Component;

@Component
public final class PlaybookLoader {

    private final ObjectMapper json;
    private final ObjectMapper yaml;

    public PlaybookLoader() {
        this.json = configure(new ObjectMapper());
        this.yaml = configure(new ObjectMapper(new YAMLFactory()));
    }

    public Playbook load(InputStream input, String sourceName) {
        Objects.requireNonNull(input, "input");
        String name = sourceName == null || sourceName.isBlank() ? "playbook" : sourceName;
        try {
            Playbook raw = mapperFor(name).readValue(input, Playbook.class);
            return PlaybookValidator.validate(raw, name);
        } catch (PlaybookException exception) {
            throw exception;
        } catch (IOException | RuntimeException exception) {
            throw new PlaybookException("Could not read " + name + ": " + exception.getMessage());
        }
    }

    private ObjectMapper mapperFor(String sourceName) {
        String lower = sourceName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".json")) {
            return json;
        }
        if (lower.endsWith(".yaml") || lower.endsWith(".yml")) {
            return yaml;
        }
        throw new PlaybookException(sourceName + ": playbook files must end in .json, .yaml, or .yml");
    }

    private static ObjectMapper configure(ObjectMapper mapper) {
        mapper.findAndRegisterModules();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true);
        mapper.configure(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES, true);
        return mapper;
    }
}
