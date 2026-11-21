package me.model.arsenalWorkshop.core.scheduler;

import me.model.arsenalWorkshop.ArsenalWorkshop;

import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

public class SchedulerManager {
    private final ArsenalWorkshop plugin;
    public SchedulerManager(ArsenalWorkshop plugin) {
        this.plugin = plugin;
    }

    public BukkitTask runSync(Runnable runnable) {
        return Bukkit.getScheduler().runTask(plugin, runnable);
    }

    public BukkitTask runAsync(Runnable runnable) {
        return Bukkit.getScheduler().runTaskAsynchronously(plugin, runnable);
    }

    public BukkitTask runTimer(Runnable runnable, long delay, long period) {
        return Bukkit.getScheduler().runTaskTimer(plugin, runnable, delay, period);
    }

    public BukkitTask runTimerAsync(Runnable runnable, long delay, long period) {
        return Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, runnable, delay, period);
    }

    public BukkitTask runLater(Runnable runnable, long delay) {
        return Bukkit.getScheduler().runTaskLater(plugin, runnable, delay);
    }

    public void cancelAll() {
        Bukkit.getScheduler().cancelTasks(plugin);
    }

}