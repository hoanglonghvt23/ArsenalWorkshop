package me.model.arsenalWorkshop.weapon.data;

import me.model.arsenalWorkshop.weapon.type.FireMode;

public final class WeaponTriggerState {
    private final WeaponRuntime runtime;
    private final FireMode fireMode;

    private int burstShotsRemaining;
    private long nextFireTime;
    private boolean triggerHeld;
    private long lastTriggerTime;

    public WeaponTriggerState(WeaponRuntime runtime, FireMode fireMode, int burstShotsRemaining, long nextFireTime, boolean triggerHeld, long lastTriggerTime) {
        this.runtime = runtime;
        this.fireMode = fireMode;
        this.burstShotsRemaining = burstShotsRemaining;
        this.nextFireTime = nextFireTime;
        this.triggerHeld = triggerHeld;
        this.lastTriggerTime = lastTriggerTime;
    }

    public WeaponRuntime getRuntime() {
        return runtime;
    }

    public FireMode getFireMode() {
        return fireMode;
    }

    public int getBurstShotsRemaining() {
        return burstShotsRemaining;
    }

    public void setBurstShotsRemaining(int burstShotsRemaining) {
        this.burstShotsRemaining = burstShotsRemaining;
    }

    public long getNextFireTime() {
        return nextFireTime;
    }

    public void setNextFireTime(long nextFireTime) {
        this.nextFireTime = nextFireTime;
    }

    public boolean isTriggerHeld() {
        return triggerHeld;
    }

    public void setTriggerHeld(boolean triggerHeld) {
        this.triggerHeld = triggerHeld;
    }

    public long getLastTriggerTime() {
        return lastTriggerTime;
    }
    public void setLastTriggerTime(long lastTriggerTime) {
        this.lastTriggerTime = lastTriggerTime;
    }
}