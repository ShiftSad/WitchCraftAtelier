package br.com.vrosa.witchcraft.minestom;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.Auth;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.GameMode;
import net.minestom.server.event.player.AsyncPlayerConfigurationEvent;
import net.minestom.server.event.player.PlayerSpawnEvent;
import net.minestom.server.event.server.ServerTickMonitorEvent;
import net.minestom.server.instance.LightingChunk;
import net.minestom.server.instance.block.Block;
import net.minestom.server.timer.TaskSchedule;

import java.util.Locale;

public final class WitchCraftServer {

    private static final Pos SPAWN = new Pos(0.5, 1.0, 0.5);

    static void main() {
        final var server = MinecraftServer.init(new Auth.Online());

        final var instance = MinecraftServer.getInstanceManager().createInstanceContainer();
        instance.setChunkSupplier(LightingChunk::new);
        instance.setGenerator(unit -> unit.modifier().fillHeight(0, 1, Block.GRASS_BLOCK));

        final var events = MinecraftServer.getGlobalEventHandler();
        events.addListener(AsyncPlayerConfigurationEvent.class, event -> {
            event.setSpawningInstance(instance);
            event.getPlayer().setRespawnPoint(SPAWN);
        });
        events.addListener(PlayerSpawnEvent.class, event -> {
            if (event.isFirstSpawn()) event.getPlayer().setGameMode(GameMode.CREATIVE);

            final var position = event.getPlayer().getPosition();
            final var textDisplay = new Entity(EntityType.TEXT_DISPLAY);
            textDisplay.setInstance(instance, position);

            event.getPlayer().spectate(textDisplay);
        });

        final double[] mspt = {0.0};
        events.addListener(ServerTickMonitorEvent.class, event -> mspt[0] = event.getTickMonitor().getTickTime());

        MinecraftServer.getSchedulerManager().buildTask(() -> {
            final var connection = MinecraftServer.getConnectionManager();
            final var online = connection.getOnlinePlayerCount();
            final var tps = Math.min(20.0, 1000.0 / Math.max(mspt[0], 50.0));
            final var tpsText = String.format(Locale.US, "%.1f", tps);
            final var msptText = String.format(Locale.US, "%.1f", mspt[0]);
            for (final var player : connection.getOnlinePlayers()) {
                player.sendActionBar(Component.text()
                        .append(Component.text("TPS: ", NamedTextColor.GRAY))
                        .append(Component.text(tpsText, NamedTextColor.GREEN))
                        .append(Component.text(" MSPT: ", NamedTextColor.GRAY))
                        .append(Component.text(msptText, NamedTextColor.GREEN))
                        .append(Component.text(" Online: ", NamedTextColor.GRAY))
                        .append(Component.text(Integer.toString(online), NamedTextColor.GREEN))
                        .append(Component.text(" Ping: ", NamedTextColor.GRAY))
                        .append(Component.text(player.getLatency() + "ms", NamedTextColor.GREEN))
                        .build());
            }
        }).repeat(TaskSchedule.tick(20)).schedule();

        server.start("0.0.0.0", 25565);
        System.out.println("WitchCraft Minestom server iniciado em 0.0.0.0:25565");
    }

    private WitchCraftServer() {}
}
