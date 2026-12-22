package me.model.arsenalWorkshop.medical;

import me.model.arsenalWorkshop.hud.ProgressBar;
import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.item.ItemResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Bleeding, broken legs and the items that treat them. Bleeding and fractures are stored in the player's
 * PersistentDataContainer, so they survive relogging and reloads, and are cured by death. One timer runs
 * only while somebody bleeds or uses a medical item. All numbers are hardcoded on purpose.
 */
public final class MedicalService {
    private static final long TICK_PERIOD = 2L;
    private static final int BLEED_INTERVAL_TICKS = 60;
    private static final double BLEED_DAMAGE = 1.0;
    static final double BULLET_BLEED_CHANCE = 0.40;
    static final double OTHER_BLEED_CHANCE = 0.20;
    static final double MIN_BLEED_DAMAGE = 3.0;
    static final double FRACTURE_FALL_DAMAGE = 5.0;
    private static final double MEDKIT_HEAL = 6.0;
    private static final double FRACTURE_SPEED = -0.35;
    private static final double FRACTURE_JUMP = -0.50;
    private static final double USING_SPEED = -0.60;
    private static final long HEMOSTATIC_MILLIS = 180_000L;

    public enum Treatment {
        FIRST_AID("first aid kit", 3.0),
        BANDAGE("bandage", 6.0),
        MEDKIT("medkit", 8.0),
        HEMOSTATIC("hemostatic drug", 2.0);

        final String label;
        final int ticks;

        Treatment(String label, double seconds) {
            this.label = label;
            this.ticks = (int) Math.round(seconds * 20.0);
        }
    }

    private record Use(Treatment treatment, int slot, int[] elapsed) {
    }

    private final SchedulerManager schedulerManager;
    private final ItemResolver itemResolver;
    private final MedicalSettings settings;
    private final NamespacedKey bleedingKey;
    private final NamespacedKey fractureKey;
    private final NamespacedKey fractureModifierKey;
    private final NamespacedKey usingModifierKey;
    private final NamespacedKey immuneKey;

    private final Set<UUID> bleeding = new HashSet<>();
    private final Map<UUID, Use> uses = new HashMap<>();
    private final Map<UUID, Integer> bleedTimers = new HashMap<>();
    private UUID selfDamaging;
    private BukkitTask task;

    public MedicalService(ArsenalWorkshop plugin, SchedulerManager schedulerManager, ItemResolver itemResolver, MedicalSettings settings) {
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
        this.itemResolver = Objects.requireNonNull(itemResolver, "itemResolver");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.bleedingKey = new NamespacedKey(plugin, "medical_bleeding");
        this.fractureKey = new NamespacedKey(plugin, "medical_fracture");
        this.fractureModifierKey = new NamespacedKey(plugin, "medical_fracture");
        this.usingModifierKey = new NamespacedKey(plugin, "medical_using");
        this.immuneKey = new NamespacedKey(plugin, "medical_bleed_immune_until");
    }

    // ---- items ----

    public boolean isEnabled() {
        return settings.enabled();
    }

    public Treatment treatmentOf(ItemStack item) {
        if (!settings.enabled() || item == null || item.getType().isAir()) return null;
        if (itemResolver.matches(item, settings.firstAid())) return Treatment.FIRST_AID;
        if (itemResolver.matches(item, settings.bandage())) return Treatment.BANDAGE;
        if (itemResolver.matches(item, settings.medkit())) return Treatment.MEDKIT;
        if (itemResolver.matches(item, settings.hemostatic())) return Treatment.HEMOSTATIC;
        return null;
    }

    public boolean isUsing(Player player) {
        return uses.containsKey(player.getUniqueId());
    }

    /** Starts using the item in the main hand. */
    public void startUse(Player player, Treatment treatment) {
        if (isUsing(player)) return;

        boolean bleeds = isBleeding(player);
        boolean fractured = hasFracture(player);
        boolean hurt = player.getHealth() < maxHealth(player);
        boolean useful = switch (treatment) {
            case FIRST_AID, BANDAGE -> bleeds || fractured;
            case MEDKIT -> bleeds || fractured || hurt;
            case HEMOSTATIC -> true;
        };
        if (!useful) {
            player.sendActionBar(Component.text("You don't need a " + treatment.label + ".", NamedTextColor.YELLOW));
            return;
        }

        uses.put(player.getUniqueId(), new Use(treatment, player.getInventory().getHeldItemSlot(), new int[1]));
        setModifier(player, Attribute.MOVEMENT_SPEED, usingModifierKey, USING_SPEED);
        player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 1.0f, 0.8f);
        player.sendActionBar(Component.text("Using " + treatment.label + "...", NamedTextColor.GRAY));
        ensureTimer();
    }

    /** Interrupts a use; nothing is consumed. */
    public void cancelUse(Player player, String reason) {
        Use use = uses.remove(player.getUniqueId());
        if (use == null) return;

        removeModifier(player, Attribute.MOVEMENT_SPEED, usingModifierKey);
        if (reason != null) player.sendActionBar(Component.text(capitalize(use.treatment.label) + " interrupted: " + reason, NamedTextColor.RED));
        stopTimerIfIdle();
    }

    private void finishUse(Player player, Use use) {
        uses.remove(player.getUniqueId());
        removeModifier(player, Attribute.MOVEMENT_SPEED, usingModifierKey);

        ItemStack hand = player.getInventory().getItemInMainHand();
        if (treatmentOf(hand) != use.treatment) return;
        hand.setAmount(hand.getAmount() - 1);

        switch (use.treatment) {
            case FIRST_AID, BANDAGE -> {
                setBleeding(player, false);
                setFracture(player, false);
            }
            case MEDKIT -> {
                setBleeding(player, false);
                setFracture(player, false);
                player.setHealth(Math.min(maxHealth(player), player.getHealth() + MEDKIT_HEAL));
            }
            case HEMOSTATIC -> {
                setBleeding(player, false);
                player.getPersistentDataContainer().set(immuneKey, PersistentDataType.LONG, System.currentTimeMillis() + HEMOSTATIC_MILLIS);
                player.sendMessage(Component.text("Hemostatic drug active: no bleeding for " + HEMOSTATIC_MILLIS / 1000 + " s.", NamedTextColor.GREEN));
            }
        }
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.6f);
        player.sendActionBar(Component.text(capitalize(use.treatment.label) + " applied", NamedTextColor.GREEN));
    }

    // ---- conditions ----

    public boolean isBleeding(Player player) {
        return bleeding.contains(player.getUniqueId());
    }

    /** True while a hemostatic drug is active (wall clock, so it also runs out while offline). */
    public boolean isBleedImmune(Player player) {
        Long until = player.getPersistentDataContainer().get(immuneKey, PersistentDataType.LONG);
        if (until == null) return false;
        if (until > System.currentTimeMillis()) return true;
        player.getPersistentDataContainer().remove(immuneKey);
        return false;
    }

    public boolean hasFracture(Player player) {
        return player.getPersistentDataContainer().has(fractureKey, PersistentDataType.BYTE);
    }

    public void setBleeding(Player player, boolean value) {
        PersistentDataContainer data = player.getPersistentDataContainer();
        if (value) {
            if (!settings.enabled() || isBleedImmune(player) || !bleeding.add(player.getUniqueId())) return;
            data.set(bleedingKey, PersistentDataType.BYTE, (byte) 1);
            bleedTimers.put(player.getUniqueId(), 0);
            player.sendMessage(Component.text("You are bleeding! Use a first aid kit or bandages.", NamedTextColor.DARK_RED));
            ensureTimer();
        } else {
            if (!bleeding.remove(player.getUniqueId())) return;
            data.remove(bleedingKey);
            bleedTimers.remove(player.getUniqueId());
            stopTimerIfIdle();
        }
    }

    public void setFracture(Player player, boolean value) {
        PersistentDataContainer data = player.getPersistentDataContainer();
        if (value) {
            if (!settings.enabled()) return;
            if (!data.has(fractureKey, PersistentDataType.BYTE)) {
                data.set(fractureKey, PersistentDataType.BYTE, (byte) 1);
                player.sendMessage(Component.text("You broke your leg! Use a first aid kit or bandages.", NamedTextColor.DARK_RED));
                player.playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 0.7f, 1.5f);
            }
            applyFractureModifiers(player);
        } else {
            data.remove(fractureKey);
            removeModifier(player, Attribute.MOVEMENT_SPEED, fractureModifierKey);
            removeModifier(player, Attribute.JUMP_STRENGTH, fractureModifierKey);
        }
    }

    /** Join, respawn or reload: rebuild the runtime state from the PersistentDataContainer. */
    public void restore(Player player) {
        PersistentDataContainer data = player.getPersistentDataContainer();
        if (!settings.enabled()) {
            // Locked: no item can treat a saved condition, so drop it instead of leaving the player stuck with it.
            data.remove(bleedingKey);
            data.remove(immuneKey);
            setFracture(player, false);
            return;
        }
        if (data.has(bleedingKey, PersistentDataType.BYTE) && bleeding.add(player.getUniqueId())) {
            bleedTimers.put(player.getUniqueId(), 0);
            ensureTimer();
        }
        if (hasFracture(player)) applyFractureModifiers(player);
    }

    /** Death cures everything. */
    public void cure(Player player) {
        cancelUse(player, null);
        setBleeding(player, false);
        setFracture(player, false);
        player.getPersistentDataContainer().remove(immuneKey);
    }

    /** Quit: drop the runtime state, the PersistentDataContainer keeps the conditions. */
    public void forget(Player player) {
        cancelUse(player, null);
        bleeding.remove(player.getUniqueId());
        bleedTimers.remove(player.getUniqueId());
        stopTimerIfIdle();
    }

    /** True while this service itself is damaging the player (bleeding), so it does not interrupt treatment. */
    public boolean isSelfDamage(Player player) {
        return player.getUniqueId().equals(selfDamaging);
    }

    public void clear() {
        for (UUID id : new HashSet<>(uses.keySet())) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) cancelUse(player, null);
        }
        uses.clear();
        bleeding.clear();
        bleedTimers.clear();
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    // ---- timer ----

    private void tick() {
        Map<Player, Use> finished = new HashMap<>();
        Iterator<Map.Entry<UUID, Use>> useIterator = uses.entrySet().iterator();
        while (useIterator.hasNext()) {
            Map.Entry<UUID, Use> entry = useIterator.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) {
                useIterator.remove();
                continue;
            }
            Use use = entry.getValue();
            if (player.getInventory().getHeldItemSlot() != use.slot || treatmentOf(player.getInventory().getItemInMainHand()) != use.treatment) {
                useIterator.remove();
                removeModifier(player, Attribute.MOVEMENT_SPEED, usingModifierKey);
                player.sendActionBar(Component.text(capitalize(use.treatment.label) + " interrupted", NamedTextColor.RED));
                continue;
            }
            use.elapsed[0] += (int) TICK_PERIOD;
            if (use.elapsed[0] >= use.treatment.ticks) finished.put(player, use);
            else showProgress(player, use);
        }
        // Done after the loop: finishUse removes from the map.
        finished.forEach(this::finishUse);

        for (UUID id : new HashSet<>(bleeding)) {
            Player player = Bukkit.getPlayer(id);
            if (player == null || player.isDead()) continue;

            int elapsed = bleedTimers.merge(id, (int) TICK_PERIOD, Integer::sum);
            if (elapsed % 20 == 0) {
                player.getWorld().spawnParticle(Particle.DUST, player.getLocation().add(0, 0.8, 0), 4, 0.2, 0.3, 0.2,
                        new Particle.DustOptions(Color.fromRGB(140, 0, 0), 1.2f));
            }
            if (elapsed >= BLEED_INTERVAL_TICKS) {
                bleedTimers.put(id, 0);
                selfDamaging = id;
                try {
                    player.damage(BLEED_DAMAGE);
                    coughBlood(player);
                } finally {
                    selfDamaging = null;
                }
            }
        }
        stopTimerIfIdle();
    }

    private void ensureTimer() {
        if (task == null) task = schedulerManager.runTimer(this::tick, TICK_PERIOD, TICK_PERIOD);
    }

    private void stopTimerIfIdle() {
        if (task != null && uses.isEmpty() && bleeding.isEmpty()) {
            task.cancel();
            task = null;
        }
    }

    // ---- attributes ----

    private void applyFractureModifiers(Player player) {
        setModifier(player, Attribute.MOVEMENT_SPEED, fractureModifierKey, FRACTURE_SPEED);
        setModifier(player, Attribute.JUMP_STRENGTH, fractureModifierKey, FRACTURE_JUMP);
    }

    private static void setModifier(Player player, Attribute attribute, NamespacedKey key, double amount) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(key);
        instance.addTransientModifier(new AttributeModifier(key, amount, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }

    private static void removeModifier(Player player, Attribute attribute, NamespacedKey key) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) instance.removeModifier(key);
    }

    private static double maxHealth(Player player) {
        AttributeInstance instance = player.getAttribute(Attribute.MAX_HEALTH);
        return instance == null ? 20.0 : instance.getValue();
    }

    /**
     * "Coughing up blood": a burst of red particles right in front of the bleeding player's eyes, sent only to
     * that player so it reads as first-person feedback. Played on every bleed damage tick.
     */
    private static void coughBlood(Player player) {
        Location eye = player.getEyeLocation();
        Location mouth = eye.clone().add(eye.getDirection().multiply(0.45)).add(0, -0.15, 0);
        player.spawnParticle(Particle.DUST, mouth, 10, 0.12, 0.06, 0.12, 0,
                new Particle.DustOptions(Color.fromRGB(150, 0, 0), 0.9f));
        player.spawnParticle(Particle.BLOCK, mouth, 8, 0.1, 0.05, 0.1, 0, Material.REDSTONE_BLOCK.createBlockData());
    }

    private static void showProgress(Player player, Use use) {
        player.sendActionBar(ProgressBar.line("Using " + use.treatment.label, (double) use.elapsed[0] / use.treatment.ticks));
    }

    private static String capitalize(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
