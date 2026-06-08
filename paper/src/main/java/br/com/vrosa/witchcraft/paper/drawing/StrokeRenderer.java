package br.com.vrosa.witchcraft.paper.drawing;

import br.com.vrosa.airbrush.platform.Pose;
import br.com.vrosa.airbrush.platform.Transform;
import br.com.vrosa.airbrush.platform.Vec3;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.UUID;

public final class StrokeRenderer {

    private static final Display.Brightness FULL_BRIGHT = new Display.Brightness(15, 15);
    private static final float DEPTH = 0.03f;
    private static final float SURFACE_OFFSET = 0.005f;
    private static final float EPSILON = 1.0e-4f;

    public @NotNull ItemDisplay spawn(@NotNull World world, @NotNull Vec3 at, int rgb, boolean persistent) {
        final var location = new Location(world, at.x(), at.y(), at.z());
        return world.spawn(location, ItemDisplay.class, display -> {
            display.setPersistent(persistent);
            display.setBrightness(FULL_BRIGHT);
            display.setItemStack(tintedPaper(rgb));
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            display.setTransformation(toBukkit(Transform.empty()));
        });
    }

    public void orient(@NotNull ItemDisplay display, @NotNull Pose from, @NotNull Vec3 to, float width) {
        display.setTransformation(toBukkit(transform(from.position(), to, from.normal(), width)));
    }

    public void tag(@NotNull ItemDisplay display, @NotNull UUID strokeId, int rgb) {
        final var pdc = display.getPersistentDataContainer();
        pdc.set(SegmentKeys.STROKE_ID, PersistentDataType.STRING, strokeId.toString());
        pdc.set(SegmentKeys.COLOR, PersistentDataType.INTEGER, rgb & 0xFFFFFF);
    }

    private static @NotNull ItemStack tintedPaper(int rgb) {
        final var item = ItemStack.of(Material.PAPER);
        item.setData(DataComponentTypes.ITEM_MODEL, SegmentKeys.MODEL);
        item.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData()
                .addColor(Color.fromRGB(rgb & 0xFFFFFF))
                .build());
        return item;
    }

    private static @NotNull Transformation toBukkit(@NotNull Transform t) {
        return new Transformation(
                new Vector3f(t.translation()),
                new Quaternionf(t.leftRotation()),
                new Vector3f(t.scale()),
                new Quaternionf(t.rightRotation()));
    }

    private static @NotNull Transform transform(@NotNull Vec3 from, @NotNull Vec3 to, @NotNull Vector3f normal, float width) {
        final var forward = new Vector3f(
                (float) (to.x() - from.x()),
                (float) (to.y() - from.y()),
                (float) (to.z() - from.z()));

        final float length = forward.length();
        if (length < EPSILON) return Transform.empty();
        forward.div(length);

        final var n = new Vector3f(normal);
        if (n.lengthSquared() < EPSILON) n.set(0f, 1f, 0f);
        n.normalize();

        final var right = new Vector3f(n).cross(forward);
        if (right.lengthSquared() < EPSILON) {
            final var rotation = new Quaternionf().rotationTo(new Vector3f(0f, 0f, 1f), forward);
            final var off = rotation.transform(new Vector3f(0f, 0f, length / 2f), new Vector3f());
            return new Transform(off, rotation, new Vector3f(width, DEPTH, length), new Quaternionf());
        }
        right.normalize();
        final var up = new Vector3f(forward).cross(right).normalize();

        final var rotation = new Quaternionf().setFromNormalized(new Matrix3f(
                right.x, right.y, right.z,
                up.x, up.y, up.z,
                forward.x, forward.y, forward.z));

        final var offset = rotation.transform(
                new Vector3f(0f, SURFACE_OFFSET + DEPTH / 2f, length / 2f), new Vector3f());
        return new Transform(offset, rotation, new Vector3f(width, DEPTH, length), new Quaternionf());
    }
}
