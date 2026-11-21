package me.model.arsenalWorkshop.armor.template;

import me.model.arsenalWorkshop.armor.type.ArmorSlot;
import me.model.arsenalWorkshop.template.AbstractTemplate;

import java.util.Objects;

/** Bulletproof armor stats. The template id is the ItemsAdder item id (without namespace) of the armor item. */
public final class ArmorTemplate extends AbstractTemplate {
    private final ArmorSlot slot;
    private final double blockRatio;
    private final double penetrationThreshold;

    private ArmorTemplate(Builder builder) {
        super(builder);
        this.slot = Objects.requireNonNull(builder.slot, "slot");

        if (builder.blockRatio < 0.0 || builder.blockRatio > 1.0) throw new IllegalArgumentException("block_ratio must be between 0 and 1");
        if (builder.penetrationThreshold < 0.0) throw new IllegalArgumentException("penetration_threshold must be >= 0");

        this.blockRatio = builder.blockRatio;
        this.penetrationThreshold = builder.penetrationThreshold;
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

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder extends AbstractTemplate.Builder<Builder> {
        private ArmorSlot slot;
        private double blockRatio;
        private double penetrationThreshold;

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
