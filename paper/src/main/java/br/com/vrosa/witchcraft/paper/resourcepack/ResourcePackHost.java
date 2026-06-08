package br.com.vrosa.witchcraft.paper.resourcepack;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

public final class ResourcePackHost implements Listener {

    private static final String RESOURCE = "/witchcraft-resourcepack.zip";
    private static final String PATH = "/witchcraft.zip";

    private final String ip;
    private final int port;
    private HttpServer server;
    private ResourcePackRequest request;

    public ResourcePackHost(@NotNull String ip, int port) {
        this.ip = ip;
        this.port = port;
    }

    public void start() {
        final byte[] bytes = load();
        final byte[] digest = sha1(bytes);
        final String hash = HexFormat.of().formatHex(digest);
        final UUID id = UUID.nameUUIDFromBytes(digest);

        try {
            server = HttpServer.create(new InetSocketAddress(ip, port), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext(PATH, exchange -> handle(exchange, bytes));
        server.start();

        request = ResourcePackRequest.resourcePackRequest()
                .packs(ResourcePackInfo.resourcePackInfo(id, URI.create(url()), hash))
                .required(true)
                .build();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        request = null;
    }

    @EventHandler
    public void onJoin(@NotNull PlayerJoinEvent event) {
        if (request != null) event.getPlayer().sendResourcePacks(request);
    }

    private @NotNull String url() {
        return "http://" + ip + ":" + port + PATH;
    }

    private static void handle(@NotNull HttpExchange exchange, byte @NotNull [] bytes) throws IOException {
        try (exchange) {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            exchange.getResponseHeaders().set("Content-Type", "application/zip");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }

    private static byte @NotNull [] load() {
        try (var in = ResourcePackHost.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException("Resource pack ausente: " + RESOURCE);
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static byte[] sha1(byte[] bytes) {
        try {
            return MessageDigest.getInstance("SHA-1").digest(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
