package dev.hrutishaa.delegation.playbook;

public record InputSpec(String name, boolean required, String description) {

    public InputSpec {
        if (name == null) {
            name = "";
        }
        if (description == null) {
            description = "";
        }
    }
}
