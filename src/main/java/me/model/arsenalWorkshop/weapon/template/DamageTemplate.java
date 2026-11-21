package me.model.arsenalWorkshop.weapon.template;

public final class DamageTemplate {
    private final double head;
    private final double body;
    private final double feet;

    private DamageTemplate(Builder builder) {
        this.head = builder.head;
        this.body = builder.body;
        this.feet = builder.feet;
    }

    public double getHead() {
        return head;
    }

    public double getBody() {
        return body;
    }

    public double getFeet() {
        return feet;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {

        private double head;
        private double body;
        private double feet;

        public Builder head(double head) {
            this.head = head;
            return this;
        }

        public Builder body(double body) {
            this.body = body;
            return this;
        }

        public Builder feet(double feet) {
            this.feet = feet;
            return this;
        }

        public DamageTemplate build() {
            return new DamageTemplate(this);
        }
    }
}