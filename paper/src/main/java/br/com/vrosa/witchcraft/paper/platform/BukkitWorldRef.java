package br.com.vrosa.witchcraft.paper.platform;

import br.com.vrosa.airbrush.platform.Vec3;
import br.com.vrosa.airbrush.platform.WorldRef;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

public record BukkitWorldRef(@NotNull World handle) implements WorldRef {

    public @NotNull Location toLocation(@NotNull Vec3 position) {
        return new Location(handle, position.x(), position.y(), position.z());
    }
}
