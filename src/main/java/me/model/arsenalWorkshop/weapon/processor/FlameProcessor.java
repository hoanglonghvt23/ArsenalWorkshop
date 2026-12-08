package me.model.arsenalWorkshop.weapon.processor;

import me.model.arsenalWorkshop.vehicle.DamageKind;
import me.model.arsenalWorkshop.vehicle.VehicleTargets;
import me.model.arsenalWorkshop.weapon.data.FlameStreamRuntime;
import me.model.arsenalWorkshop.weapon.template.FlamethrowerTemplate;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Moves one flame stream by one tick. Hit detection (swept block ray trace plus swept entity
 * bounding boxes) is independent of the particles, which are only visual.
 */
public final class FlameProcessor {
    private static final int TICKS_PER_SECOND = 20;

    private final VehicleTargets vehicles;

    public FlameProcessor(VehicleTargets vehicles) {
        this.vehicles = Objects.requireNonNull(vehicles, "vehicles");
    }

    /**
     * @return true when the stream ended this tick (hit a block or reached its range)
     */
    public boolean step(FlameStreamRuntime stream, Player owner, World world, Map<UUID, Long> lastHitTicks, long currentTick) {
        Objects.requireNonNull(stream, "stream");
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(world, "world");

        Vector from = stream.getPosition();
        Vector velocity = stream.getVelocity();
        double stepLength = velocity.length();

        if (stepLength <= 0.0) return true;

        Vector direction = velocity.clone().multiply(1.0 / stepLength);

        RayTraceResult blockHit = world.rayTraceBlocks(from.toLocation(world), direction, stepLength, FluidCollisionMode.NEVER, true);
        double segmentLength = blockHit != null ? blockHit.getHitPosition().distance(from) : stepLength;

        damageEntities(stream, owner, world, from, direction, segmentLength, lastHitTicks, currentTick);

        FlamethrowerTemplate template = stream.getTemplate();

        if (blockHit != null) {
            spawnParticles(world, template, blockHit.getHitPosition());
            if (template.igniteBlocks()) igniteBlock(owner, blockHit);
            return true;
        }

        stream.advance(stepLength);
        spawnParticles(world, template, stream.getPosition());

        return stream.isExpired();
    }

    private void damageEntities(
            FlameStreamRuntime stream,
            Player owner,
            World world,
            Vector from,
            Vector direction,
            double segmentLength,
            Map<UUID, Long> lastHitTicks,
            long currentTick
    ) {
        FlamethrowerTemplate template = stream.getTemplate();
        Vector to = from.clone().add(direction.clone().multiply(segmentLength));
        double margin = template.hitRadius();

        VehicleTargets.Hit vehicleHit = vehicles.rayTrace(world, from, direction, segmentLength, owner.getUniqueId(), null);
        if (vehicleHit != null && stream.getDamage() > 0.0) {
            Long lastHit = lastHitTicks.get(vehicleHit.vehicleId());
            if (lastHit == null || currentTick - lastHit >= template.hitIntervalTicks()) {
                lastHitTicks.put(vehicleHit.vehicleId(), currentTick);
                vehicles.damage(vehicleHit.vehicleId(), DamageKind.FLAME, stream.getDamage());
            }
        }

        BoundingBox sweep = BoundingBox.of(from, to).expand(margin + 0.5);

        for (Entity entity : world.getNearbyEntities(sweep)) {
            if (!(entity instanceof LivingEntity living) || vehicles.isShielded(entity)) continue;
            if (living.isDead() || entity.getUniqueId().equals(owner.getUniqueId())) continue;
            if (living instanceof Player player && player.getGameMode() == GameMode.SPECTATOR) continue;

            BoundingBox box = living.getBoundingBox().expand(margin);
            if (!box.contains(from) && box.rayTrace(from, direction, segmentLength) == null) continue;

            Long lastHit = lastHitTicks.get(entity.getUniqueId());
            if (lastHit != null && currentTick - lastHit < template.hitIntervalTicks()) continue;

            lastHitTicks.put(entity.getUniqueId(), currentTick);

            if (stream.getDamage() > 0.0) living.damage(stream.getDamage(), owner);
            ignite(owner, living, template.burnTicks());
        }
    }

    private void ignite(Player owner, LivingEntity target, int burnTicks) {
        if (burnTicks <= 0 || target.isDead()) return;

        EntityCombustByEntityEvent event = new EntityCombustByEntityEvent(owner, target, burnTicks / (float) TICKS_PER_SECOND);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) return;

        int ticks = Math.round(event.getDuration() * TICKS_PER_SECOND);
        if (ticks > target.getFireTicks()) target.setFireTicks(ticks);
    }

    private void igniteBlock(Player owner, RayTraceResult blockHit) {
        Block hitBlock = blockHit.getHitBlock();
        BlockFace face = blockHit.getHitBlockFace();
        if (hitBlock == null || face == null) return;

        Block target = hitBlock.getRelative(face);
        if (!target.getType().isAir()) return;

        boolean supported = target.getRelative(BlockFace.DOWN).getType().isSolid() || hitBlock.getType().isFlammable();
        if (!supported) return;

        BlockIgniteEvent event = new BlockIgniteEvent(target, BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL, owner);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) return;

        target.setType(Material.FIRE, true);
    }

    private void spawnParticles(World world, FlamethrowerTemplate template, Vector position) {
        if (template.particleCount() <= 0) return;

        Location location = position.toLocation(world);
        world.spawnParticle(template.particle(), location, template.particleCount(), 0.08, 0.08, 0.08, 0.01);
    }
}
