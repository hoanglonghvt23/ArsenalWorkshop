package me.model.arsenalWorkshop.player.listener;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.player.skin.PlayerSkinService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;

public final class PlayerSkinListener implements Listener {

    private final ArsenalWorkshop plugin;
    private final PlayerSkinService skinService;

    public PlayerSkinListener(ArsenalWorkshop plugin, PlayerSkinService skinService) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.skinService = Objects.requireNonNull(skinService, "skinService");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();

        skinService.load(playerId).exceptionally(throwable -> {
            plugin.getLogger().log(Level.SEVERE, "Failed to load weapon skins for player " + playerId, throwable);
            return null;
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        skinService.unload(event.getPlayer().getUniqueId());
    }
}