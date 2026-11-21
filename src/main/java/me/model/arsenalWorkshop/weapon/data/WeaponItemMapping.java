package me.model.arsenalWorkshop.weapon.data;

import me.model.arsenalWorkshop.template.AbstractTemplate;
import java.util.Objects;

public final class WeaponItemMapping extends AbstractTemplate {
    private final String weaponId;
    private final String projectileVisual;

    private WeaponItemMapping(Builder builder) {
        super(builder);
        this.weaponId = Objects.requireNonNull(builder.weaponId, "weaponId");
        this.projectileVisual = builder.projectileVisual;
    }

    public String getWeaponId() {
        return weaponId;
    }

    public String getProjectileVisual() {
        return projectileVisual;
    }

    public boolean isDefaultSkin() {
        String id = getId();
        int separatorIndex = id.indexOf(':');
        String itemPath = separatorIndex >= 0 ? id.substring(separatorIndex + 1) : id;
        return itemPath.endsWith("_default");
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder extends AbstractTemplate.Builder<Builder> {

        private String weaponId;
        private String projectileVisual;

        public Builder weaponId(String weaponId) {
            this.weaponId = weaponId;
            return this;
        }

        public Builder projectileVisual(String projectileVisual) {
            this.projectileVisual = projectileVisual;
            return this;
        }

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public WeaponItemMapping build() {
            return new WeaponItemMapping(this);
        }
    }
}