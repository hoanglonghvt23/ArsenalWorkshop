package me.model.arsenalWorkshop.weapon.template;

public final class AudioTemplate {
    private final String fire;
    private final String reload;
    private final String dryFire;
    private final String jam;
    private final String unjam;
    private final float volume;
    private final float pitch;

    private AudioTemplate(Builder builder) {
        this.fire = builder.fire;
        this.reload = builder.reload;
        this.dryFire = builder.dryFire;
        this.jam = builder.jam;
        this.unjam = builder.unjam;
        this.volume = builder.volume;
        this.pitch = builder.pitch;
    }

    public String getFire() { return fire; }

    public String getReload() { return reload; }

    public String getDryFire() { return dryFire; }

    public String getJam() { return jam; }

    public String getUnjam() { return unjam; }

    public float getVolume() { return volume; }

    public float getPitch() { return pitch; }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private String fire;
        private String reload;
        private String dryFire;
        private String jam;
        private String unjam;
        private float volume = 1.0F;
        private float pitch = 1.0F;

        public Builder fire(String fire) {
            this.fire = fire;
            return this;
        }

        public Builder reload(String reload) {
            this.reload = reload;
            return this;
        }

        public Builder dryFire(String dryFire) {
            this.dryFire = dryFire;
            return this;
        }

        public Builder jam(String jam) {
            this.jam = jam;
            return this;
        }

        public Builder unjam(String unjam) {
            this.unjam = unjam;
            return this;
        }

        public Builder volume(float volume) {
            this.volume = volume;
            return this;
        }

        public Builder pitch(float pitch) {
            this.pitch = pitch;
            return this;
        }

        public AudioTemplate build() {
            return new AudioTemplate(this);
        }
    }
}