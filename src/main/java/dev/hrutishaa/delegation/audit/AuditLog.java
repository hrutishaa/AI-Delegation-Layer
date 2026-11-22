package dev.hrutishaa.delegation.audit;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AuditLog {

    private final String runId;
    private final Clock clock;
    private final List<AuditEntry> entries = new ArrayList<>();

    public AuditLog(String runId, Clock clock) {
        this.runId = runId;
        this.clock = clock;
    }

    public String runId() {
        return runId;
    }

    public AuditEntry add(AuditKind kind, String stepId, String tool, String message, Map<String, Object> detail) {
        AuditEntry entry = new AuditEntry(
                entries.size() + 1,
                Instant.now(clock),
                kind,
                stepId,
                tool,
                message,
                copy(detail));
        entries.add(entry);
        return entry;
    }

    public List<AuditEntry> entries() {
        return List.copyOf(entries);
    }

    private static Map<String, Object> copy(Map<String, Object> detail) {
        Map<String, Object> safe = new LinkedHashMap<>();
        if (detail != null) {
            detail.forEach((key, value) -> {
                if (key != null && value != null) {
                    safe.put(key, value);
                }
            });
        }
        return Map.copyOf(safe);
    }
}
