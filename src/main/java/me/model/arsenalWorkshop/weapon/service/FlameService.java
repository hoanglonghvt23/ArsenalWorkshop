package me.model.arsenalWorkshop.weapon.service;

import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.weapon.WeaponRuntimeManager;
import me.model.arsenalWorkshop.weapon.data.FlameStreamRuntime;
import me.model.arsenalWorkshop.weapon.data.WeaponRuntime;
import me.model.arsenalWorkshop.weapon.processor.FlameProcessor;
import me.model.arsenalWorkshop.weapon.processor.SpreadProcessor;
import me.model.arsenalWorkshop.weapon.template.FlamethrowerTemplate;
import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Owns every active flame stream and the single timer that moves them. Streams are dropped as soon
 * as their shooter goes offline, dies or stops holding a flamethrower; per-target hit timestamps are
 * dropped with the shooter's last stream.
 */
public final class FlameService {
    private static final int MAX_STREAMS_PER_OWNER = 48;
    private static final int MAX_ACTIVE_STREAMS = 512;
    private static final double SPEED_VARIATION = 0.15;
    private static final int HIT_PRUNE_THRESHOLD = 64;

    private final Server server;
    private final SchedulerManager schedulerManager;
    private final WeaponRuntimeManager runtimeManager;
    private final SpreadProcessor spreadProcessor;
    private final FlameProcessor flameProcessor;

    private final List<FlameStreamRuntime> streams = new ArrayList<>();
    private final Map<UUID, Integer> streamCounts = new HashMap<>();
    private final Map<UUID, Map<UUID, Long>> lastHitTicks = new HashMap<>();

    private BukkitTask task;
    private long currentTick;

    public FlameService(
            Server server,
            SchedulerManager schedulerManager,
            WeaponRuntimeManager runtimeManager,
            SpreadProcessor spreadProcessor,
            FlameProcessor flameProcessor
    ) {
        this.server = Objects.requireNonNull(server, "server");
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
        this.runtimeManager = Objects.requireNonNull(runtimeManager, "runtimeManager");
        this.spreadProcessor = Objects.requireNonNull(spreadProcessor, "spreadProcessor");
        this.flameProcessor = Objects.requireNonNull(flameProcessor, "flameProcessor");
    }

    /**
     * Emits one flame stream from the shooter's eye along their aim, spread inside the weapon cone.
     *
     * @return false when a stream limit was reached and nothing was emitted
     */
    public boolean emit(Player player, WeaponTemplate weapon) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(weapon, "weapon");

        FlamethrowerTemplate flame = weapon.getFlamethrower();
        if (flame == null) return false;

        UUID ownerId = player.getUniqueId();
        if (streams.size() >= MAX_ACTIVE_STREAMS) return false;
        if (streamCounts.getOrDefault(ownerId, 0) >= MAX_STREAMS_PER_OWNER) return false;

        Vector direction = spreadProcessor.apply(player.getEyeLocation().getDirection(), weapon.getSpread());
        double speed = flame.speed() * (1.0 - SPEED_VARIATION + ThreadLocalRandom.current().nextDouble() * 2.0 * SPEED_VARIATION);

        streams.add(new FlameStreamRuntime(
                ownerId,
                player.getWorld().getUID(),
                flame,
                weapon.getDamage().getBody(),
                weapon.getRange(),
                player.getEyeLocation().toVector(),
                direction,
                speed
        ));
        streamCounts.merge(ownerId, 1, Integer::sum);

        start();
        return true;
    }

    /** Removes every stream of a shooter and forgets their hit timestamps. */
    public void cancel(UUID ownerId) {
        Objects.requireNonNull(ownerId, "ownerId");

        streams.removeIf(stream -> stream.getOwnerId().equals(ownerId));
        streamCounts.remove(ownerId);
        lastHitTicks.remove(ownerId);

        if (streams.isEmpty()) stop();
    }

    public int getActiveCount() {
        return streams.size();
    }

    public void clear() {
        stop();
        streams.clear();
        streamCounts.clear();
        lastHitTicks.clear();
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
        currentTick++;

        Iterator<FlameStreamRuntime> iterator = streams.iterator();
        while (iterator.hasNext()) {
            FlameStreamRuntime stream = iterator.next();
            UUID ownerId = stream.getOwnerId();
            Player owner = server.getPlayer(ownerId);
            World world = server.getWorld(stream.getWorldId());

            boolean finished = owner == null
                    || world == null
                    || !isHoldingFlamethrower(owner)
                    || !owner.getWorld().equals(world)
                    || flameProcessor.step(stream, owner, world, hitTicksOf(ownerId), currentTick);

            if (!finished) continue;

            iterator.remove();
            release(ownerId);
        }

        if (streams.isEmpty()) stop();
    }

    private boolean isHoldingFlamethrower(Player owner) {
        if (!owner.isOnline() || owner.isDead()) return false;

        WeaponRuntime runtime = runtimeManager.get(owner.getUniqueId());
        return runtime != null && runtime.getTemplate().getFlamethrower() != null;
    }

    private Map<UUID, Long> hitTicksOf(UUID ownerId) {
        Map<UUID, Long> hits = lastHitTicks.computeIfAbsent(ownerId, ignored -> new HashMap<>());

        if (hits.size() > HIT_PRUNE_THRESHOLD) {
            // Entries older than any plausible hit interval can no longer suppress damage.
            hits.values().removeIf(tick -> currentTick - tick > 200L);
        }

        return hits;
    }

    private void release(UUID ownerId) {
        int remaining = streamCounts.merge(ownerId, -1, Integer::sum);
        if (remaining > 0) return;

        streamCounts.remove(ownerId);
        lastHitTicks.remove(ownerId);
    }
}
