package me.model.arsenalWorkshop.explosive.processor;

import me.model.arsenalWorkshop.explosive.data.ExplosivePhysicsTemplate;
import me.model.arsenalWorkshop.explosive.data.ExplosiveRuntime;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Objects;

public final class ExplosivePhysicsProcessor {

    private static final double STOP_SPEED_SQUARED = 0.0064;
    private static final double COLLISION_OFFSET = 0.03;
    private static final double RAY_EXTRA_DISTANCE = 0.05;
    private static final double MIN_MOVEMENT = 0.0001;

    private final Server server;

    public ExplosivePhysicsProcessor(Server server) {
        this.server = Objects.requireNonNull(server, "server");
    }

    public void update(ExplosiveRuntime runtime, int elapsedTicks) {
        Objects.requireNonNull(runtime, "runtime");

        if (!runtime.isActive()) return;
        if (runtime.isGrounded()) return;
        if (elapsedTicks <= 0) return;

        World world = server.getWorld(runtime.getWorldId());

        if (world == null) {
            runtime.cancel();
            return;
        }

        for (int tick = 0; tick < elapsedTicks; tick++) {
            if (!runtime.isActive() || runtime.isGrounded()) break;

            updateSingleTick(world, runtime);
        }

        updateVisual(world, runtime);
    }

    private void updateSingleTick(World world, ExplosiveRuntime runtime) {
        ExplosivePhysicsTemplate physics = runtime.getTemplate().getPhysicsTemplate();

        double velocityX = runtime.getVelocityX();
        double velocityY = runtime.getVelocityY();
        double velocityZ = runtime.getVelocityZ();

        if (physics.gravity()) velocityY -= physics.gravityStrength();

        Vector velocity = new Vector(velocityX, velocityY, velocityZ);
        double distance = velocity.length();

        if (distance <= MIN_MOVEMENT) {
            stop(runtime);
            return;
        }

        int destinationBlockX = floorToBlock(runtime.getX() + velocityX);
        int destinationBlockZ = floorToBlock(runtime.getZ() + velocityZ);

        if (!world.isChunkLoaded(destinationBlockX >> 4, destinationBlockZ >> 4)) {
            runtime.cancel();
            return;
        }

        Location start = new Location(world, runtime.getX(), runtime.getY(), runtime.getZ());

        RayTraceResult result = world.rayTraceBlocks(
                start,
                velocity.clone().normalize(),
                distance + RAY_EXTRA_DISTANCE,
                FluidCollisionMode.NEVER,
                true
        );

        if (result == null || result.getHitPosition() == null) {
            runtime.setPosition(runtime.getX() + velocityX, runtime.getY() + velocityY, runtime.getZ() + velocityZ);
            runtime.setVelocity(velocityX, velocityY, velocityZ);
            return;
        }

        handleCollision(runtime, physics, velocity, result);
    }

    private void handleCollision(ExplosiveRuntime runtime, ExplosivePhysicsTemplate physics, Vector velocity, RayTraceResult result) {
        Vector hit = result.getHitPosition();
        BlockFace face = result.getHitBlockFace();

        if (face == null || !physics.bounce() || runtime.isDetonateOnImpact()) {
            runtime.setPosition(hit.getX(), hit.getY(), hit.getZ());
            stop(runtime);
            return;
        }
        Vector normal = face.getDirection().clone().normalize();
        Vector reflected = velocity.clone().subtract(normal.clone().multiply(2.0 * velocity.dot(normal))).multiply(physics.bounceMultiplier());

        runtime.setPosition(
                hit.getX() + normal.getX() * COLLISION_OFFSET,
                hit.getY() + normal.getY() * COLLISION_OFFSET,
                hit.getZ() + normal.getZ() * COLLISION_OFFSET
        );

        if (reflected.lengthSquared() <= STOP_SPEED_SQUARED) {
            stop(runtime);
            return;
        }

        runtime.setVelocity(reflected.getX(), reflected.getY(), reflected.getZ());
    }

    private void stop(ExplosiveRuntime runtime) {
        runtime.setVelocity(0.0, 0.0, 0.0);
        runtime.setGrounded(true);
    }

    private void updateVisual(World world, ExplosiveRuntime runtime) {
        Entity entity = world.getEntity(runtime.getVisualEntityId());
        if (!(entity instanceof ItemDisplay display)) return;
        display.teleport(new Location(world, runtime.getX(), runtime.getY(), runtime.getZ()));
    }

    private int floorToBlock(double value) {
        return (int) Math.floor(value);
    }
}