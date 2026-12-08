package me.model.arsenalWorkshop.repair;

import org.bukkit.entity.Player;

/** Something in the world (a vehicle) that a repair kit can restore. */
public interface RepairTarget {
    /** Current health and full health. */
    double health();

    double maxHealth();

    /** Repair time when everything is missing. */
    double fullSeconds();

    /** False once the target is gone, has moved or is too far from the player. */
    boolean canContinue(Player player);

    void restore();
}
