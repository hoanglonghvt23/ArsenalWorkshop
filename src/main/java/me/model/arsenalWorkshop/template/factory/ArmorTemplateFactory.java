package me.model.arsenalWorkshop.template.factory;

import me.model.arsenalWorkshop.armor.template.ArmorTemplate;
import me.model.arsenalWorkshop.armor.type.ArmorSlot;
import me.model.arsenalWorkshop.template.AbstractTemplateFactory;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Objects;

/** Creates armor templates for one slot; the slot is defined by the file the entries come from. */
public final class ArmorTemplateFactory extends AbstractTemplateFactory<ArmorTemplate> {
    private final ArmorSlot slot;

    public ArmorTemplateFactory(ArmorSlot slot) {
        this.slot = Objects.requireNonNull(slot, "slot");
    }

    @Override
    public ArmorTemplate create(String id, ConfigurationSection section) {
        try {
            return applyCommonFields(ArmorTemplate.builder(), id, section)
                    .slot(slot)
                    .blockRatio(section.getDouble("block_ratio", 0.0))
                    .penetrationThreshold(section.getDouble("penetration_threshold", 0.5))
                    .build();
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid armor '" + id + "' in " + slot.getFileName() + ": " + exception.getMessage(), exception);
        }
    }
}
