package me.model.arsenalWorkshop.explosive.data;

import me.model.arsenalWorkshop.explosive.ActivePersistentEffectRegistry;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;

import java.util.UUID;

public record ExplosiveEffectContext(
        Server server,
        World world,
        Location origin,
        UUID ownerId,
        ActivePersistentEffectRegistry persistentEffectRegistry
) {
}