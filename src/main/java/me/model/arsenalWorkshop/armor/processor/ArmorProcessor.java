package me.model.arsenalWorkshop.armor.processor;

import dev.lone.itemsadder.api.CustomStack;
import me.model.arsenalWorkshop.armor.template.ArmorTemplate;
import me.model.arsenalWorkshop.armor.type.ArmorSlot;
import me.model.arsenalWorkshop.registry.ArmorRegistry;
import me.model.arsenalWorkshop.weapon.type.HitLocation;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Decides how much bullet damage the armor at a hit location blocks. Armor configured under armor/
 * (matched by the ItemsAdder item id, without namespace) uses its own stats; vanilla netherite uses the shared netherite
 * defaults; every other armor blocks nothing. When several pieces cover the hit location (leggings
 * and feet for a low hit) their blocked fractions combine.
 */
public final class ArmorProcessor {
    private final ArmorRegistry registry;
    private final double netheriteBlockRatio;
    private final double netheritePenetrationThreshold;
    /** Returns the helmet to count instead of the worn one (a scoped player wears the scope helmet), or null. */
    private java.util.function.Function<LivingEntity, ItemStack> helmetOverride = entity -> null;

    public ArmorProcessor(ArmorRegistry registry, double netheriteBlockRatio, double netheritePenetrationThreshold) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.netheriteBlockRatio = Math.max(0.0, Math.min(1.0, netheriteBlockRatio));
        this.netheritePenetrationThreshold = netheritePenetrationThreshold;
    }

    /** Returns equipment to count instead of the entity's own (the body a drone pilot leaves behind), or null. */
    private java.util.function.Function<LivingEntity, EntityEquipment> equipmentOverride = entity -> null;

    public void setEquipmentOverride(java.util.function.Function<LivingEntity, EntityEquipment> equipmentOverride) {
        this.equipmentOverride = Objects.requireNonNull(equipmentOverride, "equipmentOverride");
    }

    public void setHelmetOverride(java.util.function.Function<LivingEntity, ItemStack> helmetOverride) {
        this.helmetOverride = Objects.requireNonNull(helmetOverride, "helmetOverride");
    }

    /**
     * @param weaponPenetration the weapon penetration.armor value
     * @return fraction of damage blocked, between 0 and 1
     */
    public double resolveBlockRatio(LivingEntity entity, HitLocation location, double weaponPenetration) {
        EntityEquipment equipment = equipmentOverride.apply(entity);
        if (equipment == null) equipment = entity.getEquipment();
        if (equipment == null) return 0.0;

        double passing = 1.0;

        for (ArmorSlot slot : ArmorSlot.values()) {
            if (slot.getCovers() != location) continue;

            passing *= 1.0 - blockRatioOf(pieceOf(entity, equipment, slot), slot, weaponPenetration);
        }

        return 1.0 - passing;
    }

    /** The configured armor the entity wears right now, one per slot (the real worn pieces, not the scope helmet stand-in). */
    public java.util.List<ArmorTemplate> wornTemplates(LivingEntity entity) {
        EntityEquipment equipment = entity.getEquipment();
        if (equipment == null) return java.util.List.of();
        java.util.List<ArmorTemplate> worn = new java.util.ArrayList<>(4);
        for (ArmorSlot slot : ArmorSlot.values()) {
            ItemStack piece = switch (slot) {
                case HELMET -> equipment.getHelmet();
                case CHESTPLATE -> equipment.getChestplate();
                case LEGGINGS -> equipment.getLeggings();
                case FEET -> equipment.getBoots();
            };
            if (piece == null || piece.getType().isAir()) continue;
            ArmorTemplate template = findTemplate(piece);
            if (template != null && template.getSlot() == slot) worn.add(template);
        }
        return worn;
    }

    private double blockRatioOf(ItemStack piece, ArmorSlot slot, double weaponPenetration) {
        if (piece == null || piece.getType().isAir()) return 0.0;

        ArmorTemplate template = findTemplate(piece);

        if (template != null) {
            if (template.getSlot() != slot) return 0.0;
            if (weaponPenetration >= template.getPenetrationThreshold()) return 0.0;
            return template.getBlockRatio();
        }

        if (piece.getType() != netheriteOf(slot)) return 0.0;
        if (weaponPenetration >= netheritePenetrationThreshold) return 0.0;

        return netheriteBlockRatio;
    }

    private ItemStack pieceOf(LivingEntity entity, EntityEquipment equipment, ArmorSlot slot) {
        return switch (slot) {
            case HELMET -> {
                ItemStack override = helmetOverride.apply(entity);
                yield override != null ? override : equipment.getHelmet();
            }
            case CHESTPLATE -> equipment.getChestplate();
            case LEGGINGS -> equipment.getLeggings();
            case FEET -> equipment.getBoots();
        };
    }

    private Material netheriteOf(ArmorSlot slot) {
        return switch (slot) {
            case HELMET -> Material.NETHERITE_HELMET;
            case CHESTPLATE -> Material.NETHERITE_CHESTPLATE;
            case LEGGINGS -> Material.NETHERITE_LEGGINGS;
            case FEET -> Material.NETHERITE_BOOTS;
        };
    }

    private ArmorTemplate findTemplate(ItemStack piece) {
        CustomStack custom = CustomStack.byItemStack(piece);
        if (custom == null) return null;

        ArmorTemplate template = registry.get(custom.getId());
        return template != null && template.isEnabled() ? template : null;
    }
}
