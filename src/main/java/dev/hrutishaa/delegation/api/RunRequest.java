package dev.hrutishaa.delegation.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

public record RunRequest(
        @NotBlank String playbookId,
        @NotNull Map<String, Object> input) {
}
