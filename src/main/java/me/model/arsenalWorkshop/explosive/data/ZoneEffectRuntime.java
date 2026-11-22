package me.model.arsenalWorkshop.explosive.data;

import me.model.arsenalWorkshop.explosive.effect.ZoneEffectTemplate;

import java.util.Objects;
import java.util.UUID;

public final class ZoneEffectRuntime extends PersistentEffectRuntime {
    private final ZoneEffectTemplate template;
    private int pulseAccumulator;
    private boolean first = true;

    public ZoneEffectRuntime(UUID worldId, double x, double y, double z, ZoneEffectTemplate template) {
        super(worldId, x, y, z, template.durationTicks());
        this.template = Objects.requireNonNull(template, "template");
    }

    public ZoneEffectTemplate getTemplate() {
        return template;
    }

    /** @return true when a pulse is due (the first call always pulses so the zone acts immediately). */
    public boolean advanceAndShouldPulse(int ticks) {
        advance(ticks);

        if (isExpired()) return false;

        if (first) {
            first = false;
            return true;
        }

        pulseAccumulator += ticks;
        if (pulseAccumulator < template.pulseIntervalTicks()) return false;
        pulseAccumulator %= template.pulseIntervalTicks();
        return true;
    }
}
