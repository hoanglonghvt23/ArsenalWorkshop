package me.model.arsenalWorkshop.airsupport.strike;

import me.model.arsenalWorkshop.airsupport.TargetValidator;
import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;
import me.model.arsenalWorkshop.airsupport.runtime.ActiveAirSupportRegistry;
import me.model.arsenalWorkshop.airsupport.runtime.BombOperation;
import me.model.arsenalWorkshop.explosive.ActiveExplosiveRegistry;
import me.model.arsenalWorkshop.explosive.data.ExplosiveRuntime;
import me.model.arsenalWorkshop.explosive.service.ExplosiveService;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.Objects;
import java.util.UUID;

/**
 * Creates an air-dropped bomb through the Explosive module. Gravity, block collision, detonation and effects
 * all come from the existing Explosive pipeline; this class only chooses the spawn point and trail.
 */
public final class PrecisionBombProcessor {
    private static final int MAX_LIFETIME_TICKS = 20 * 60;
    private static final int VOID_MARGIN = 8;

    private final Server server;
    private final ExplosiveService explosiveService;
    private final ActiveExplosiveRegistry activeExplosives;
    private final ActiveAirSupportRegistry registry;
    private final TargetValidator validator;

    public PrecisionBombProcessor(
            Server server,
            ExplosiveService explosiveService,
            ActiveExplosiveRegistry activeExplosives,
            ActiveAirSupportRegistry registry,
            TargetValidator validator
    ) {
        this.server = Objects.requireNonNull(server, "server");
        this.explosiveService = Objects.requireNonNull(explosiveService, "explosiveService");
        this.activeExplosives = Objects.requireNonNull(activeExplosives, "activeExplosives");
        this.registry = Objects.requireNonNull(registry, "registry");
        this.validator = Objects.requireNonNull(validator, "validator");
    }

    /**
     * @throws RuntimeException when the explosive cannot be spawned (unknown or disabled explosive, active limit reached).
     */
    public BombOperation launch(World world, UUID ownerId, int x, int y, int z, AirSupportSettings settings) {
        AirSupportSettings.PrecisionBomb bomb = settings.bomb();

        double spawnY = validator.spawnY(world, y, bomb.spawnHeight());
        Location spawn = new Location(world, x + 0.5, spawnY, z + 0.5);

        ExplosiveRuntime runtime = explosiveService.spawnExplosive(
                ownerId,
                bomb.explosiveId(),
                spawn,
                new ItemStack(bomb.visualMaterial()),
                new Vector(0.0, -bomb.initialSpeed(), 0.0),
                true
        );

        BombOperation operation = new BombOperation(runtime.getRuntimeId(), world.getUID(), x >> 4, z >> 4, bomb.trail());
        registry.addBomb(operation);

        return operation;
    }

    /** @return false once the explosive has left the Explosive module's active registry, so the operation is finished. */
    public boolean tick(BombOperation operation, int elapsedTicks) {
        ExplosiveRuntime runtime = activeExplosives.get(operation.getExplosiveRuntimeId());

        if (runtime == null || runtime.isTerminal()) return false;

        World world = server.getWorld(operation.getWorldId());

        // Safety net: a bomb that falls into the void or never lands must not live forever.
        boolean expired = operation.advanceAge(elapsedTicks) > MAX_LIFETIME_TICKS
                || (world != null && runtime.getY() < world.getMinHeight() - VOID_MARGIN);

        if (world == null || expired) {
            if (runtime.isActive()) runtime.cancel();
            return false;
        }

        AirSupportSettings.Trail trail = operation.getTrail();

        if (trail.count() > 0 && operation.advanceTrail(elapsedTicks)) {
            world.spawnParticle(trail.particle(), runtime.getX(), runtime.getY(), runtime.getZ(), trail.count(), 0.1, 0.1, 0.1, 0.0);
        }

        return true;
    }
}
