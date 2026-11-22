package dev.hrutishaa.delegation.runtime;

import dev.hrutishaa.delegation.audit.AuditEntry;
import java.util.List;
import java.util.Map;

public record RunResult(
        String runId,
        String playbookId,
        RunStatus status,
        String reason,
        Map<String, Object> output,
        List<AuditEntry> audit) {
}
