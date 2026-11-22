package dev.hrutishaa.delegation.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.hrutishaa.delegation.config.DelegationProperties;
import dev.hrutishaa.delegation.runtime.RunResult;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public final class AuditSink {

    private static final Logger log = LoggerFactory.getLogger(AuditSink.class);

    private final Path directory;
    private final ObjectMapper mapper;

    public AuditSink(DelegationProperties properties, ObjectMapper mapper) {
        this.directory = Path.of(properties.audit().directory());
        this.mapper = mapper;
    }

    public void write(RunResult result) {
        try {
            Files.createDirectories(directory);
            Path file = directory.resolve(result.runId() + ".json");
            mapper.writerWithDefaultPrettyPrinter().writeValue(file.toFile(), result);
        } catch (IOException exception) {
            log.warn("Could not write audit file for {}: {}", result.runId(), exception.getMessage());
        }
    }
}
