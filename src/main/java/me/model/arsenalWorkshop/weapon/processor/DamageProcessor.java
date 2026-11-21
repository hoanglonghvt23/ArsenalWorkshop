package me.model.arsenalWorkshop.weapon.processor;

import me.model.arsenalWorkshop.armor.processor.ArmorProcessor;
import me.model.arsenalWorkshop.weapon.service.GunHitTracker;
import me.model.arsenalWorkshop.weapon.type.DamageResult;
import me.model.arsenalWorkshop.weapon.data.FireContext;
import me.model.arsenalWorkshop.weapon.type.HitLocation;
import me.model.arsenalWorkshop.weapon.data.ShotResult;
import me.model.arsenalWorkshop.weapon.template.DamageTemplate;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.RayTraceResult;

import java.util.Objects;

public final class DamageProcessor {
    private final HitLocationProcessor hitLocationProcessor;
    private final GunHitTracker gunHitTracker;
    private final ArmorProcessor armorProcessor;

    public DamageProcessor(HitLocationProcessor hitLocationProcessor, GunHitTracker gunHitTracker, ArmorProcessor armorProcessor) {
        this.gunHitTracker = Objects.requireNonNull(gunHitTracker, "gunHitTracker");
        this.hitLocationProcessor = Objects.requireNonNull(hitLocationProcessor, "hitLocationProcessor");
        this.armorProcessor = Objects.requireNonNull(armorProcessor, "armorProcessor");
    }

    public DamageResult process(FireContext context, ShotResult shotResult) {
        if (!shotResult.hasHit()) {
            return DamageResult.NO_ENTITY;
        }

        RayTraceResult rayTraceResult = shotResult.getRayTraceResult();
        Entity entity = rayTraceResult.getHitEntity();

        if (!(entity instanceof LivingEntity livingEntity)) {
            return DamageResult.INVALID_ENTITY;
        }

        Location hitLocation = shotResult.getHitLocation();

        if (hitLocation == null) {
            return DamageResult.INVALID_ENTITY;
        }

        HitLocation location = hitLocationProcessor.determine(livingEntity, hitLocation);
        DamageTemplate damage = context.getTemplate().getDamage();

        double damageAmount = switch (location) {
            case HEAD -> damage.getHead();
            case BODY -> damage.getBody();
            case FEET -> damage.getFeet();
        };

        if (damageAmount <= 0.0) {
            return DamageResult.NO_DAMAGE;
        }

        damageAmount *= 1.0 - armorProcessor.resolveBlockRatio(livingEntity, location, context.getTemplate().getPenetration().getArmor());

        // MAGIC bypasses vanilla armor, so bullets ignore it; bulletproof armor and netherite are applied by ArmorProcessor above.
        DamageSource source = DamageSource.builder(DamageType.MAGIC)
                .withCausingEntity(context.getPlayer())
                .withDirectEntity(context.getPlayer())
                .build();

        // A death caused by this call fires its death event synchronously, so the marker only lives that long.
        gunHitTracker.begin(livingEntity.getUniqueId(), new GunHitTracker.GunHit(context.getPlayer().getUniqueId(), context.getTemplate().getDisplayName()));
        try {
            livingEntity.damage(damageAmount, source);
        } finally {
            gunHitTracker.end(livingEntity.getUniqueId());
        }

        return DamageResult.SUCCESS;
    }
}