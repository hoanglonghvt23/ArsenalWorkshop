package me.model.arsenalWorkshop.airsupport.data;

import me.model.arsenalWorkshop.template.Template;

import java.util.List;
import java.util.Objects;

public record SupplyDropDefinition(
        String id,
        boolean enabled,
        boolean manual,
        boolean auto,
        int minRolls,
        int maxRolls,
        List<LootEntry> entries
) implements Template {

    public SupplyDropDefinition {
        Objects.requireNonNull(id, "id");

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
        return id;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
