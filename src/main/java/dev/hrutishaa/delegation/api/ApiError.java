package dev.hrutishaa.delegation.api;

import java.util.List;

public record ApiError(String error, String message, List<String> details) {
}
