package me.model.arsenalWorkshop.template;

import org.bukkit.configuration.ConfigurationSection;

public interface TemplateFactory<T extends Template> {
    T create(String id, ConfigurationSection section);
}