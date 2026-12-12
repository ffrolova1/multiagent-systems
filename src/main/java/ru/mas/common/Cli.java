package ru.mas.common;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Небольшой разбор аргументов агента.
 *
 * <p>Поддерживаются пары {@code -ключ=значение} (и {@code --ключ=значение}),
 * флаги {@code -ключ}, а также позиционные аргументы. Позиционные аргументы
 * удобны для задачи 2а: имена соседей можно передать просто списком.</p>
 */
public final class Cli {

    private final Map<String, String> options = new HashMap<>();
    private final List<String> positional = new ArrayList<>();

    private Cli() {
    }

    public static Cli of(Object[] args) {
        Cli cli = new Cli();
        if (args == null) {
            return cli;
        }
        for (Object arg : args) {
            if (arg == null) {
                continue;
            }
            cli.add(String.valueOf(arg));
        }
        return cli;
    }

    public static Cli of(String[] args) {
        Cli cli = new Cli();
        if (args == null) {
            return cli;
        }
        for (String arg : args) {
            if (arg != null) {
                cli.add(arg);
            }
        }
        return cli;
    }

    private void add(String raw) {
        String token = raw.trim();
        if (token.isEmpty()) {
            return;
        }

        boolean optionLike = token.startsWith("-");
        if (optionLike) {
            token = token.replaceFirst("^-+", "");
        }

        int eq = token.indexOf('=');
        if (eq > 0) {
            options.put(token.substring(0, eq).trim(), token.substring(eq + 1).trim());
            return;
        }

        if (optionLike) {
            options.put(token, "true");
        } else {
            positional.add(token);
        }
    }

    public boolean has(String key) {
        return options.containsKey(key);
    }

    public String get(String key, String defaultValue) {
        return options.getOrDefault(key, defaultValue);
    }

    public int getInt(String key, int defaultValue) {
        String value = options.get(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public long getLong(String key, long defaultValue) {
        String value = options.get(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        String value = options.get(key);
        if (value == null) {
            return defaultValue;
        }
        String normalized = value.trim().toLowerCase();
        return normalized.equals("true")
                || normalized.equals("1")
                || normalized.equals("yes")
                || normalized.equals("on");
    }

    /**
     * Список через запятую. Если ключа нет, используется значение по умолчанию.
     */
    public List<String> getList(String key, String defaultValue) {
        String value = options.getOrDefault(key, defaultValue);
        if (value == null || value.isBlank()) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>();
        for (String part : value.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    public List<String> positional() {
        return Collections.unmodifiableList(positional);
    }

    public String firstPositional(String defaultValue) {
        return positional.isEmpty() ? defaultValue : positional.get(0);
    }
}
