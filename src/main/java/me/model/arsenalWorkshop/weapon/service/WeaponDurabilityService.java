package me.model.arsenalWorkshop.weapon.service;

import me.model.arsenalWorkshop.weapon.data.WeaponItemData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Objects;

/**
 * Gun wear, shown as the item's vanilla durability bar (ItemsAdder {@code durability.max_durability});
 * items without a durability bar never wear out. The weapon's {@code shots_per_point} shots cost
 * one point, tracked in the item's PersistentDataContainer. A worn gun gets worse before it fails: at or
 * below {@link #WORN} of its durability it jams more often, at or below {@link #BADLY_WORN} it also spreads
 * its shots more. A gun at 0 durability explodes in the shooter's hands when the trigger is pulled.
 */
public final class WeaponDurabilityService {
    public static final double WORN = 0.30;
    public static final double BADLY_WORN = 0.15;
    public static final double WORN_EXTRA_JAM = 0.03;
    public static final double BADLY_WORN_EXTRA_JAM = 0.08;
    public static final double BADLY_WORN_SPREAD = 1.5;
    public static final double EXPLOSION_DAMAGE = 12.0;

    private final WeaponItemData weaponItemData;

    public WeaponDurabilityService(WeaponItemData weaponItemData) {
        this.weaponItemData = Objects.requireNonNull(weaponItemData, "weaponItemData");
    }

    /** @return true when the weapon has a durability bar and none is left. */
    public boolean isBroken(ItemStack item) {
        if (!(meta(item) instanceof Damageable damageable)) return false;

        int max = maxDurability(item, damageable);

        return max > 0 && damageable.getDamage() >= max;
    }

    /** Remaining durability from 0 to 1; 1 for a weapon without a durability bar. */
    public double remaining(ItemStack item) {
        if (!(meta(item) instanceof Damageable damageable)) return 1.0;

        int max = maxDurability(item, damageable);
        if (max <= 0) return 1.0;

        return Math.max(0.0, 1.0 - (double) damageable.getDamage() / max);
    }

    /** Added to the weapon's own jam chance while it is worn. */
    public double extraJamChance(ItemStack item) {
        double remaining = remaining(item);

        if (remaining <= BADLY_WORN) return BADLY_WORN_EXTRA_JAM;
        if (remaining <= WORN) return WORN_EXTRA_JAM;
        return 0.0;
    }

    /** Spread multiplier of a badly worn weapon (1 = none). */
    public double spreadMultiplier(ItemStack item) {
        return remaining(item) <= BADLY_WORN ? BADLY_WORN_SPREAD : 1.0;
    }

    /** Counts one shot and removes a durability point every {@code shotsPerPoint} shots. */
    public void registerShot(Player player, ItemStack item, int shotsPerPoint) {
        if (!(meta(item) instanceof Damageable damageable)) return;

        int max = maxDurability(item, damageable);
        if (max <= 0) return;

        int shots = weaponItemData.readShotCount(item) + 1;

        if (shots < shotsPerPoint) {
            weaponItemData.writeShotCount(item, shots);
            return;
        }

        weaponItemData.writeShotCount(item, 0);

        // Re-read the meta: writeShotCount replaced it.
        damageable = (Damageable) item.getItemMeta();
        int damage = Math.min(max, damageable.getDamage() + 1);
        damageable.setDamage(damage);
        item.setItemMeta(damageable);

        double before = 1.0 - (double) (damage - 1) / max;
        double after = 1.0 - (double) damage / max;

        if (damage >= max) {
            player.sendMessage(Component.text("Your weapon is worn out! Firing it again will make it explode.", NamedTextColor.RED));
        } else if (before > BADLY_WORN && after <= BADLY_WORN) {
            player.sendMessage(Component.text("Your weapon is badly worn: it jams often and shoots less accurately.", NamedTextColor.RED));
        } else if (before > WORN && after <= WORN) {
            player.sendMessage(Component.text("Your weapon is getting worn and may jam.", NamedTextColor.GOLD));
        }
    }

    /** Destroys the held weapon with an explosion that hurts the shooter. */
    public void explode(Player player) {
        Location location = player.getLocation().add(0, 1.0, 0);

        player.getInventory().setItem(EquipmentSlot.HAND, null);

        location.getWorld().spawnParticle(Particle.EXPLOSION, location, 1);
        location.getWorld().playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 1.0f);

        player.damage(EXPLOSION_DAMAGE);
        player.sendMessage(Component.text("Your weapon exploded in your hands!", NamedTextColor.DARK_RED));
    }

    private ItemMeta meta(ItemStack item) {
        return item == null || item.getType().isAir() ? null : item.getItemMeta();
    }

    /** Max durability as set on the item (ItemsAdder writes it as the max_damage component). */
    private int maxDurability(ItemStack item, Damageable damageable) {
        return damageable.hasMaxDamage() ? damageable.getMaxDamage() : item.getType().getMaxDurability();
    }
}
