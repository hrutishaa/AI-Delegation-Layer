package dev.hrutishaa.delegation.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "delegation")
public record DelegationProperties(Playbooks playbooks, Audit audit) {

    public DelegationProperties {
        if (playbooks == null) {
            playbooks = new Playbooks("playbooks");
        }
        if (audit == null) {
            audit = new Audit("./data/audit");
        }
    }

    public record Playbooks(String classpathLocation) {
        public Playbooks {
            if (classpathLocation == null || classpathLocation.isBlank()) {
                classpathLocation = "playbooks";
            }
        }
    }

    public record Audit(String directory) {
        public Audit {
            if (directory == null || directory.isBlank()) {
                directory = "./data/audit";
            }
        }
    }
}
