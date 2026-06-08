package br.com.vrosa.witchcraft.paper.drawing;

import br.com.vrosa.airbrush.platform.Pose;
import org.bukkit.entity.ItemDisplay;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

final class DrawingSession {

    final UUID strokeId = UUID.randomUUID();
    final int rgb;
    final float width;
    final double inkMax;
    double ink;
    boolean depleted;

    final List<Pose> samples = new ArrayList<>();
    final List<ItemDisplay> preview = new ArrayList<>();
    ItemDisplay rubberband;

    DrawingSession(int rgb, float width, double ink, double inkMax) {
        this.rgb = rgb;
        this.width = width;
        this.ink = ink;
        this.inkMax = inkMax;
    }
}
