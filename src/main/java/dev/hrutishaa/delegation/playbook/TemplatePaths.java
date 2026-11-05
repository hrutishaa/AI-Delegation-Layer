package dev.hrutishaa.delegation.playbook;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TemplatePaths {

    public static final Pattern TOKEN = Pattern.compile("\\{\\{\\s*([A-Za-z][A-Za-z0-9_.]*)\\s*}}");
    private static final Pattern INPUT = Pattern.compile("input\\.[A-Za-z][A-Za-z0-9_]*");
    private static final Pattern STEP = Pattern.compile("steps\\.[A-Za-z][A-Za-z0-9_]*\\.[A-Za-z][A-Za-z0-9_]*");

    private TemplatePaths() {
    }

    public static List<String> expressions(String template) {
        if (template == null || template.isBlank()) {
            return List.of();
        }
        Matcher matcher = TOKEN.matcher(template);
        List<String> found = new ArrayList<>();
        while (matcher.find()) {
            found.add(matcher.group(1));
        }
        return List.copyOf(found);
    }

    public static Optional<String> invalidReason(String expression) {
        if (expression != null && (INPUT.matcher(expression).matches() || STEP.matcher(expression).matches())) {
            return Optional.empty();
        }
        return Optional.of("unsupported path '" + expression + "'");
    }

    public static boolean isInput(String expression) {
        return INPUT.matcher(expression).matches();
    }

    public static String inputKey(String expression) {
        return expression.substring("input.".length());
    }

    public static String stepId(String expression) {
        String rest = expression.substring("steps.".length());
        return rest.substring(0, rest.indexOf('.'));
    }

    public static String stepKey(String expression) {
        String rest = expression.substring("steps.".length());
        return rest.substring(rest.indexOf('.') + 1);
    }
}
