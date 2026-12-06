package me.model.arsenalWorkshop.toolskin;

import me.model.arsenalWorkshop.config.loader.ConfigException;
import me.model.arsenalWorkshop.item.ItemResolver;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class ToolSkinRegistry {
    private final Map<String, ToolSkin> skins = new LinkedHashMap<>();

    /** Rereads {@code skins:}. Every id must be an existing ItemsAdder item, otherwise loading aborts naming it. */
    public void load(FileConfiguration configuration, ItemResolver itemResolver) {
        Objects.requireNonNull(configuration, "configuration");
        Objects.requireNonNull(itemResolver, "itemResolver");

        skins.clear();

        List<String> ids = configuration.getStringList("skins");

        for (String id : ids) {
            if (id == null || id.isBlank()) throw new ConfigException("skins/tool_skins.yml: blank skin id.");
            if (skins.containsKey(id)) throw new ConfigException("skins/tool_skins.yml: duplicate skin '" + id + "'.");
            if (!itemResolver.exists(id)) throw new ConfigException("skins/tool_skins.yml: skin '" + id + "' is not an existing item.");

            skins.put(id, new ToolSkin(id, itemResolver.create(id, 1).getType()));
        }
    }

    public ToolSkin get(String itemId) {
        return skins.get(itemId);
    }

    public boolean contains(String itemId) {
        return skins.containsKey(itemId);
    }

    public Collection<ToolSkin> values() {
        return skins.values();
    }
}
