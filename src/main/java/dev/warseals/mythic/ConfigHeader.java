package dev.warseals.mythic;

/** Puts the Mythical Weapons toggles at the very top of an existing config.yml that doesn't have them yet. */
public final class ConfigHeader {
    public static final String BLOCK = """
            # Mythical Weapons: one legendary weapon per seal, crafted at the Altar by a Champion of that seal.
            # false = the Altar won't make them, and weapons already out there keep their stats but their abilities stop working.
            enable-mythical-weapons: true
            # true = each weapon can be crafted ONCE for the whole server. false = once per player.
            mythical-weapons-unique-per-world: true

            """;

    private ConfigHeader() { }

    public static String ensureTopToggles(String yaml) {
        if (yaml.contains("enable-mythical-weapons:")) return yaml;
        // skip the leading comment header (and the blank lines after it)
        int i = 0;
        while (i < yaml.length()) {
            int end = yaml.indexOf('\n', i);
            if (end < 0) end = yaml.length();
            String line = yaml.substring(i, end).trim();
            if (!line.startsWith("#") && !line.isEmpty()) break;
            i = Math.min(yaml.length(), end + 1);
        }
        return yaml.substring(0, i) + BLOCK + yaml.substring(i);
    }
}
