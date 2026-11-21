package me.model.arsenalWorkshop.magazine;

import java.util.Objects;

public final class MagazineRuntime {
    private final String templateId;
    private int currentAmmo;
    public MagazineRuntime(String templateId, int currentAmmo) {
        this.templateId = Objects.requireNonNull(templateId, "templateId");
        this.currentAmmo = Math.max(0, currentAmmo);
    }
    public String getTemplateId() {
        return templateId;
    }
    public int getCurrentAmmo() {
        return currentAmmo;
    }
    public void setCurrentAmmo(int currentAmmo) {
        this.currentAmmo = Math.max(0, currentAmmo);
    }
    public boolean isEmpty() {
        return currentAmmo <= 0;
    }
}