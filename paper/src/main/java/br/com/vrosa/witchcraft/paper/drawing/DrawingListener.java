package br.com.vrosa.witchcraft.paper.drawing;

import br.com.vrosa.witchcraft.paper.tool.Pencil;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class DrawingListener implements Listener {

    private final DrawingService service;
    private final SurfaceRaycaster raycaster;
    private final Map<UUID, Integer> lastInteractTick = new HashMap<>();

    public DrawingListener(@NotNull DrawingService service, @NotNull SurfaceRaycaster raycaster) {
        this.service = service;
        this.raycaster = raycaster;
    }

    @EventHandler
    public void onInteract(@NotNull PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!Pencil.isPencil(event.getItem())) return;

        final var action = event.getAction();
        final boolean right = action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK;
        final boolean left = action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK;
        if (!right && !left) return;

        event.setCancelled(true);

        final var uuid = event.getPlayer().getUniqueId();
        final int tick = Bukkit.getCurrentTick();
        final Integer previous = lastInteractTick.put(uuid, tick);
        if (previous != null && previous == tick) return;

        service.handle(event.getPlayer(), right);
    }

    @EventHandler
    public void onQuit(@NotNull PlayerQuitEvent event) {
        final var uuid = event.getPlayer().getUniqueId();
        service.removePlayer(uuid);
        raycaster.clear(event.getPlayer());
        lastInteractTick.remove(uuid);
    }
}
