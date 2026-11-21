package me.model.arsenalWorkshop.core.scheduler;

import me.model.arsenalWorkshop.weapon.service.WeaponTriggerService;
import org.bukkit.scheduler.BukkitTask;

import java.util.Objects;

public final class WeaponScheduler {
    private final SchedulerManager schedulerManager;
    private final WeaponTriggerService triggerService;

    private BukkitTask task;

    public WeaponScheduler(SchedulerManager schedulerManager, WeaponTriggerService triggerService) {
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
        this.triggerService = Objects.requireNonNull(triggerService, "triggerService");
    }

    public void start() {
        if (task != null) return;
        task = schedulerManager.runTimer(triggerService::tick, 1L, 1L);
    }

    public void stop() {
        if (task == null) return;
        task.cancel();
        task = null;
    }
}