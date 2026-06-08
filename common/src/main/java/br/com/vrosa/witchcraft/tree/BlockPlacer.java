package br.com.vrosa.witchcraft.tree;

/**
 * Framework-agnostic block sink. The caller owns the concrete block palette.
 * Each voxel carries a {@link TreePart} and a {@code tone} (0 darkest .. 3
 * silver) so the caller can paint the Silverwood gradient.
 */
@FunctionalInterface
public interface BlockPlacer {
    void set(int x, int y, int z, TreePart part, int tone);
}
