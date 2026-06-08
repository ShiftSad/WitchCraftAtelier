package br.com.vrosa.witchcraft.paper.tool;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class Pencil {

    public static final double CAPACITY = 100.0;
    public static final int BLACK = 0x000000;

    private Pencil() {
    }

    public static @NotNull ItemStack create(float thickness, int color) {
        final var item = new ItemStack(Material.CARROT_ON_A_STICK);
        item.editMeta(meta -> {
            final var pdc = meta.getPersistentDataContainer();
            pdc.set(PencilKeys.ITEM_TYPE, PersistentDataType.STRING, "pencil");
            pdc.set(PencilKeys.THICKNESS, PersistentDataType.FLOAT, thickness);
            pdc.set(PencilKeys.INK, PersistentDataType.DOUBLE, CAPACITY);
            pdc.set(PencilKeys.INK_MAX, PersistentDataType.DOUBLE, CAPACITY);
            pdc.set(PencilKeys.COLOR, PersistentDataType.INTEGER, color & 0xFFFFFF);
            meta.setItemModel(PencilKeys.MODEL);
            meta.displayName(Component.text("Caneta", NamedTextColor.WHITE)
                    .decoration(TextDecoration.ITALIC, false));
        });
        applyTint(item, color);
        return item;
    }

    public static boolean isPencil(@Nullable ItemStack item) {
        if (item == null || item.getType() != Material.CARROT_ON_A_STICK || !item.hasItemMeta()) return false;
        return "pencil".equals(item.getItemMeta().getPersistentDataContainer()
                .get(PencilKeys.ITEM_TYPE, PersistentDataType.STRING));
    }

    public static float thickness(@NotNull ItemStack item) {
        return read(item, PencilKeys.THICKNESS, PersistentDataType.FLOAT, 0.05f);
    }

    public static double ink(@NotNull ItemStack item) {
        return read(item, PencilKeys.INK, PersistentDataType.DOUBLE, 0.0);
    }

    public static double inkMax(@NotNull ItemStack item) {
        return read(item, PencilKeys.INK_MAX, PersistentDataType.DOUBLE, CAPACITY);
    }

    public static int color(@NotNull ItemStack item) {
        return read(item, PencilKeys.COLOR, PersistentDataType.INTEGER, BLACK);
    }

    public static @NotNull ItemStack withInk(@NotNull ItemStack item, double ink) {
        final var copy = item.clone();
        copy.editMeta(meta -> meta.getPersistentDataContainer().set(PencilKeys.INK, PersistentDataType.DOUBLE, ink));
        applyTint(copy, color(copy));
        return copy;
    }

    private static void applyTint(@NotNull ItemStack item, int color) {
        item.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData()
                .addColor(Color.WHITE)
                .addColor(Color.fromRGB(color & 0xFFFFFF))
                .build());
    }

    private static <P, C> C read(@NotNull ItemStack item, @NotNull NamespacedKey key,
                                 @NotNull PersistentDataType<P, C> type, C fallback) {
        if (!item.hasItemMeta()) return fallback;
        final C value = item.getItemMeta().getPersistentDataContainer().get(key, type);
        return value == null ? fallback : value;
    }
}
