package me.model.arsenalWorkshop.vehicle;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** {@code /arsenal vehicle ...} (the caller already checked arsenal.admin). */
public final class VehicleCommand {
    private static final String SPAWN = "spawn";
    private static final String REMOVE = "remove";
    private static final String LIST = "list";
    private static final String CLEAR = "clear";
    private static final String SEAT = "seat";

    private static final double SPAWN_DISTANCE = 3.0;
    private static final double REMOVE_RADIUS = 8.0;

    private final VehicleService service;

    public VehicleCommand(VehicleService service) {
        this.service = Objects.requireNonNull(service, "service");
    }

    public static void sendUsage(Player player) {
        player.sendMessage("/arsenal vehicle spawn <id>");
        player.sendMessage("/arsenal vehicle remove   (the one you drive, or the nearest)");
        player.sendMessage("/arsenal vehicle list");
        player.sendMessage("/arsenal vehicle clear");
        player.sendMessage("/arsenal vehicle seat   (while riding: how high your feet are, for tuning seats)");
    }

    public void handle(Player player, String[] args) {
        if (args.length == 0) {
            sendUsage(player);
            return;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case SPAWN -> spawn(player, args);
            case REMOVE -> player.sendMessage(service.removeNear(player, REMOVE_RADIUS) ? "Vehicle removed." : "No vehicle within " + (int) REMOVE_RADIUS + " blocks.");
            case LIST -> list(player);
            case CLEAR -> player.sendMessage("Removed " + service.clear() + " vehicle(s).");
            case SEAT -> player.sendMessage(service.describeRide(player));
            default -> sendUsage(player);
        }
    }

    private void spawn(Player player, String[] args) {
        if (args.length != 2) {
            player.sendMessage("Usage: /arsenal vehicle spawn <id>");
            return;
        }

        Location location = player.getLocation();
        Vector ahead = location.getDirection().setY(0);
        if (ahead.lengthSquared() > 0) location.add(ahead.normalize().multiply(SPAWN_DISTANCE));
        location.setPitch(0.0f);

        String error = service.spawn(args[1], location, true);
        player.sendMessage(error == null ? "Vehicle spawned. Right click it to get in." : error);
    }

    private void list(Player player) {
        String ids = service.templates().stream().map(VehicleTemplate::id).sorted().reduce((a, b) -> a + ", " + b).orElse("none");
        player.sendMessage("Vehicles: " + ids + " (" + service.count() + " spawned)");
    }

    public List<String> tabComplete(String[] args) {
        if (args.length == 1) return filter(List.of(SPAWN, REMOVE, LIST, CLEAR, SEAT), args[0]);
        if (args.length == 2 && args[0].equalsIgnoreCase(SPAWN)) return filter(service.templates().stream().map(VehicleTemplate::id).toList(), args[1]);
        return List.of();
    }

    private static List<String> filter(List<String> values, String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        return values.stream().filter(value -> value.toLowerCase(Locale.ROOT).startsWith(lower)).sorted().toList();
    }
}
