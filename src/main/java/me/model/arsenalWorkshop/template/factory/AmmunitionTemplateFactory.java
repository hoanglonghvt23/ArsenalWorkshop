package me.model.arsenalWorkshop.template.factory;

import me.model.arsenalWorkshop.ammunition.template.AmmunitionTemplate;
import me.model.arsenalWorkshop.template.AbstractTemplateFactory;
import org.bukkit.configuration.ConfigurationSection;

public final class AmmunitionTemplateFactory extends AbstractTemplateFactory<AmmunitionTemplate> {

    @Override
    public AmmunitionTemplate create(String id, ConfigurationSection section) {
        AmmunitionTemplate.Builder builder = applyCommonFields(AmmunitionTemplate.builder(), id, section);

        return builder.build();
    }
}