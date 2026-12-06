package dev.warseals.resourcepack;

import com.sun.net.httpserver.HttpServer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.concurrent.Executors;

/**
 * Serves the resource pack bundled inside the plugin jar over plain HTTP, so a LAN server needs no
 * external hosting. Each player is sent the address they themselves used to connect.
 */
public final class ResourcePackHost {
    public static final String FILE = "Warseals-ResourcePack.zip";

    private final JavaPlugin plugin;
    private HttpServer server;
    private byte[] pack;
    private String sha1;
    private int port;

    public ResourcePackHost(JavaPlugin plugin) { this.plugin = plugin; }

    public boolean running() { return server != null; }
    public String sha1() { return sha1; }

    public void start(int port) {
        stop();
        try (InputStream in = plugin.getResource(FILE)) {
            if (in == null) { plugin.getLogger().warning("No bundled resource pack in the jar; self-hosting is off."); return; }
            pack = in.readAllBytes();
        } catch (IOException e) {
            plugin.getLogger().warning("Could not read the bundled resource pack: " + e.getMessage());
            return;
        }
        try {
            sha1 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(pack));
            Path copy = plugin.getDataFolder().toPath().resolve(FILE);
            Files.createDirectories(copy.getParent());
            Files.write(copy, pack); // handy if an admin wants to host it elsewhere
        } catch (NoSuchAlgorithmException | IOException e) {
            plugin.getLogger().warning("Resource pack setup failed: " + e.getMessage());
            return;
        }
        try {
            HttpServer http = HttpServer.create(new InetSocketAddress(port), 0);
            http.createContext("/" + FILE, ex -> {
                try (ex) {
                    if (!"GET".equalsIgnoreCase(ex.getRequestMethod()) && !"HEAD".equalsIgnoreCase(ex.getRequestMethod())) {
                        ex.sendResponseHeaders(405, -1);
                        return;
                    }
                    ex.getResponseHeaders().set("Content-Type", "application/zip");
                    boolean head = "HEAD".equalsIgnoreCase(ex.getRequestMethod());
                    ex.sendResponseHeaders(200, head ? -1 : pack.length);
                    if (!head) try (OutputStream out = ex.getResponseBody()) { out.write(pack); }
                }
            });
            http.createContext("/", ex -> { try (ex) { ex.sendResponseHeaders(404, -1); } });
            http.setExecutor(Executors.newFixedThreadPool(2, r -> {
                Thread t = new Thread(r, "Warseals-PackHost");
                t.setDaemon(true);
                return t;
            }));
            http.start();
            server = http;
            this.port = port;
            plugin.getLogger().info("Serving the resource pack on port " + port + " (sha1 " + sha1 + ")");
        } catch (IOException e) {
            plugin.getLogger().warning("Could not open port " + port + " for the resource pack (" + e.getMessage()
                    + "). Change resource-pack.self-host-port in config.yml.");
        }
    }

    /** The URL this particular player can reach the pack at: the same host they connected to. */
    public String urlFor(Player p) {
        String host = null;
        InetSocketAddress vh = p.getVirtualHost();
        if (vh != null) host = vh.getHostString();
        if (host != null) {
            int nul = host.indexOf('\0');
            if (nul >= 0) host = host.substring(0, nul);
            if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        }
        if (host == null || host.isBlank()) host = Bukkit.getIp().isBlank() ? "127.0.0.1" : Bukkit.getIp();
        if (host.contains(":") && !host.startsWith("[")) host = "[" + host + "]"; // IPv6 literal
        return "http://" + host + ":" + port + "/" + FILE;
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }
}
