package br.com.vrosa.witchcraft.paper.drawing;

import br.com.vrosa.witchcraft.paper.tool.PencilKeys;
import net.kyori.adventure.key.Key;
import org.bukkit.NamespacedKey;

final class SegmentKeys {

    static final NamespacedKey STROKE_ID = new NamespacedKey(PencilKeys.NAMESPACE, "stroke_id");
    static final NamespacedKey COLOR = new NamespacedKey(PencilKeys.NAMESPACE, "segment_color");

    static final Key MODEL = Key.key(PencilKeys.NAMESPACE, "drawing_segment");

    private SegmentKeys() {
    }
}
