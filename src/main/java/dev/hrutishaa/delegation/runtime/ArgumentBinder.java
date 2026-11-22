package dev.hrutishaa.delegation.runtime;

import dev.hrutishaa.delegation.playbook.TemplatePaths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import org.springframework.stereotype.Component;

@Component
public final class ArgumentBinder {

    public Map<String, Object> bind(Map<String, Object> templates, AgentState state) {
        Map<String, Object> bound = new LinkedHashMap<>();
        if (templates == null || templates.isEmpty()) {
            return Map.of();
        }
        for (Map.Entry<String, Object> entry : templates.entrySet()) {
            Object raw = entry.getValue();
            if (raw instanceof String template) {
                bound.put(entry.getKey(), resolve(template, state));
            } else {
                bound.put(entry.getKey(), raw);
            }
        }
        return Map.copyOf(bound);
    }

    private Object resolve(String template, AgentState state) {
        String trimmed = template == null ? "" : template.trim();
        Matcher exact = TemplatePaths.TOKEN.matcher(trimmed);
        if (exact.matches()) {
            return required(exact.group(1), state);
        }
        Matcher matcher = TemplatePaths.TOKEN.matcher(template == null ? "" : template);
        StringBuilder rendered = new StringBuilder();
        while (matcher.find()) {
            Object value = required(matcher.group(1), state);
            matcher.appendReplacement(rendered, Matcher.quoteReplacement(String.valueOf(value)));
        }
        matcher.appendTail(rendered);
        return rendered.toString();
    }

    private Object required(String expression, AgentState state) {
        TemplatePaths.invalidReason(expression).ifPresent(reason -> {
            throw new BindingException(reason);
        });
        if (!state.written(expression)) {
            throw new BindingException("Missing value for " + expression);
        }
        return state.value(expression);
    }
}
