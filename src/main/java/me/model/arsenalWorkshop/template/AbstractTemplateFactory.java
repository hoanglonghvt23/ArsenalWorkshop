package me.model.arsenalWorkshop.template;

import org.bukkit.configuration.ConfigurationSection;

public abstract class AbstractTemplateFactory<T extends AbstractTemplate> implements TemplateFactory<T> {
    protected <B extends AbstractTemplate.Builder<B>> B applyCommonFields(
            B builder, String id, ConfigurationSection section) {
        return builder.id(id).displayName(section.getString("display_name", id)).enabled(section.getBoolean("enabled", true));
    }
}