package br.com.vrosa.witchcraft.paper.generation;

import br.com.vrosa.witchcraft.tree.TreePart;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;

final class Silverwood {

    private Silverwood() {
    }

    static BlockData blockData(TreePart part, int tone) {
        final Material mat = (part == TreePart.LEAF) ? leaf(tone) : wood(tone);
        final BlockData data = mat.createBlockData();
        // Clumps sit far from any log, so they would decay — pin them.
        if (data instanceof Leaves leaves) {
            leaves.setPersistent(true);
        }
        return data;
    }

    private static Material wood(int tone) {
        return switch (tone) {
            case 2 -> Material.STRIPPED_PALE_OAK_WOOD;
            case 0 -> Material.PALE_OAK_LOG;
            default -> Material.PALE_OAK_WOOD;
        };
    }

    private static Material leaf(int tone) {
        return tone >= 2 ? Material.PALE_OAK_LEAVES : Material.AZALEA_LEAVES;
    }
}
