package me.model.arsenalWorkshop.explosive.data;

public record ExplosivePhysicsTemplate(boolean gravity, boolean bounce, double gravityStrength, double bounceMultiplier) {
    public ExplosivePhysicsTemplate {
        if (gravityStrength < 0.0) {
            throw new IllegalArgumentException("gravityStrength must be >= 0");
        }

        if (bounceMultiplier < 0.0 || bounceMultiplier > 1.0) {
            throw new IllegalArgumentException("bounceMultiplier must be between 0.0 and 1.0");
        }
    }
}