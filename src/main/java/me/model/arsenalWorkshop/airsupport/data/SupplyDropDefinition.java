package me.model.arsenalWorkshop.airsupport.data;

import me.model.arsenalWorkshop.template.Template;
import org.bukkit.Color;

import java.util.List;
import java.util.Objects;

public record SupplyDropDefinition(
        String id,
        String displayName,
        boolean enabled,
        boolean manual,
        boolean auto,
        int minRolls,
        int maxRolls,
        List<LootEntry> entries,
        boolean parachute,
        Smoke smoke,
        boolean announceLanding
) implements Template {

    /** Colored smoke column rising from a landed chest. */
    public record Smoke(Color color, int durationTicks) {
        public Smoke {
            Objects.requireNonNull(color, "color");

            if (durationTicks <= 0) throw new IllegalArgumentException("smoke duration must be > 0");
        }
    }

    public SupplyDropDefinition {
        Objects.requireNonNull(id, "id");

        if (displayName == null || displayName.isBlank()) displayName = id;
        if (minRolls < 1) throw new IllegalArgumentException("rolls.min must be >= 1");
        if (maxRolls < minRolls) throw new IllegalArgumentException("rolls.max must be >= rolls.min");
        if (entries == null || entries.isEmpty()) throw new IllegalArgumentException("entries must not be empty");

        entries = List.copyOf(entries);
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
