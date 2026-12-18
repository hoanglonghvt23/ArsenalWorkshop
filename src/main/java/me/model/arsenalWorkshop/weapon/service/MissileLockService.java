package me.model.arsenalWorkshop.weapon.service;

import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.vehicle.VehicleTargets;
import me.model.arsenalWorkshop.weapon.WeaponRuntimeManager;
import me.model.arsenalWorkshop.weapon.data.WeaponRuntime;
import me.model.arsenalWorkshop.weapon.template.RocketTemplate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Heat seeker locking: keep a flying helicopter in the scope until the lock is complete. */
public final class MissileLockService {
    private static final long PERIOD = 2L;

    private record Lock(UUID target, int ticks, boolean complete) {
    }

    private final Server server;
    private final WeaponRuntimeManager runtimes;
    private final VehicleTargets vehicles;
    private final Map<UUID, Lock> locks = new HashMap<>();

    public MissileLockService(Server server, SchedulerManager scheduler, WeaponRuntimeManager runtimes, VehicleTargets vehicles) {
        this.server = server;
        this.runtimes = runtimes;
        this.vehicles = vehicles;
        scheduler.runTimer(this::tick, PERIOD, PERIOD);
    }

    /** The helicopter this player has a complete lock on, or null. */
    public UUID lockedTarget(Player player) {
        Lock lock = locks.get(player.getUniqueId());
        return lock != null && lock.complete() ? lock.target() : null;
    }

    private void tick() {
        locks.keySet().removeIf(id -> server.getPlayer(id) == null);
        for (Player player : server.getOnlinePlayers()) update(player);
    }

    private void update(Player player) {
        WeaponRuntime runtime = runtimes.get(player.getUniqueId());
        RocketTemplate rocket = runtime == null ? null : runtime.getTemplate().getRocket();
        if (rocket == null || rocket.homing() == null || !runtime.isScoped() || runtime.getInternalAmmo() <= 0) {
            locks.remove(player.getUniqueId());
            return;
        }

        RocketTemplate.Homing homing = rocket.homing();
        Location eye = player.getEyeLocation();
        UUID target = vehicles.findAirTarget(eye.getWorld(), eye.toVector(), eye.getDirection(),
                homing.lockRange(), homing.coneDegrees(), player.getUniqueId());
        if (target == null) {
            locks.remove(player.getUniqueId());
            show(player, Component.text("NO TARGET", NamedTextColor.GRAY));
            return;
        }

        Lock previous = locks.get(player.getUniqueId());
        int ticks = previous != null && previous.target().equals(target) ? previous.ticks() + (int) PERIOD : 0;
        double needed = homing.lockSeconds() * 20.0;
        boolean complete = ticks >= needed;
        locks.put(player.getUniqueId(), new Lock(target, ticks, complete));

        show(player, complete
                ? Component.text("LOCKED - FIRE", NamedTextColor.RED)
                : Component.text("LOCKING " + (int) (100 * ticks / needed) + "%", NamedTextColor.GOLD));
        // Beeps, faster once locked, for the shooter and for everybody aboard the target.
        if (ticks % (complete ? 4 : 10) == 0) {
            float pitch = complete ? 2.0f : 1.4f;
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, 0.6f, pitch);
            vehicles.warn(target, pitch);
        }
    }

    private void show(Player player, Component text) {
        player.showTitle(Title.title(Component.empty(), text,
                Title.Times.times(Duration.ZERO, Duration.ofMillis(250), Duration.ZERO)));
    }
}
