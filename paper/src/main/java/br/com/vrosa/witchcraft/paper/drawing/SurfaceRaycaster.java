package br.com.vrosa.witchcraft.paper.drawing;

import br.com.vrosa.airbrush.platform.Pose;
import br.com.vrosa.airbrush.platform.Vec3;
import br.com.vrosa.witchcraft.paper.platform.BukkitWorldRef;
import br.com.vrosa.witchcraft.paper.tool.Pencil;
import org.bukkit.FluidCollisionMode;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SurfaceRaycaster {

    private static final double MAX_DISTANCE = 10.0;

    private final Map<UUID, Pose> cache = new ConcurrentHashMap<>();

    public void tick(@NotNull Player player) {
        if (!Pencil.isPencil(player.getInventory().getItemInMainHand())) {
            cache.remove(player.getUniqueId());
            return;
        }
        final var hit = trace(player);
        if (hit == null) {
            cache.remove(player.getUniqueId());
            return;
        }
        cache.put(player.getUniqueId(), hit);
    }

    public @Nullable Pose current(@NotNull Player player) {
        return cache.get(player.getUniqueId());
    }

    public void clear(@NotNull Player player) {
        cache.remove(player.getUniqueId());
    }

    private @Nullable Pose trace(@NotNull Player player) {
        final var eye = player.getEyeLocation();
        final var world = player.getWorld();
        final var trace = world.rayTraceBlocks(eye, eye.getDirection(), MAX_DISTANCE, FluidCollisionMode.ALWAYS, false);
        if (trace == null) return null;

        final var hit = trace.getHitPosition();
        final var face = trace.getHitBlockFace();
        final Vector normal = face != null ? face.getDirection() : eye.getDirection().multiply(-1);
        return new Pose(
                new BukkitWorldRef(world),
                new Vec3(hit.getX(), hit.getY(), hit.getZ()),
                new Vector3f((float) normal.getX(), (float) normal.getY(), (float) normal.getZ()));
    }
}
