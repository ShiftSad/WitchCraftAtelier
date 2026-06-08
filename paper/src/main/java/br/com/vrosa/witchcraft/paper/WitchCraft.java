package br.com.vrosa.witchcraft.paper;

import br.com.vrosa.witchcraft.paper.drawing.DrawingListener;
import br.com.vrosa.witchcraft.paper.drawing.DrawingService;
import br.com.vrosa.witchcraft.paper.drawing.StrokeRenderer;
import br.com.vrosa.witchcraft.paper.drawing.SurfaceRaycaster;
import br.com.vrosa.witchcraft.paper.generation.SilverwoodPopulator;
import br.com.vrosa.witchcraft.paper.resourcepack.ResourcePackHost;
import br.com.vrosa.witchcraft.paper.tool.PencilCommand;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

public final class WitchCraft extends JavaPlugin implements Listener {

    private ResourcePackHost resourcePack;
    private SurfaceRaycaster raycaster;
    private DrawingService drawingService;

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);

        final SilverwoodPopulator populator = new SilverwoodPopulator(getLogger());
        for (final World world : getServer().getWorlds()) {
            if (world.getEnvironment() == World.Environment.NORMAL) {
                world.getPopulators().add(populator);
            }
        }

        resourcePack = new ResourcePackHost(
                getConfig().getString("resource-pack.ip", "127.0.0.1"),
                getConfig().getInt("resource-pack.port", 8081));
        resourcePack.start();

        raycaster = new SurfaceRaycaster();
        drawingService = new DrawingService(raycaster, new StrokeRenderer());

        final var pm = getServer().getPluginManager();
        pm.registerEvents(new DrawingListener(drawingService, raycaster), this);
        pm.registerEvents(resourcePack, this);

        getServer().getScheduler().runTaskTimer(this, this::tickDrawing, 0L, 1L);

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(PencilCommand.build(), "Entrega uma caneta de desenho."));

        getLogger().info("WitchCraft enabled. Type 'tree' in chat to grow one.");
    }

    private void tickDrawing() {
        for (final var player : Bukkit.getOnlinePlayers()) {
            raycaster.tick(player);
            drawingService.tick(player);
        }
    }

    @Override
    public void onDisable() {
        if (resourcePack != null) resourcePack.stop();
        getLogger().info("WitchCraft disabled.");
    }
}
