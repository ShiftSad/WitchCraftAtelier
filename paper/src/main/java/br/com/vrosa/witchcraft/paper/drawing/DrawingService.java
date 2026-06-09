package br.com.vrosa.witchcraft.paper.drawing;

import br.com.vrosa.airbrush.core.render.Curve;
import br.com.vrosa.airbrush.platform.Pose;
import br.com.vrosa.airbrush.platform.Vec3;
import br.com.vrosa.witchcraft.paper.platform.BukkitWorldRef;
import br.com.vrosa.witchcraft.paper.tool.Pencil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class DrawingService {

    private static final double SPACING_PER_WIDTH = 2.0;
    private static final double MIN_PARTIAL = 1.0e-3;
    private static final int SMOOTH_ITERATIONS = 2;
    private static final double INK_PER_AREA = 40.0;
    private static final int BAR_LENGTH = 20;
    private static final double CONNECT_EPSILON = 1.0e-3;

    private final Map<UUID, DrawingSession> sessions = new HashMap<>();
    private final SurfaceRaycaster raycaster;
    private final StrokeRenderer renderer;

    public DrawingService(@NotNull SurfaceRaycaster raycaster, @NotNull StrokeRenderer renderer) {
        this.raycaster = raycaster;
        this.renderer = renderer;
    }

    public void tick(@NotNull Player player) {
        final var session = sessions.get(player.getUniqueId());
        if (session != null) {
            player.sendActionBar(inkBar(session.ink, session.inkMax));
            extend(session, raycaster.current(player));
            return;
        }
        final var held = player.getInventory().getItemInMainHand();
        if (Pencil.isPencil(held)) player.sendActionBar(inkBar(Pencil.ink(held), Pencil.inkMax(held)));
    }

    public void handle(@NotNull Player player, boolean right) {
        final var session = sessions.get(player.getUniqueId());
        if (session == null) {
            if (right && raycaster.current(player) != null) start(player);
            return;
        }
        if (right) finish(player, session);
        else cancel(player, session);
    }

    public void removePlayer(@NotNull UUID uuid) {
        final var session = sessions.remove(uuid);
        if (session != null) discard(session);
    }

    private void start(@NotNull Player player) {
        final var item = player.getInventory().getItemInMainHand();
        final double ink = Pencil.ink(item);
        if (ink <= 0) {
            player.sendActionBar(Component.text("Sem tinta", NamedTextColor.RED));
            return;
        }
        sessions.put(player.getUniqueId(),
                new DrawingSession(Pencil.color(item), Pencil.thickness(item), ink, Pencil.inkMax(item)));
    }

    private void extend(@NotNull DrawingSession s, @Nullable Pose pointer) {
        if (pointer == null) return;
        if (s.samples.isEmpty()) {
            s.samples.add(pointer.copy());
            return;
        }
        final var last = s.samples.getLast();
        if (!last.sameWorld(pointer) || s.depleted) return;

        final double spacing = s.width * SPACING_PER_WIDTH;
        final double distanceSquared = last.position().distanceSquared(pointer.position());
        if (distanceSquared >= spacing * spacing) {
            final double cost = INK_PER_AREA * Math.sqrt(distanceSquared) * s.width;
            if (s.ink - cost < 0) {
                s.depleted = true;
                removeRubberband(s);
                return;
            }
            s.ink -= cost;
            final var segment = renderer.spawn(world(last), last.position(), s.rgb, false);
            renderer.orient(segment, last, pointer.position(), s.width);
            s.preview.add(segment);
            s.samples.add(pointer.copy());
            removeRubberband(s);
            return;
        }
        if (s.rubberband == null || !s.rubberband.isValid()) {
            s.rubberband = renderer.spawn(world(last), last.position(), s.rgb, false);
        }
        renderer.orient(s.rubberband, last, pointer.position(), s.width);
    }

    private void finish(@NotNull Player player, @NotNull DrawingSession s) {
        sessions.remove(player.getUniqueId());

        final var pointer = raycaster.current(player);
        if (pointer != null && !s.depleted && !s.samples.isEmpty()) {
            final var last = s.samples.getLast();
            if (last.sameWorld(pointer)
                    && last.position().distanceSquared(pointer.position()) > MIN_PARTIAL * MIN_PARTIAL) {
                s.samples.add(pointer.copy());
            }
        }
        discard(s);
        persistInk(player, s);
        if (s.samples.size() < 2) return;

        final var points = Curve.chaikin(s.samples, SMOOTH_ITERATIONS);
        final var world = world(points.getFirst());
        final var segments = new ArrayList<ItemDisplay>();
        for (int i = 0; i < points.size() - 1; i++) {
            spawnSegment(segments, world, points.get(i), points.get(i + 1), s);
        }

        final var component = connectedComponent(world, segments);
        if (CircleDetector.isCircle(component.stream().map(DrawingService::toSegment).toList())) onCircle(player, component);
    }

    private @NotNull List<ItemDisplay> connectedComponent(@NotNull World world, @NotNull List<ItemDisplay> seed) {
        final var visited = new HashSet<>(seed);
        final var queue = new ArrayDeque<>(seed);
        while (!queue.isEmpty()) {
            final var current = queue.poll();
            final var origin = position(current);
            final double reach = segmentReach(current);
            for (final var entity : world.getNearbyEntities(current.getLocation(), reach, reach, reach)) {
                if (!(entity instanceof ItemDisplay display) || visited.contains(display)) continue;
                if (!display.getPersistentDataContainer().has(SegmentKeys.STROKE_ID, PersistentDataType.STRING)) continue;
                if (origin.distanceSquared(position(display)) > reach * reach) continue;
                visited.add(display);
                queue.add(display);
            }
        }
        return List.copyOf(visited);
    }

    private static double segmentReach(@NotNull ItemDisplay segment) {
        final var scale = segment.getTransformation().getScale();
        return scale.z() + scale.x() + CONNECT_EPSILON;
    }

    private void spawnSegment(
            @NotNull List<ItemDisplay> segments,
            @NotNull World world,
            @NotNull Pose from,
            @NotNull Pose to,
            @NotNull DrawingSession s) {
        if (!from.sameWorld(to)) return;
        final var segment = renderer.spawn(world, from.position(), s.rgb, true);
        renderer.orient(segment, from, to.position(), s.width);
        renderer.tag(segment, s.strokeId, s.rgb);
        segments.add(segment);
    }

    private void onCircle(@NotNull Player player, @NotNull List<ItemDisplay> ring) {
        player.sendMessage(Component.text("Círculo detectado!", NamedTextColor.LIGHT_PURPLE));
        for (final var segment : ring) {
            final Integer rgb = segment.getPersistentDataContainer().get(SegmentKeys.COLOR, PersistentDataType.INTEGER);
            segment.setGlowing(true);
            segment.setGlowColorOverride(Color.fromRGB((rgb == null ? 0 : rgb) & 0xFFFFFF));
        }
    }

    private static @NotNull Vec3 position(@NotNull ItemDisplay segment) {
        final var location = segment.getLocation();
        return new Vec3(location.getX(), location.getY(), location.getZ());
    }

    private static @NotNull CircleDetector.Segment toSegment(@NotNull ItemDisplay segment) {
        final var transformation = segment.getTransformation();
        final double length = transformation.getScale().z();
        final var forward = transformation.getLeftRotation().transform(new Vector3f(0f, 0f, 1f));
        final var from = position(segment);
        final var to = new Vec3(
                from.x() + forward.x() * length,
                from.y() + forward.y() * length,
                from.z() + forward.z() * length);
        return new CircleDetector.Segment(from, to, transformation.getScale().x());
    }

    private void cancel(@NotNull Player player, @NotNull DrawingSession s) {
        sessions.remove(player.getUniqueId());
        discard(s);
    }

    private void persistInk(@NotNull Player player, @NotNull DrawingSession s) {
        final var held = player.getInventory().getItemInMainHand();
        if (!Pencil.isPencil(held) || Pencil.thickness(held) != s.width) return;
        player.getInventory().setItemInMainHand(Pencil.withInk(held, s.ink));
    }

    private void discard(@NotNull DrawingSession s) {
        for (final var segment : s.preview) {
            if (segment.isValid()) segment.remove();
        }
        s.preview.clear();
        removeRubberband(s);
    }

    private static void removeRubberband(@NotNull DrawingSession s) {
        if (s.rubberband != null && s.rubberband.isValid()) s.rubberband.remove();
        s.rubberband = null;
    }

    private static @NotNull World world(@NotNull Pose pose) {
        return ((BukkitWorldRef) pose.world()).handle();
    }

    private static @NotNull Component inkBar(double ink, double inkMax) {
        final double percent = inkMax <= 0 ? 0 : Math.clamp(ink / inkMax, 0.0, 1.0);
        final int filled = (int) Math.round(percent * BAR_LENGTH);
        final TextColor color = percent > 0.5 ? NamedTextColor.GREEN
                : percent > 0.2 ? NamedTextColor.YELLOW : NamedTextColor.RED;
        return Component.text("Tinta ", NamedTextColor.GRAY)
                .append(Component.text("█".repeat(filled), color))
                .append(Component.text("█".repeat(BAR_LENGTH - filled), NamedTextColor.DARK_GRAY))
                .append(Component.text(" " + (int) Math.round(percent * 100) + "%", NamedTextColor.WHITE));
    }
}
