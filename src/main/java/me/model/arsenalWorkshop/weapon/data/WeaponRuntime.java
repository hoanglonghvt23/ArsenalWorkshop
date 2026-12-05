package me.model.arsenalWorkshop.weapon.data;

import me.model.arsenalWorkshop.magazine.MagazineRuntime;
import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;
import me.model.arsenalWorkshop.weapon.type.FireMode;
import org.bukkit.scheduler.BukkitTask;

import java.util.Objects;

public final class WeaponRuntime {
    private static final long BLOOM_RESET_MILLIS = 450L;
    private static final double BLOOM_PER_SHOT = 0.34;
    private static final double MIN_SPREAD_FACTOR = 0.1;
    private final WeaponTemplate template;
    private MagazineRuntime magazine;
    private MagazineRuntime pendingMagazine;
    private boolean reloading;
    private long reloadStartTime;
    private long reloadDurationMillis;
    private boolean jammed;
    private long lastFireTime;
    private BukkitTask reloadTask;
    private boolean unjamming;
    private long unjamStartTime;
    private long unjamDurationMillis;
    private BukkitTask unjamTask;
    private boolean scoped;
    private int internalAmmo;
    private int fireModeIndex;
    private double bloom;
    private long drawReadyAt;

    public WeaponRuntime(WeaponTemplate template, MagazineRuntime magazine) {
        this.template = Objects.requireNonNull(template, "template");
        this.magazine = magazine;
    }

    /** Starts the draw delay: the weapon cannot fire, reload or scope until it is over. */
    public void startDraw(long now) {
        drawReadyAt = now + template.getEquipTimeMillis();
    }

    public boolean isDrawing(long now) {
        return now < drawReadyAt;
    }

    public WeaponTemplate getTemplate() {
        return template;
    }

    /**
     * Spread bloom: a fresh shot (first shot, or a tap after a pause) uses only a small part of the weapon's spread,
     * and the spread grows back to the full value over a few rapid shots.
     */
    private double wearSpreadMultiplier = 1.0;

    public void registerShot(long now, long previousFireTime) {
        if (now - previousFireTime > BLOOM_RESET_MILLIS) bloom = 0.0;
        else bloom = Math.min(1.0, bloom + BLOOM_PER_SHOT);
    }

    /** Extra spread of a worn weapon (1 = none). Set by {@code WeaponService} before every shot. */
    public double getWearSpreadMultiplier() {
        return wearSpreadMultiplier;
    }

    public void setWearSpreadMultiplier(double wearSpreadMultiplier) {
        this.wearSpreadMultiplier = wearSpreadMultiplier;
    }

    public double getSpreadMultiplier() {
        return MIN_SPREAD_FACTOR + (1.0 - MIN_SPREAD_FACTOR) * bloom;
    }

    public FireMode getFireMode() {
        return template.getFireModes().get(fireModeIndex);
    }

    public boolean hasMultipleFireModes() {
        return template.getFireModes().size() > 1;
    }

    /** Switches to the next declared fire mode and returns it. */
    public FireMode cycleFireMode() {
        fireModeIndex = (fireModeIndex + 1) % template.getFireModes().size();
        return getFireMode();
    }

    public MagazineRuntime getMagazine() {
        return magazine;
    }

    public void setMagazine(MagazineRuntime magazine) {
        this.magazine = magazine;
    }

    public MagazineRuntime getPendingMagazine() {
        return pendingMagazine;
    }

    public void setPendingMagazine(MagazineRuntime pendingMagazine) {
        this.pendingMagazine = pendingMagazine;
    }

    public boolean isReloading() {
        return reloading;
    }
    public long getReloadStartTime() {
        return reloadStartTime;
    }
    public void setReloadStartTime(long reloadStartTime) {
        this.reloadStartTime = reloadStartTime;
    }
    public long getReloadDurationMillis() {
        return reloadDurationMillis;
    }
    public void setReloadDurationMillis(long reloadDurationMillis) {
        this.reloadDurationMillis = reloadDurationMillis;
    }
    public boolean isJammed() {
        return jammed;
    }

    public long getLastFireTime() {
        return lastFireTime;
    }

    public void setReloading(boolean reloading) {
        this.reloading = reloading;
    }

    public void setJammed(boolean jammed) {
        this.jammed = jammed;
    }

    public void setLastFireTime(long lastFireTime) {
        this.lastFireTime = lastFireTime;
    }

    public BukkitTask getReloadTask() {
        return reloadTask;
    }

    public void setReloadTask(BukkitTask reloadTask) {
        this.reloadTask = reloadTask;
    }

    public void cancelReloadTask() {
        if (reloadTask != null) {
            reloadTask.cancel();
            reloadTask = null;
        }
    }

    public boolean isUnjamming() {
        return unjamming;
    }
    public void setUnjamming(boolean unjamming) {
        this.unjamming = unjamming;
    }

    public long getUnjamStartTime() {
        return unjamStartTime;
    }
    public void setUnjamStartTime(long unjamStartTime) {
        this.unjamStartTime = unjamStartTime;
    }

    public long getUnjamDurationMillis() {
        return unjamDurationMillis;
    }
    public void setUnjamDurationMillis(long unjamDurationMillis) {
        this.unjamDurationMillis = unjamDurationMillis;
    }

    public BukkitTask getUnjamTask() {
        return unjamTask;
    }

    public void setUnjamTask(BukkitTask unjamTask) {
        this.unjamTask = unjamTask;
    }

    public void cancelUnjamTask() {
        if (unjamTask != null) {
            unjamTask.cancel();
            unjamTask = null;
        }
    }

    public boolean isScoped() {
        return scoped;
    }

    public void setScoped(boolean scoped) {
        this.scoped = scoped;
    }

    public int getInternalAmmo() {
        return internalAmmo;
    }

    public void setInternalAmmo(int internalAmmo) {
        this.internalAmmo = Math.max(0, internalAmmo);
    }
}