package me.model.arsenalWorkshop.player.skin;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * PlaceholderAPI expansion {@code arsenal}: {@code %arsenal_owns_<skin>%} is {@code true} when the player owns the
 * unlockable skin, so a DeluxeMenus shop can hide or block the buy button. A skin id without a namespace means
 * {@code arsenal:<id>}. Only ids and the current {@link PlayerSkinService} are held; it is unregistered on reload.
 */
public final class SkinPlaceholders extends PlaceholderExpansion {
    private final PlayerSkinService skinService;

    public SkinPlaceholders(PlayerSkinService skinService) {
        this.skinService = skinService;
    }

    @Override public @NotNull String getIdentifier() { return "arsenal"; }

    @Override public @NotNull String getAuthor() { return "ArsenalWorkshop"; }

    @Override public @NotNull String getVersion() { return "1.0"; }

    /** Kept registered by PlaceholderAPI itself across /papi reload; the plugin unregisters it explicitly. */
    @Override public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        String lower = params.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("owns_")) return null;
        if (player == null) return "false";

        String skinId = params.substring("owns_".length());
        if (!skinId.contains(":")) skinId = "arsenal:" + skinId;
        return String.valueOf(skinService.isLoaded(player.getUniqueId())
                && skinService.ownsUnlockedSkin(player.getUniqueId(), skinId));
    }
}
