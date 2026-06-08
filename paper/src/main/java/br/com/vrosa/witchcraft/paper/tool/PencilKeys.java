package br.com.vrosa.witchcraft.paper.tool;

import org.bukkit.NamespacedKey;

public final class PencilKeys {

    public static final String NAMESPACE = "witchcraft";

    public static final NamespacedKey ITEM_TYPE = new NamespacedKey(NAMESPACE, "item_type");
    public static final NamespacedKey THICKNESS = new NamespacedKey(NAMESPACE, "thickness");
    public static final NamespacedKey INK = new NamespacedKey(NAMESPACE, "ink");
    public static final NamespacedKey INK_MAX = new NamespacedKey(NAMESPACE, "ink_max");
    public static final NamespacedKey COLOR = new NamespacedKey(NAMESPACE, "color");

    public static final NamespacedKey MODEL = new NamespacedKey(NAMESPACE, "pencil");

    private PencilKeys() {
    }
}
