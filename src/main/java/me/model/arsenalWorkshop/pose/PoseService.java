package me.model.arsenalWorkshop.pose;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Lets a player sit (rides an invisible marker armor stand) or lie flat (crawling pose). A player has at most one
 * pose. Only ids and block positions are kept, no Player/World references.
 */
public final class PoseService {
    /** The seat is this far above the player's feet; the rider hangs about 0.6 below the stand. Tune by eye. */
    static final double SEAT_OFFSET_Y = 0.5;

    private final ArsenalWorkshop plugin;
    /** player id -> seat entity id. */
    private final Map<UUID, UUID> seats = new HashMap<>();
    /** player id -> where the player sat down, so they are put back there when they get up. */
    private final Map<UUID, Location> seatOrigins = new HashMap<>();
    /** player id -> block position (world id, x, y, z) of the fake barrier that currently forces the crawl pose. */
    private final Map<UUID, FakeBlock> lying = new HashMap<>();

    private record FakeBlock(UUID worldId, int x, int y, int z) {
        Location toLocation(org.bukkit.World world) { return new Location(world, x, y, z); }
    }

    public PoseService(ArsenalWorkshop plugin) {
        this.plugin = plugin;
    }

    public boolean isSitting(Player player) { return seats.containsKey(player.getUniqueId()); }

    public boolean isLying(Player player) { return lying.containsKey(player.getUniqueId()); }

    public boolean isPosed(Player player) { return isSitting(player) || isLying(player); }

    /** @return null on success (or stood up), otherwise the reason for the player. */
    public String toggleSit(Player player) {
        if (isSitting(player)) { standUp(player); return null; }
        if (isLying(player)) standUp(player);
        String blocked = blockedReason(player);
        if (blocked != null) return blocked;

        Location origin = player.getLocation();
        ArmorStand seat = origin.getWorld().spawn(origin.clone().add(0, SEAT_OFFSET_Y, 0), ArmorStand.class, stand -> {
            stand.setInvisible(true);
            stand.setMarker(true);
            stand.setGravity(false);
            stand.setSilent(true);
            stand.setInvulnerable(true);
            stand.setPersistent(false);
        });
        seat.addPassenger(player);
        seats.put(player.getUniqueId(), seat.getUniqueId());
        seatOrigins.put(player.getUniqueId(), origin);
        return null;
    }

    public String toggleLay(Player player) {
        if (isLying(player)) { standUp(player); return null; }
        if (isSitting(player)) standUp(player);
        String blocked = blockedReason(player);
        if (blocked != null) return blocked;

        lying.put(player.getUniqueId(), null);
        player.setPose(Pose.SWIMMING, true);
        moveCeiling(player);
        return null;
    }

    private String blockedReason(Player player) {
        if (player.isInsideVehicle()) return "You cannot do that while riding.";
        if (player.isFlying() || player.isGliding() || player.isSwimming()) return "You cannot do that in the air or water.";
        if (!player.isOnGround()) return "You need to stand on the ground.";
        if (player.getLocation().getBlock().isLiquid()) return "You cannot do that in a liquid.";
        return null;
    }

    /** Called when a lying player changes block: moves the fake low ceiling that keeps the client crawling. */
    public void moveCeiling(Player player) {
        UUID id = player.getUniqueId();
        if (!lying.containsKey(id)) return;
        restoreCeiling(player);

        Block above = player.getLocation().getBlock().getRelative(0, 1, 0);
        if (!above.isPassable() || above.isLiquid()) {
            lying.put(id, null); // already a real ceiling (or something solid), nothing to fake
            return;
        }
        player.sendBlockChange(above.getLocation(), Material.BARRIER.createBlockData());
        lying.put(id, new FakeBlock(above.getWorld().getUID(), above.getX(), above.getY(), above.getZ()));
    }

    private void restoreCeiling(Player player) {
        FakeBlock fake = lying.get(player.getUniqueId());
        if (fake == null) return;
        org.bukkit.World world = plugin.getServer().getWorld(fake.worldId());
        if (world == null) return;
        Location at = fake.toLocation(world);
        player.sendBlockChange(at, at.getBlock().getBlockData());
        lying.put(player.getUniqueId(), null);
    }

    public void standUp(Player player) {
        UUID id = player.getUniqueId();

        UUID seatId = seats.remove(id);
        Location origin = seatOrigins.remove(id);
        if (seatId != null) {
            Entity seat = plugin.getServer().getEntity(seatId);
            if (seat != null) {
                seat.eject();
                seat.remove();
            }
            // Dismounting drops the player beside the seat; put them back where they sat. Not inside the dismount event.
            if (origin != null && player.isOnline() && !player.isDead()) {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (player.isOnline() && !player.isDead() && !isPosed(player)) player.teleport(origin);
                });
            }
        }

        if (lying.containsKey(id)) {
            restoreCeiling(player);
            lying.remove(id);
            player.setPose(Pose.STANDING, false);
        }
    }

    /** Everyone gets up (plugin disable and /arsenal reload). */
    public void clear() {
        for (UUID id : java.util.List.copyOf(seats.keySet())) {
            Player player = plugin.getServer().getPlayer(id);
            if (player != null) standUp(player);
        }
        for (UUID id : java.util.List.copyOf(lying.keySet())) {
            Player player = plugin.getServer().getPlayer(id);
            if (player != null) standUp(player);
        }
        seats.clear();
        seatOrigins.clear();
        lying.clear();
    }

    /** True if this entity is a seat made by this service (so other code can ignore it). */
    public boolean isSeat(Entity entity) {
        return seats.containsValue(entity.getUniqueId());
    }
}
