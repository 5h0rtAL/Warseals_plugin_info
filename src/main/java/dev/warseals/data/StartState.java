package dev.warseals.data;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * Whether seals have been handed out yet (/sealed start). Kept in plugins/Warseals/state.yml.
 * Until the start, nobody is given a seal on joining; afterwards every first-time player gets a random one.
 */
public final class StartState {
    private final Plugin plugin;
    private final File file;
    private boolean started;
    private long startedAt;

    public StartState(Plugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "state.yml");
        if (file.exists()) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
            started = y.getBoolean("seals-started", false);
            startedAt = y.getLong("seals-started-at", 0L);
        }
    }

    public boolean started() { return started; }

    /** Epoch millis of the start, or 0 if not started. */
    public long startedAt() { return startedAt; }

    public void setStarted(boolean value) {
        started = value;
        startedAt = value ? System.currentTimeMillis() : 0L;
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(List.of(
                "Warseals server state. seals-started is set by /sealed start and cleared by /sealed stop."));
        y.set("seals-started", started);
        y.set("seals-started-at", startedAt);
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Couldn't save state.yml: " + e.getMessage());
        }
    }
}
