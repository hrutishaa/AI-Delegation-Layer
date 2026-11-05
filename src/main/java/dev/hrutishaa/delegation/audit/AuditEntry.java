package dev.hrutishaa.delegation.audit;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuditEntry(
        int sequence,
        Instant timestamp,
        AuditKind kind,
        String stepId,
        String tool,
        String message,
        Map<String, Object> detail) {
}
