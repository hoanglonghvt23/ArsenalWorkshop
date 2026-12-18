package me.model.arsenalWorkshop.weapon.service;

import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.explosive.data.ExplosiveTemplate;
import me.model.arsenalWorkshop.explosive.processor.ExplosiveDetonationProcessor;
import me.model.arsenalWorkshop.registry.ExplosiveRegistry;
import me.model.arsenalWorkshop.vehicle.VehicleTargets;
import me.model.arsenalWorkshop.weapon.data.RocketRuntime;
import me.model.arsenalWorkshop.weapon.processor.RocketProcessor;
import me.model.arsenalWorkshop.weapon.template.RocketTemplate;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Owns every rocket in flight and the single timer that moves them. The timer only runs while at
 * least one rocket exists. Each rocket is removed before it detonates, so it can explode only once.
 */
public final class RocketService {
    private static final int MAX_ACTIVE_ROCKETS = 128;

    private final Server server;
    private final SchedulerManager schedulerManager;
    private final RocketProcessor rocketProcessor;
    private final ExplosiveRegistry explosiveRegistry;
    private final ExplosiveDetonationProcessor detonationProcessor;
    private final VehicleTargets vehicles;
    private final List<RocketRuntime> rockets = new ArrayList<>();

    private BukkitTask task;

    public RocketService(
            Server server,
            SchedulerManager schedulerManager,
            RocketProcessor rocketProcessor,
            ExplosiveRegistry explosiveRegistry,
            ExplosiveDetonationProcessor detonationProcessor,
            VehicleTargets vehicles
    ) {
        this.vehicles = Objects.requireNonNull(vehicles, "vehicles");
        this.server = Objects.requireNonNull(server, "server");
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
        this.rocketProcessor = Objects.requireNonNull(rocketProcessor, "rocketProcessor");
        this.explosiveRegistry = Objects.requireNonNull(explosiveRegistry, "explosiveRegistry");
        this.detonationProcessor = Objects.requireNonNull(detonationProcessor, "detonationProcessor");
    }

    /**
     * Launches a rocket from the shooter's eye along the given direction.
     *
     * @return false when the active rocket limit was reached and nothing was launched
     */
    public boolean launch(Player player, RocketTemplate template, double maxDistance, Vector direction, UUID targetId) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(template, "template");

        if (rockets.size() >= MAX_ACTIVE_ROCKETS) return false;

        Location eye = player.getEyeLocation();

        RocketRuntime rocket = new RocketRuntime(player.getUniqueId(), eye.getWorld().getUID(), template, maxDistance, eye.toVector(), direction);
        rocket.setTargetId(targetId);
        rockets.add(rocket);

        start();
        return true;
    }

    /**
     * Launches a rocket from an arbitrary point (a vehicle's cannon) on behalf of a player.
     *
     * @param ignoredEntityId an entity the rocket flies through, such as the vehicle that fired it; may be null
     * @return false when the active rocket limit was reached and nothing was launched
     */
    public boolean launch(UUID ownerId, Location origin, RocketTemplate template, double maxDistance, Vector direction, UUID ignoredEntityId) {
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(template, "template");

        if (origin.getWorld() == null || rockets.size() >= MAX_ACTIVE_ROCKETS) return false;

        RocketRuntime rocket = new RocketRuntime(ownerId, origin.getWorld().getUID(), template, maxDistance, origin.toVector(), direction, ignoredEntityId);
        rockets.add(rocket);

        start();
        return true;
    }

    public int getActiveCount() {
        return rockets.size();
    }

    public void clear() {
        stop();
        rockets.clear();
    }

    private void start() {
        if (task != null) return;
        task = schedulerManager.runTimer(this::tick, 1L, 1L);
    }

    private void stop() {
        if (task == null) return;
        task.cancel();
        task = null;
    }

    private void tick() {
        // Collect impacts first so explosion effects never run while the rocket list is being iterated.
        List<Detonation> detonations = new ArrayList<>();

        Iterator<RocketRuntime> iterator = rockets.iterator();
        while (iterator.hasNext()) {
            RocketRuntime rocket = iterator.next();
            World world = server.getWorld(rocket.getWorldId());

            if (world == null) {
                iterator.remove();
                continue;
            }

            if (rocket.getTargetId() != null && rocket.getTemplate().homing() != null) {
                Vector aim = vehicles.airPosition(world, rocket.getTargetId());
                if (aim != null) rocket.steer(aim, Math.toRadians(rocket.getTemplate().homing().turnDegrees()));
            }

            RocketProcessor.Result result = rocketProcessor.step(rocket, world);
            if (!result.finished()) continue;

            iterator.remove();
            if (result.impact() != null) detonations.add(new Detonation(rocket, result.impact()));
        }

        for (Detonation detonation : detonations) detonate(detonation);

        if (rockets.isEmpty()) stop();
    }

    private void detonate(Detonation detonation) {
        RocketRuntime rocket = detonation.rocket();
        ExplosiveTemplate explosive = explosiveRegistry.get(rocket.getTemplate().explosiveId());

        if (explosive == null || !explosive.isEnabled()) return;

        detonationProcessor.detonateAt(explosive, detonation.impact(), rocket.getOwnerId());
    }

    private record Detonation(RocketRuntime rocket, Location impact) {
    }
}
