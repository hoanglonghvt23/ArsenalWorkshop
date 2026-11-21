package me.model.arsenalWorkshop.magazine;

import me.model.arsenalWorkshop.template.AbstractTemplate;

public final class MagazineTemplate extends AbstractTemplate {
    private final String ammoId;
    private final int capacity;

    private MagazineTemplate(Builder builder) {
        super(builder);
        this.ammoId = builder.ammoId;
        this.capacity = builder.capacity;
    }
    public String getAmmoId() {
        return ammoId;
    }
    public int getCapacity() {
        return capacity;
    }
    public static Builder builder() {
        return new Builder();
    }

    public static class Builder extends AbstractTemplate.Builder<Builder> {
        private String ammoId;
        private int capacity;

        public Builder ammoId(String ammoId) {
            this.ammoId = ammoId;
            return this;
        }

        public Builder capacity(int capacity) {
            this.capacity = capacity;
            return this;
        }

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public MagazineTemplate build() {
            return new MagazineTemplate(this);
        }
    }
}