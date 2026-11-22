package me.model.arsenalWorkshop.airsupport;

import me.model.arsenalWorkshop.airsupport.input.CoordinatePromptService;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import org.bukkit.scheduler.BukkitTask;

import java.util.Objects;

/**
 * The single repeating task of the AirSupport module. Warnings, falling drops, chest checks, bombs, the
 * automatic planner and housekeeping all run from this one tick.
 */
public final class AirSupportScheduler {
    private static final int HOUSEKEEPING_TICKS = 20;

    private final SchedulerManager schedulerManager;
    private final AirSupportService service;
    private final AutoSupplyDropPlanner planner;
    private final CoordinatePromptService prompts;
    private final RadioCooldownTracker cooldowns;

    private BukkitTask task;
    private int intervalTicks;
    private int housekeepingTicks;

    public AirSupportScheduler(
            SchedulerManager schedulerManager,
            AirSupportService service,
            AutoSupplyDropPlanner planner,
            CoordinatePromptService prompts,
            RadioCooldownTracker cooldowns
    ) {
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
        this.service = Objects.requireNonNull(service, "service");
        this.planner = Objects.requireNonNull(planner, "planner");
        this.prompts = Objects.requireNonNull(prompts, "prompts");
        this.cooldowns = Objects.requireNonNull(cooldowns, "cooldowns");
    }

    public void start(int intervalTicks) {
        if (task != null) return;
        if (intervalTicks <= 0) throw new IllegalArgumentException("intervalTicks must be > 0");

        this.intervalTicks = intervalTicks;
        this.housekeepingTicks = 0;
        this.task = schedulerManager.runTimer(this::tick, intervalTicks, intervalTicks);
    }

    public void stop() {
        if (task == null) return;

        task.cancel();
        task = null;
    }

    private void tick() {
        service.tick(intervalTicks);
        planner.tick(intervalTicks);

        housekeepingTicks += intervalTicks;

        if (housekeepingTicks >= HOUSEKEEPING_TICKS) {
            housekeepingTicks = 0;
            prompts.purgeExpired();
            cooldowns.purgeExpired();
            service.updateCooldownDisplay();
        }
    }
}
