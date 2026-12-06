package dev.warseals.command;

import java.util.List;
import java.util.Locale;

final class Completion {
    private Completion() { }

    static List<String> filter(String prefix, List<String> options) {
        String p = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(p)).toList();
    }
}
