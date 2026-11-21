package me.model.arsenalWorkshop.explosive.data;

import me.model.arsenalWorkshop.template.AbstractTemplate;

import java.util.List;
import java.util.Objects;

public final class ExplosiveTemplate extends AbstractTemplate {

    private final int fuseTicks;
    private final ExplosiveThrowTemplate throwTemplate;
    private final ExplosivePhysicsTemplate physicsTemplate;
    private final List<ExplosiveEffectTemplate> effects;

    private ExplosiveTemplate(Builder builder) {
        super(builder);

        if (builder.fuseTicks < 0) {
            throw new IllegalArgumentException("fuseTicks must be >= 0");
        }

        this.fuseTicks = builder.fuseTicks;
        this.throwTemplate = Objects.requireNonNull(builder.throwTemplate, "throwTemplate");
        this.physicsTemplate = Objects.requireNonNull(builder.physicsTemplate, "physicsTemplate");
        this.effects = List.copyOf(Objects.requireNonNull(builder.effects, "effects"));
    }

    public int getFuseTicks() {
        return fuseTicks;
    }

    public ExplosiveThrowTemplate getThrowTemplate() {
        return throwTemplate;
    }

    public ExplosivePhysicsTemplate getPhysicsTemplate() {
        return physicsTemplate;
    }

    public List<ExplosiveEffectTemplate> getEffects() {
        return effects;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder extends AbstractTemplate.Builder<Builder> {

        private int fuseTicks;
        private ExplosiveThrowTemplate throwTemplate;
        private ExplosivePhysicsTemplate physicsTemplate;
        private List<ExplosiveEffectTemplate> effects = List.of();

        public Builder fuseTicks(int fuseTicks) {
            this.fuseTicks = fuseTicks;
            return this;
        }

        public Builder throwTemplate(ExplosiveThrowTemplate throwTemplate) {
            this.throwTemplate = throwTemplate;
            return this;
        }

        public Builder physicsTemplate(ExplosivePhysicsTemplate physicsTemplate) {
            this.physicsTemplate = physicsTemplate;
            return this;
        }

        public Builder effects(List<ExplosiveEffectTemplate> effects) {
            this.effects = effects;
            return this;
        }

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public ExplosiveTemplate build() {
            return new ExplosiveTemplate(this);
        }
    }
}