package me.model.arsenalWorkshop.explosive.data;

public record ExplosiveThrowTemplate(double velocity, double upwardVelocity) {
    public ExplosiveThrowTemplate {
        if (velocity <= 0.0) {
            throw new IllegalArgumentException("velocity must be > 0");
        }
    }
}