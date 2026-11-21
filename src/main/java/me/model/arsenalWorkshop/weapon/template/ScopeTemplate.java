package me.model.arsenalWorkshop.weapon.template;

public final class ScopeTemplate {
    private final boolean enabled;
    private final int zoomLevel;
    private final double recoilMultiplier;
    private final String overlay;

    private ScopeTemplate(Builder builder) {
        this.enabled = builder.enabled;
        this.zoomLevel = builder.zoomLevel;
        this.recoilMultiplier = builder.recoilMultiplier;
        this.overlay = builder.overlay;
    }

    public boolean isEnabled() { return enabled; }

    public int getZoomLevel() { return zoomLevel; }

    public double getRecoilMultiplier() { return recoilMultiplier; }

    /** ItemsAdder font image id (namespace:id) shown full-screen while scoped, or null for no overlay. */
    public String getOverlay() { return overlay; }

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private boolean enabled;
        private int zoomLevel = 1;
        private double recoilMultiplier = 0.5;
        private String overlay;

        public Builder enabled(boolean enabled) {
            this.enabled = enabled;
            return this;
        }

        public Builder zoomLevel(int zoomLevel) {
            this.zoomLevel = Math.max(1, zoomLevel);
            return this;
        }

        public Builder recoilMultiplier(double recoilMultiplier) {
            this.recoilMultiplier = Math.max(0.0, recoilMultiplier);
            return this;
        }

        public Builder overlay(String overlay) {
            this.overlay = overlay == null || overlay.isBlank() ? null : overlay.trim();
            return this;
        }

        public ScopeTemplate build() { return new ScopeTemplate(this); }
    }
}