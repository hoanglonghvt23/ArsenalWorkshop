package me.model.arsenalWorkshop.template.factory;

import me.model.arsenalWorkshop.template.AbstractTemplateFactory;
import me.model.arsenalWorkshop.magazine.MagazineTemplate;
import org.bukkit.configuration.ConfigurationSection;

public final class MagazineTemplateFactory extends AbstractTemplateFactory<MagazineTemplate> {

    @Override
    public MagazineTemplate create(String id, ConfigurationSection section) {
        MagazineTemplate.Builder builder = applyCommonFields(MagazineTemplate.builder(), id, section);

        builder.ammoId(section.getString("ammo_id"));
        builder.capacity(section.getInt("capacity", 0));

        return builder.build();
    }
}