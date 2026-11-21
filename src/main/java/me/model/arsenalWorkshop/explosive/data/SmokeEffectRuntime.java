package me.model.arsenalWorkshop.explosive.data;

import me.model.arsenalWorkshop.explosive.effect.SmokeEffectTemplate;

import java.util.Objects;
import java.util.UUID;

public final class SmokeEffectRuntime extends PersistentEffectRuntime {
    private final SmokeEffectTemplate template;
    private int updateAccumulator;

    public SmokeEffectRuntime(UUID worldId, double x, double y, double z, SmokeEffectTemplate template) {
        super(worldId, x, y, z, template.durationTicks());
        this.template = Objects.requireNonNull(template, "template");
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