package me.model.arsenalWorkshop.weapon.template;

import me.model.arsenalWorkshop.weapon.type.ReloadType;

public final class ReloadTemplate {

    private final double duration;
    private final ReloadType type;
    private final int internalCapacity;

    private ReloadTemplate(Builder builder) {
        this.duration = builder.duration;
        this.type = builder.type;
        this.internalCapacity = builder.internalCapacity;

        if (duration < 0.0) throw new IllegalArgumentException("Reload duration cannot be negative.");
        if (type == ReloadType.INDIVIDUAL && internalCapacity <= 0) {
            throw new IllegalArgumentException("INDIVIDUAL reload requires internal_capacity > 0.");
        }
    }

    public double getDuration() {
        return duration;
    }

    public ReloadType getType() {
        return type;
    }

    public int getInternalCapacity() {
        return internalCapacity;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {

        private double duration;
        private ReloadType type = ReloadType.MAGAZINE;
        private int internalCapacity;

        public Builder duration(double duration) {
            this.duration = duration;
            return this;
        }

        public Builder type(ReloadType type) {
            this.type = type;
            return this;
        }

        public Builder internalCapacity(int internalCapacity) {
            this.internalCapacity = internalCapacity;
            return this;
        }

        public ReloadTemplate build() {
            return new ReloadTemplate(this);
        }
    }
}