package me.model.arsenalWorkshop.vehicle;

import com.palmergames.bukkit.towny.object.TownyPermission;
import com.palmergames.bukkit.towny.utils.PlayerCacheUtil;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.LocalPlayer;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * Asks Towny and WorldGuard (both soft dependencies) whether a player may build at a spot. Each plugin's classes
 * sit in their own nested class, which is only loaded when that plugin is installed.
 */
public final class BuildProtection {
    private BuildProtection() {
    }

    public static boolean canBuild(Player player, Location location) {
        if (Bukkit.getPluginManager().isPluginEnabled("WorldGuard") && !WorldGuardCheck.canBuild(player, location)) return false;
        return !Bukkit.getPluginManager().isPluginEnabled("Towny") || TownyCheck.canBuild(player, location);
    }

    private static final class WorldGuardCheck {
        static boolean canBuild(Player player, Location location) {
            LocalPlayer local = WorldGuardPlugin.inst().wrapPlayer(player);
            if (WorldGuard.getInstance().getPlatform().getSessionManager().hasBypass(local, BukkitAdapter.adapt(location.getWorld()))) return true;
            return WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery()
                    .testBuild(BukkitAdapter.adapt(location), local);
        }
    }

    private static final class TownyCheck {
        static boolean canBuild(Player player, Location location) {
            return PlayerCacheUtil.getCachePermission(player, location, Material.IRON_BLOCK, TownyPermission.ActionType.BUILD);
        }
    }
}
