package me.model.arsenalWorkshop.weapon.template;

import me.model.arsenalWorkshop.template.AbstractTemplate;
import me.model.arsenalWorkshop.weapon.type.FireMode;
import me.model.arsenalWorkshop.weapon.type.WeaponType;

import java.util.List;

public final class WeaponTemplate extends AbstractTemplate {
    private final WeaponType weaponType;
    private final List<FireMode> fireModes;
    private final int projectiles;
    private final int burstShots;
    private final int fireRateRpm;
    private final double spread;
    private final double range;
    private final DamageTemplate damage;
    private final List<String> magazineIds;
    private final ReloadTemplate reload;
    private final RecoilTemplate recoil;
    private final PenetrationTemplate penetration;
    private final double jamChance;
    private final int shotsPerDurability;
    private final long equipTimeMillis;
    private final AudioTemplate audio;
    private final ScopeTemplate scope;
    private final RocketTemplate rocket;
    private final FlamethrowerTemplate flamethrower;

    private WeaponTemplate(Builder builder) {
        super(builder);
        this.weaponType = builder.weaponType;
        this.fireModes = List.copyOf(builder.fireModes);
        this.projectiles = builder.projectiles;
        this.burstShots = builder.burstShots;
        this.fireRateRpm = builder.fireRateRpm;
        this.spread = builder.spread;
        this.range = builder.range;

        this.damage = builder.damage;
        this.magazineIds = List.copyOf(builder.magazineIds);
        this.reload = builder.reload;
        this.recoil = builder.recoil;
        this.penetration = builder.penetration;
        this.jamChance = builder.jamChance;
        this.shotsPerDurability = builder.shotsPerDurability;
        this.equipTimeMillis = builder.equipTimeMillis;
        this.audio = builder.audio;
        this.scope = builder.scope;
        this.rocket = builder.rocket;
        this.flamethrower = builder.flamethrower;
    }

    public WeaponType getWeaponType() {
        return weaponType;
    }

    /** The default (first declared) fire mode. */
    public FireMode getFireMode() {
        return fireModes.get(0);
    }

    /** All selectable fire modes, 1 or 2 entries, in declaration order. */
    public List<FireMode> getFireModes() {
        return fireModes;
    }

    public int getProjectiles() {
        return projectiles;
    }

    public int getBurstShots() {
        return burstShots;
    }

    public int getFireRateRpm() {
        return fireRateRpm;
    }

    public double getSpread() {
        return spread;
    }

    public double getRange() {
        return range;
    }

    public DamageTemplate getDamage() {
        return damage;
    }

    public List<String> getMagazineIds() {
        return magazineIds;
    }

    public ReloadTemplate getReload() {
        return reload;
    }

    public RecoilTemplate getRecoil() {
        return recoil;
    }

    public PenetrationTemplate getPenetration() {
        return penetration;
    }

    public double getJamChance() {
        return jamChance;
    }

    /** Time after drawing the weapon before it can fire, reload or scope. */
    public long getEquipTimeMillis() {
        return equipTimeMillis;
    }

    /** Shots that cost one durability point of the weapon item. */
    public int getShotsPerDurability() {
        return shotsPerDurability;
    }

    public AudioTemplate getAudio() {
        return audio;
    }

    public ScopeTemplate getScope() { return scope; }

    /** Rocket settings, or null when the weapon does not fire rockets. */
    public RocketTemplate getRocket() { return rocket; }

    /** Flame stream settings, or null when the weapon is not a flamethrower. */
    public FlamethrowerTemplate getFlamethrower() { return flamethrower; }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder extends AbstractTemplate.Builder<Builder> {
        private WeaponType weaponType;
        private List<FireMode> fireModes = List.of();
        private int projectiles = 1;
        private int burstShots = 3;
        private int fireRateRpm;
        private double spread;
        private double range;
        private DamageTemplate damage;
        private List<String> magazineIds = List.of();
        private ReloadTemplate reload;
        private RecoilTemplate recoil;
        private PenetrationTemplate penetration;
        private double jamChance;
        private int shotsPerDurability = 5;
        private long equipTimeMillis;
        private AudioTemplate audio;
        private ScopeTemplate scope;
        private RocketTemplate rocket;
        private FlamethrowerTemplate flamethrower;

        public Builder weaponType(WeaponType weaponType) {
            this.weaponType = weaponType;
            return this;
        }

        public Builder fireMode(FireMode fireMode) {
            this.fireModes = List.of(fireMode);
            return this;
        }

        public Builder fireModes(List<FireMode> fireModes) {
            this.fireModes = List.copyOf(fireModes);
            return this;
        }

        public Builder projectiles(int projectiles) {
            this.projectiles = Math.max(1, projectiles);
            return this;
        }

        public Builder burstShots(int burstShots) {
            this.burstShots = Math.max(1, burstShots);
            return this;
        }

        public Builder fireRateRpm(int fireRateRpm) {
            this.fireRateRpm = fireRateRpm;
            return this;
        }

        public Builder spread(double spread) {
            this.spread = spread;
            return this;
        }

        public Builder range(double range) {
            this.range = range;
            return this;
        }

        public Builder damage(DamageTemplate damage) {
            this.damage = damage;
            return this;
        }

        public Builder magazineIds(List<String> magazineIds) {
            this.magazineIds = magazineIds == null ? List.of() : List.copyOf(magazineIds);
            return this;
        }

        public Builder reload(ReloadTemplate reload) {
            this.reload = reload;
            return this;
        }

        public Builder recoil(RecoilTemplate recoil) {
            this.recoil = recoil;
            return this;
        }

        public Builder penetration(PenetrationTemplate penetration) {
            this.penetration = penetration;
            return this;
        }

        public Builder equipTimeMillis(long equipTimeMillis) {
            this.equipTimeMillis = Math.max(0L, equipTimeMillis);
            return this;
        }

        public Builder shotsPerDurability(int shotsPerDurability) {
            if (shotsPerDurability < 1) throw new IllegalArgumentException("shots_per_point must be >= 1");
            this.shotsPerDurability = shotsPerDurability;
            return this;
        }

        public Builder jamChance(double jamChance) {
            this.jamChance = jamChance;
            return this;
        }

        public Builder audio(AudioTemplate audio) {
            this.audio = audio;
            return this;
        }

        public Builder scope(ScopeTemplate scope) {
            this.scope = scope;
            return this;
        }

        public Builder rocket(RocketTemplate rocket) {
            this.rocket = rocket;
            return this;
        }

        public Builder flamethrower(FlamethrowerTemplate flamethrower) {
            this.flamethrower = flamethrower;
            return this;
        }

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public WeaponTemplate build() {
            return new WeaponTemplate(this);
        }
    }
}