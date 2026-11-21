package me.model.arsenalWorkshop.weapon.template;

public final class RecoilTemplate {
    private final double horizontal;
    private final double vertical;

    private RecoilTemplate(Builder builder) {
        this.horizontal = builder.horizontal;
        this.vertical = builder.vertical;
    }

    public double getHorizontal() {
        return horizontal;
    }

    public double getVertical() {
        return vertical;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {

        private double horizontal;
        private double vertical;

        public Builder horizontal(double horizontal) {
            this.horizontal = horizontal;
            return this;
        }

        public Builder vertical(double vertical) {
            this.vertical = vertical;
            return this;
        }

        public RecoilTemplate build() {
            return new RecoilTemplate(this);
        }
    }
}