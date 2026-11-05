package dev.hrutishaa.delegation.playbook;

import dev.hrutishaa.delegation.config.DelegationProperties;
import dev.hrutishaa.delegation.tool.ToolRegistry;
import java.io.IOException;
import java.io.InputStream;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

@Component
public final class PlaybookCatalog {

    private final Map<String, Playbook> byId;

    public PlaybookCatalog(PlaybookLoader loader, DelegationProperties properties) {
        this.byId = load(loader, properties.playbooks().classpathLocation());
    }

    public List<Playbook> all() {
        return byId.values().stream()
                .sorted(Comparator.comparing(Playbook::id))
                .toList();
    }

    public List<String> ids() {
        return all().stream().map(Playbook::id).toList();
    }

    public Optional<Playbook> find(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public void assertToolsRegistered(ToolRegistry registry) {
        for (Playbook playbook : byId.values()) {
            for (String tool : playbook.toolsAllowed()) {
                if (!registry.registered(tool)) {
                    throw new PlaybookException(
                            "Playbook '" + playbook.id() + "' allows unregistered tool '" + tool + "'");
                }
            }
            for (PlaybookStep step : playbook.steps()) {
                if ("auto".equals(step.tool())) {
                    continue;
                }
                if (!registry.registered(step.tool())) {
                    throw new PlaybookException("Playbook '" + playbook.id() + "' step '" + step.id()
                            + "' uses unregistered tool '" + step.tool() + "'");
                }
            }
        }
    }

    static void register(Map<String, Playbook> byId, String source, Playbook playbook) {
        Playbook previous = byId.putIfAbsent(playbook.id(), playbook);
        if (previous != null) {
            throw new PlaybookException(source + ": duplicate playbook id '" + playbook.id() + "'");
        }
    }

    private static Map<String, Playbook> load(PlaybookLoader loader, String location) {
        String root = normalize(location);
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources;
        try {
            resources = resolver.getResources("classpath*:" + root + "/*");
        } catch (IOException exception) {
            throw new PlaybookException("Could not list playbooks under " + root + ": " + exception.getMessage());
        }

        Map<String, Playbook> indexed = new LinkedHashMap<>();
        Set<String> seenFiles = new HashSet<>();
        for (Resource resource : resources) {
            String filename = resource.getFilename();
            if (filename == null || !isPlaybook(filename) || !seenFiles.add(filename)) {
                continue;
            }
            try (InputStream input = resource.getInputStream()) {
                register(indexed, filename, loader.load(input, filename));
            } catch (IOException exception) {
                throw new PlaybookException("Could not read " + filename + ": " + exception.getMessage());
            }
        }
        if (indexed.isEmpty()) {
            throw new PlaybookException("No playbooks found under " + root);
        }
        return Map.copyOf(indexed);
    }

    private static String normalize(String location) {
        String root = location == null ? "playbooks" : location.replace('\\', '/').trim();
        if (root.startsWith("classpath:")) {
            root = root.substring("classpath:".length());
        }
        while (root.startsWith("/")) {
            root = root.substring(1);
        }
        if (root.endsWith("/")) {
            root = root.substring(0, root.length() - 1);
        }
        if (root.isBlank()) {
            throw new PlaybookException("playbook location is required");
        }
        return root;
    }

    private static boolean isPlaybook(String filename) {
        String lower = filename.toLowerCase(Locale.ROOT);
        return lower.endsWith(".yaml") || lower.endsWith(".yml") || lower.endsWith(".json");
    }
}
