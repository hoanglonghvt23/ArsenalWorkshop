package me.model.arsenalWorkshop.ammunition.template;

import me.model.arsenalWorkshop.template.AbstractTemplate;

public final class AmmunitionTemplate extends AbstractTemplate {
    private AmmunitionTemplate(Builder builder) {
        super(builder);
    }
    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder extends AbstractTemplate.Builder<Builder> {
        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public AmmunitionTemplate build() {
            return new AmmunitionTemplate(this);
        }
    }
}