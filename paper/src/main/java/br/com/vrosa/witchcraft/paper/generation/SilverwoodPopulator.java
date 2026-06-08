package br.com.vrosa.witchcraft.paper.generation;

import br.com.vrosa.witchcraft.tree.BlockPlacer;
import br.com.vrosa.witchcraft.tree.TreeGenerator;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.logging.Logger;

public final class SilverwoodPopulator extends BlockPopulator {

    private static final int CHANCE_DENOMINATOR = 180;
    private static final int MIN_SIZE = 30;
    private static final int SIZE_SPREAD = 14;

    private static final int NATIVE_SIZE = 42;
    private static final int ROOT_DEPTH = 4;

    private static final int FOOTPRINT_RADIUS = 5;
    private static final int MAX_SLOPE = 4;
    private static final int[][] FOOTPRINT = {
            {FOOTPRINT_RADIUS, 0}, {-FOOTPRINT_RADIUS, 0},
            {0, FOOTPRINT_RADIUS}, {0, -FOOTPRINT_RADIUS},
            {FOOTPRINT_RADIUS, FOOTPRINT_RADIUS}, {FOOTPRINT_RADIUS, -FOOTPRINT_RADIUS},
            {-FOOTPRINT_RADIUS, FOOTPRINT_RADIUS}, {-FOOTPRINT_RADIUS, -FOOTPRINT_RADIUS},
    };

    @Override
    public void populate(@NonNull WorldInfo world, Random random, int chunkX, int chunkZ, @NonNull LimitedRegion region) {
        if (random.nextInt(CHANCE_DENOMINATOR) != 0) {
            return;
        }

        final int x = (chunkX << 4) + random.nextInt(16);
        final int z = (chunkZ << 4) + random.nextInt(16);

        final int groundY = groundLevel(world, region, x, z);
        if (!Tag.DIRT.isTagged(region.getType(x, groundY, z))) {
            return;
        }

        // No slopes
        int min = groundY, max = groundY;
        for (final int[] o : FOOTPRINT) {
            final int y = groundLevel(world, region, x + o[0], z + o[1]);
            min = Math.min(min, y);
            max = Math.max(max, y);
        }
        if (max - min > MAX_SLOPE) {
            return;
        }

        final int size = MIN_SIZE + random.nextInt(SIZE_SPREAD);
        final int baseY = groundY - Math.round(ROOT_DEPTH * (float) size / NATIVE_SIZE);

        // Collect the whole tree first so we know the canopy's reach before placing.
        final List<Placement> tree = new ArrayList<>();
        final int[] span = {0, baseY};
        final BlockPlacer collector = (bx, by, bz, part, tone) -> {
            tree.add(new Placement(bx, by, bz, Silverwood.blockData(part, tone)));
            span[0] = Math.max(span[0], (bx - x) * (bx - x) + (bz - z) * (bz - z));
            span[1] = Math.max(span[1], by);
        };
        new TreeGenerator().generate(collector, x, baseY, z, size, random.nextLong());

        clearFoliage(region, x, z, groundY, span[0], span[1]);
        for (final Placement p : tree) {
            if (region.isInRegion(p.x, p.y, p.z)) {
                region.setBlockData(p.x, p.y, p.z, p.data);
            }
        }
    }

    private static void clearFoliage(LimitedRegion region, int x, int z, int groundY, int radius2, int topY) {
        final int r = (int) Math.ceil(Math.sqrt(radius2));
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > radius2) {
                    continue;
                }
                final int cx = x + dx, cz = z + dz;
                for (int cy = groundY + 1; cy <= topY; cy++) {
                    if (region.isInRegion(cx, cy, cz) && isFoliage(region.getType(cx, cy, cz))) {
                        region.setType(cx, cy, cz, Material.AIR);
                    }
                }
            }
        }
    }

    private static boolean isFoliage(Material m) {
        return Tag.LOGS.isTagged(m) || Tag.LEAVES.isTagged(m) || Tag.SAPLINGS.isTagged(m);
    }

    private static int groundLevel(WorldInfo world, LimitedRegion region, int x, int z) {
        int y = region.getHighestBlockYAt(x, z);
        while (y > world.getMinHeight() && region.getType(x, y, z).isAir()) {
            y--;
        }
        return y;
    }

    private record Placement(int x, int y, int z, BlockData data) { }
}
