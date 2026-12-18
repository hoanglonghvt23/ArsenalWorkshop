package me.model.arsenalWorkshop.weapon.processor;

import me.model.arsenalWorkshop.weapon.type.WeaponType;
import me.model.arsenalWorkshop.weapon.data.FireContext;
import me.model.arsenalWorkshop.weapon.data.PenetrationResult;
import me.model.arsenalWorkshop.weapon.data.ShotResult;
import me.model.arsenalWorkshop.weapon.data.WeaponItemData;
import me.model.arsenalWorkshop.weapon.service.FlameService;
import me.model.arsenalWorkshop.weapon.service.MissileLockService;
import me.model.arsenalWorkshop.weapon.service.RocketService;
import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;
import me.model.arsenalWorkshop.vehicle.DamageKind;
import me.model.arsenalWorkshop.vehicle.VehicleTargets;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class WeaponFireProcessor {
    private static final int TRACER_PELLET_INTERVAL = 3;

    private final SpreadProcessor spreadProcessor;
    private final DamageProcessor damageProcessor;
    private final PenetrationProcessor penetrationProcessor;
    private final RecoilProcessor recoilProcessor;
    private final ProjectileVisualProcessor projectileVisualProcessor;
    private final WeaponItemData weaponItemData;
    private final VehicleTargets vehicles;
    private final BlockImpactProcessor blockImpactProcessor;
    private final RocketService rocketService;
    private final FlameService flameService;

    public WeaponFireProcessor(
            SpreadProcessor spreadProcessor,
            DamageProcessor damageProcessor,
            PenetrationProcessor penetrationProcessor,
            RecoilProcessor recoilProcessor,
            ProjectileVisualProcessor projectileVisualProcessor,
            BlockImpactProcessor blockImpactProcessor,
            RocketService rocketService,
            FlameService flameService,
            WeaponItemData weaponItemData,
            VehicleTargets vehicles
    ) {
        this.vehicles = Objects.requireNonNull(vehicles, "vehicles");
        this.spreadProcessor = Objects.requireNonNull(spreadProcessor, "spreadProcessor");
        this.damageProcessor = Objects.requireNonNull(damageProcessor, "damageProcessor");
        this.penetrationProcessor = Objects.requireNonNull(penetrationProcessor, "penetrationProcessor");
        this.recoilProcessor = Objects.requireNonNull(recoilProcessor, "recoilProcessor");
        this.projectileVisualProcessor = Objects.requireNonNull(projectileVisualProcessor, "projectileVisualProcessor");
        this.blockImpactProcessor = Objects.requireNonNull(blockImpactProcessor, "blockImpactProcessor");
        this.rocketService = Objects.requireNonNull(rocketService, "rocketService");
        this.flameService = Objects.requireNonNull(flameService, "flameService");
        this.weaponItemData = Objects.requireNonNull(weaponItemData, "weaponItemData");
    }

    private MissileLockService missileLock;

    public void setMissileLock(MissileLockService missileLock) {
        this.missileLock = missileLock;
    }

    public List<ShotResult> process(FireContext context) {
        Player player = context.getPlayer();
        WeaponTemplate template = context.getTemplate();

        if (template.getRocket() != null) return launchRocket(context);
        if (template.getFlamethrower() != null) return emitFlame(context);

        ItemStack weaponItem = player.getInventory().getItemInMainHand();
        String projectileVisual = weaponItemData.readProjectileVisual(weaponItem);

        int projectileCount = Math.max(1, template.getProjectiles());

        List<ShotResult> results = new ArrayList<>(projectileCount);

        for (int i = 0; i < projectileCount; i++) {
            // Multi-pellet weapons only draw a tracer for every third pellet to limit particle packets.
            String visual = i % TRACER_PELLET_INTERVAL == 0 ? projectileVisual : null;
            ShotResult shotResult = processProjectile(context, visual);
            results.add(shotResult);
        }

        recoilProcessor.process(context);

        return List.copyOf(results);
    }

    private List<ShotResult> launchRocket(FireContext context) {
        Player player = context.getPlayer();
        WeaponTemplate template = context.getTemplate();

        Vector direction = spreadProcessor.apply(player.getEyeLocation().getDirection(), template.getSpread() * context.getRuntime().getWearSpreadMultiplier());
        rocketService.launch(player, template.getRocket(), template.getRange(), direction,
                template.getRocket().homing() == null ? null : missileLock.lockedTarget(player));

        recoilProcessor.process(context);

        return List.of();
    }

    private List<ShotResult> emitFlame(FireContext context) {
        flameService.emit(context.getPlayer(), context.getTemplate());

        recoilProcessor.process(context);

        return List.of();
    }

    private ShotResult processProjectile(FireContext context, String projectileVisual) {
        Player player = context.getPlayer();
        WeaponTemplate template = context.getTemplate();

        Location origin = player.getEyeLocation();
        // Shotgun pellets keep their full pattern; every other weapon is tight on a tap and blooms while firing rapidly.
        double spread = (template.getWeaponType() == WeaponType.SHOTGUN
                ? template.getSpread()
                : template.getSpread() * context.getRuntime().getSpreadMultiplier()) * context.getRuntime().getWearSpreadMultiplier();
        Vector direction = spreadProcessor.apply(origin.getDirection(), spread);
        double range = template.getRange();

        RayTraceResult rayTraceResult = player.getWorld().rayTrace(
                origin,
                direction,
                range,
                FluidCollisionMode.NEVER,
                true,
                0.1,
                entity -> entity != player && !vehicles.isShielded(entity)
        );

        VehicleTargets.Hit vehicleHit = vehicles.rayTrace(player.getWorld(), origin.toVector(), direction, range, player.getUniqueId(), null);
        if (vehicleHit != null && (rayTraceResult == null || vehicleHit.distance() < rayTraceResult.getHitPosition().distance(origin.toVector()))) {
            vehicles.damage(vehicleHit.vehicleId(), DamageKind.BULLET, template.getDamage().getBody());
            rayTraceResult = new RayTraceResult(vehicleHit.point()); // no block or entity: the tracer just ends here
        }

        ShotResult shotResult = new ShotResult(origin, direction, range, rayTraceResult);

        processHit(context, shotResult, projectileVisual);

        return shotResult;
    }

    private void processHit(FireContext context, ShotResult shotResult, String projectileVisual) {
        ShotResult currentShot = shotResult;
        int blocksPenetrated = 0;

        do {
            projectileVisualProcessor.process(currentShot, projectileVisual);

            if (!currentShot.hasHit()) return;

            RayTraceResult rayTraceResult = currentShot.getRayTraceResult();

            if (rayTraceResult.getHitEntity() != null) {
                damageProcessor.process(context, currentShot);
                return;
            }

            if (rayTraceResult.getHitBlock() == null) return;

            blockImpactProcessor.process(currentShot);
            PenetrationResult result = penetrationProcessor.process(context, currentShot, blocksPenetrated);

            blocksPenetrated = result.getBlocksPenetrated();

            if (result.getStatus() != PenetrationResult.Status.PENETRATED) return;

            currentShot = result.getNextShot();
        } while (currentShot != null);
    }
}