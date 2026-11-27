package me.model.arsenalWorkshop.explosive.data;

import me.model.arsenalWorkshop.explosive.effect.SmokeEffectTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class SmokeEffectRuntime extends PersistentEffectRuntime {
    private final SmokeEffectTemplate template;
    private int updateAccumulator;
    private final List<SmokeBox> boxes = new ArrayList<>();
    private boolean solidSpawned;
    private boolean shrinking;

    /** One block display of the opaque body: ids and numbers only, never entity references. */
    public record SmokeBox(UUID entityId, float yaw, boolean inverted) {
    }

    public SmokeEffectRuntime(UUID worldId, double x, double y, double z, SmokeEffectTemplate template) {
        super(worldId, x, y, z, template.durationTicks());
        this.template = Objects.requireNonNull(template, "template");
    }

    public List<SmokeBox> getBoxes() {
        return boxes;
    }

    public boolean isSolidSpawned() {
        return solidSpawned;
    }

    public void setSolidSpawned(boolean solidSpawned) {
        this.solidSpawned = solidSpawned;
    }

    public boolean isShrinking() {
        return shrinking;
    }

    public void setShrinking(boolean shrinking) {
        this.shrinking = shrinking;
    }

    public SmokeEffectTemplate getTemplate() {
        return template;
    }

    public boolean advanceAndShouldRender(int ticks) {
        advance(ticks);
        updateAccumulator += ticks;
        if (updateAccumulator < template.updateIntervalTicks()) return false;
        updateAccumulator %= template.updateIntervalTicks();
        return !isExpired();
    }

    public double getCurrentRadius() {
        if (template.expandTicks() <= 0) return template.radius();
        double progress = Math.min(1.0, (double) getElapsedTicks() / template.expandTicks());
        return Math.max(0.25, template.radius() * progress);
    }
}