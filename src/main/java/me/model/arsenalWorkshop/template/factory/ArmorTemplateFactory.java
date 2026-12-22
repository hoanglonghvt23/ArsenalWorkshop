package me.model.arsenalWorkshop.template.factory;

import me.model.arsenalWorkshop.armor.template.ArmorTemplate;
import me.model.arsenalWorkshop.armor.type.ArmorSlot;
import me.model.arsenalWorkshop.template.AbstractTemplateFactory;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.potion.PotionEffectType;

import java.util.Locale;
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
            ArmorTemplate.Builder builder = applyCommonFields(ArmorTemplate.builder(), id, section)
                    .slot(slot)
                    .blockRatio(section.getDouble("block_ratio", 0.0))
                    .penetrationThreshold(section.getDouble("penetration_threshold", 0.5));

            ConfigurationSection effects = section.getConfigurationSection("effects");
            if (effects != null) {
                for (String name : effects.getKeys(false)) {
                    double scale = effects.getDouble(name, 1.0);
                    if (scale < 0.0) throw new IllegalArgumentException("effects." + name + " cannot be negative");
                    builder.effectScale(effectType(name, "effects"), scale);
                }
            }
            ConfigurationSection grant = section.getConfigurationSection("grant");
            if (grant != null) {
                for (String name : grant.getKeys(false)) {
                    int amplifier = grant.getInt(name, 0);
                    if (amplifier < 0 || amplifier > 10) throw new IllegalArgumentException("grant." + name + " must be an amplifier from 0 to 10");
                    builder.grant(effectType(name, "grant"), amplifier);
                }
            }
            return builder.build();
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid armor '" + id + "' in " + slot.getFileName() + ": " + exception.getMessage(), exception);
        }
    }

    private static PotionEffectType effectType(String name, String where) {
        PotionEffectType type = Registry.EFFECT.get(NamespacedKey.minecraft(name.toLowerCase(Locale.ROOT)));
        if (type == null) throw new IllegalArgumentException(where + " has an unknown potion effect '" + name + "'");
        return type;
    }
}
