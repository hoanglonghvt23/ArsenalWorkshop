package me.model.arsenalWorkshop.explosive.service;

import me.model.arsenalWorkshop.explosive.ActiveExplosiveRegistry;
import me.model.arsenalWorkshop.explosive.data.ExplosiveItemData;
import me.model.arsenalWorkshop.explosive.data.ExplosiveRuntime;
import me.model.arsenalWorkshop.explosive.data.ExplosiveTemplate;
import me.model.arsenalWorkshop.explosive.processor.ExplosiveThrowProcessor;
import me.model.arsenalWorkshop.explosive.type.ExplosiveThrowMode;
import me.model.arsenalWorkshop.explosive.type.ExplosiveThrowResult;
import me.model.arsenalWorkshop.registry.ExplosiveRegistry;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.Objects;
import java.util.UUID;

public final class ExplosiveService {
    private final ExplosiveRegistry explosiveRegistry;
    private final ExplosiveItemData explosiveItemData;
    private final ExplosiveThrowProcessor throwProcessor;
    private final ActiveExplosiveRegistry activeRegistry;
    private final int maxActiveExplosives;

    public ExplosiveService(
            ExplosiveRegistry explosiveRegistry,
            ExplosiveItemData explosiveItemData,
            ExplosiveThrowProcessor throwProcessor,
            ActiveExplosiveRegistry activeRegistry,
            int maxActiveExplosives
    ) {
        this.explosiveRegistry = Objects.requireNonNull(explosiveRegistry, "explosiveRegistry");
        this.explosiveItemData = Objects.requireNonNull(explosiveItemData, "explosiveItemData");
        this.throwProcessor = Objects.requireNonNull(throwProcessor, "throwProcessor");
        this.activeRegistry = Objects.requireNonNull(activeRegistry, "activeRegistry");

        if (maxActiveExplosives <= 0) throw new IllegalArgumentException("maxActiveExplosives must be > 0");

        this.maxActiveExplosives = maxActiveExplosives;
    }

    public ExplosiveThrowResult throwExplosive(Player player, ItemStack item, ExplosiveThrowMode throwMode) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(throwMode, "throwMode");

        String explosiveId = explosiveItemData.readExplosiveId(item);
        if (explosiveId == null) return ExplosiveThrowResult.NOT_EXPLOSIVE;

        ExplosiveTemplate template = explosiveRegistry.get(explosiveId);
        if (template == null) return ExplosiveThrowResult.UNKNOWN_EXPLOSIVE;
        if (!template.isEnabled()) return ExplosiveThrowResult.DISABLED;
        if (activeRegistry.size() >= maxActiveExplosives) return ExplosiveThrowResult.MAX_ACTIVE_REACHED;

        ExplosiveRuntime runtime;

        try {
            runtime = throwProcessor.create(player, item, template, throwMode);
        } catch (RuntimeException exception) {
            return ExplosiveThrowResult.SPAWN_FAILED;
        }

        activeRegistry.register(runtime);
        consumeOne(item);

        return ExplosiveThrowResult.SUCCESS;
    }

    /**
     * Spawns an explosive that was not thrown by a player (for example an air-dropped bomb).
     * The runtime goes through the same physics, detonation and effect pipeline as a thrown one.
     */
    public ExplosiveRuntime spawnExplosive(
            UUID ownerId,
            String explosiveId,
            Location location,
            ItemStack visualItem,
            Vector velocity,
            boolean detonateOnImpact
    ) {
        Objects.requireNonNull(explosiveId, "explosiveId");

        ExplosiveTemplate template = explosiveRegistry.get(explosiveId);
        if (template == null) throw new IllegalArgumentException("Unknown explosive: " + explosiveId);
        if (!template.isEnabled()) throw new IllegalArgumentException("Explosive is disabled: " + explosiveId);
        if (activeRegistry.size() >= maxActiveExplosives) throw new IllegalStateException("Maximum active explosives reached");

        ExplosiveRuntime runtime = throwProcessor.createAt(ownerId, template, location, visualItem, velocity);
        runtime.setDetonateOnImpact(detonateOnImpact);
        activeRegistry.register(runtime);

        return runtime;
    }

    private void consumeOne(ItemStack item) {
        if (item.getAmount() <= 1) {
            item.setAmount(0);
            return;
        }

        item.setAmount(item.getAmount() - 1);
    }
}