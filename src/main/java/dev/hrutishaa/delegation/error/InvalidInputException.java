package dev.hrutishaa.delegation.error;

import java.util.List;

public final class InvalidInputException extends RuntimeException {

    private final List<String> fields;

    public InvalidInputException(String message, List<String> fields) {
        super(message);
        this.fields = List.copyOf(fields);
    }

    public List<String> fields() {
        return fields;
    }
}
