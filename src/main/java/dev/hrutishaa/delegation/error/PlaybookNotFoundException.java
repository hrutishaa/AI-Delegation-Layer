package dev.hrutishaa.delegation.error;

public final class PlaybookNotFoundException extends RuntimeException {

    public PlaybookNotFoundException(String playbookId) {
        super("No playbook with id '" + playbookId + "'");
    }
}
