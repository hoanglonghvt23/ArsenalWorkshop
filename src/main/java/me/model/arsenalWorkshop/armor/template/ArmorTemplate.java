package me.model.arsenalWorkshop.armor.template;

import me.model.arsenalWorkshop.armor.type.ArmorSlot;
import me.model.arsenalWorkshop.template.AbstractTemplate;

import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Bulletproof armor stats. The template id is the ItemsAdder item id (without namespace) of the armor item. */
public final class ArmorTemplate extends AbstractTemplate {
    private final ArmorSlot slot;
    private final double blockRatio;
    private final double penetrationThreshold;
    private final Map<PotionEffectType, Double> effectScale;
    private final Map<PotionEffectType, Integer> grants;

    private ArmorTemplate(Builder builder) {
        super(builder);
        this.slot = Objects.requireNonNull(builder.slot, "slot");

        if (builder.blockRatio < 0.0 || builder.blockRatio > 1.0) throw new IllegalArgumentException("block_ratio must be between 0 and 1");
        if (builder.penetrationThreshold < 0.0) throw new IllegalArgumentException("penetration_threshold must be >= 0");

        this.blockRatio = builder.blockRatio;
        this.penetrationThreshold = builder.penetrationThreshold;
        this.effectScale = Map.copyOf(builder.effectScale);
        this.grants = Map.copyOf(builder.grants);
    }

    public ArmorSlot getSlot() {
        return slot;
    }

    /** Fraction of bullet damage blocked while the bullet stays below the penetration threshold. */
    public double getBlockRatio() {
        return blockRatio;
    }

    /** Weapon penetration.armor at or above which this armor blocks nothing. */
    public double getPenetrationThreshold() {
        return penetrationThreshold;
    }

    /** How long an incoming potion effect lasts on the wearer: 0 = immune, below 1 shorter, above 1 longer. Missing = 1. */
    public Map<PotionEffectType, Double> getEffectScale() {
        return effectScale;
    }

    /** Potion effects the wearer always has while wearing this piece (type -> amplifier). */
    public Map<PotionEffectType, Integer> getGrants() {
        return grants;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder extends AbstractTemplate.Builder<Builder> {
        private ArmorSlot slot;
        private double blockRatio;
        private double penetrationThreshold;
        private final Map<PotionEffectType, Double> effectScale = new HashMap<>();
        private final Map<PotionEffectType, Integer> grants = new HashMap<>();

        public Builder effectScale(PotionEffectType type, double scale) {
            this.effectScale.put(type, scale);
            return this;
        }

        public Builder grant(PotionEffectType type, int amplifier) {
            this.grants.put(type, amplifier);
            return this;
        }

        public Builder slot(ArmorSlot slot) {
            this.slot = slot;
            return this;
        }

        public Builder blockRatio(double blockRatio) {
            this.blockRatio = blockRatio;
            return this;
        }

        public Builder penetrationThreshold(double penetrationThreshold) {
            this.penetrationThreshold = penetrationThreshold;
            return this;
        }

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public ArmorTemplate build() {
            return new ArmorTemplate(this);
        }
    }
}
