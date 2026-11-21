package me.model.arsenalWorkshop.airsupport;

import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;
import me.model.arsenalWorkshop.item.ItemResolver;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * "/arsenal airsupport ..." sub-command. Delegated to from ArsenalCommand so the existing command
 * framework is reused rather than replaced.
 */
public final class AirSupportCommand {
    public static final String PERMISSION_ADMIN = "arsenal.airsupport.admin";

    private static final String GIVE = "give";
    private static final String LIST = "list";
    private static final String REMOVE = "remove";
    private static final String CLEAR = "clear";
    private static final String RELOAD = "reload";

    private static final String RADIO_SUPPLY = "supply";
    private static final String RADIO_AIRSTRIKE = "airstrike";

    private final AirSupportModule module;
    private final AirSupportService service;
    private final ItemResolver itemResolver;

    public AirSupportCommand(AirSupportModule module) {
        this.module = Objects.requireNonNull(module, "module");
        this.service = module.getService();
        this.itemResolver = module.getItemResolver();
    }

    public static void sendUsage(CommandSender sender) {
        sender.sendMessage("/arsenal airsupport give <player> <supply|airstrike>");
        sender.sendMessage("/arsenal airsupport list");
        sender.sendMessage("/arsenal airsupport remove <dropId>");
        sender.sendMessage("/arsenal airsupport clear");
        sender.sendMessage("/arsenal airsupport reload");
    }

    /** @param args the arguments after "airsupport" */
    public void handle(CommandSender sender, String[] args) {
        if (!sender.hasPermission(PERMISSION_ADMIN)) {
            sender.sendMessage("You do not have permission to manage AirSupport.");
            return;
        }

        if (args.length == 0) {
            sendUsage(sender);
            return;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case GIVE -> give(sender, args);
            case LIST -> list(sender);
            case REMOVE -> remove(sender, args);
            case CLEAR -> sender.sendMessage("Removed " + service.removeAllDrops() + " tracked supply drop(s).");
            case RELOAD -> reload(sender);
            default -> sendUsage(sender);
        }
    }

    private void give(CommandSender sender, String[] args) {
        if (args.length != 3) {
            sender.sendMessage("Usage: /arsenal airsupport give <player> <supply|airstrike>");
            return;
        }

        Player target = Bukkit.getPlayerExact(args[1]);

        if (target == null) {
            sender.sendMessage("Player is not online: " + args[1]);
            return;
        }

        AirSupportSettings settings = service.getSettings();
        AirSupportSettings.Radio radio = switch (args[2].toLowerCase(Locale.ROOT)) {
            case RADIO_SUPPLY -> settings.supplyRadio();
            case RADIO_AIRSTRIKE -> settings.strikeRadio();
            default -> null;
        };

        if (radio == null) {
            sender.sendMessage("Unknown or unconfigured radio: " + args[2] + " (use supply or airstrike).");
            return;
        }

        ItemStack item;

        try {
            if (!itemResolver.exists(radio.itemId())) {
                sender.sendMessage("ItemsAdder item not found: " + radio.itemId() + ". Define it in ItemsAdder first.");
                return;
            }

            item = itemResolver.create(radio.itemId(), 1);
        } catch (RuntimeException exception) {
            sender.sendMessage("Failed to create radio: " + exception.getMessage());
            return;
        }

        Map<Integer, ItemStack> leftovers = target.getInventory().addItem(item);
        leftovers.values().forEach(leftover -> target.getWorld().dropItemNaturally(target.getLocation(), leftover));

        sender.sendMessage("Gave " + radio.itemId() + " to " + target.getName() + ".");
    }

    private void list(CommandSender sender) {
        List<String> lines = service.describeActive();

        if (lines.isEmpty()) {
            sender.sendMessage("No active AirSupport operations.");
            return;
        }

        sender.sendMessage("Active AirSupport operations (" + lines.size() + "):");
        lines.forEach(sender::sendMessage);
    }

    private void remove(CommandSender sender, String[] args) {
        if (args.length != 2) {
            sender.sendMessage("Usage: /arsenal airsupport remove <dropId>");
            return;
        }

        int removed = service.removeDrop(args[1]);

        if (removed == 1) sender.sendMessage("Supply drop removed.");
        else if (removed == 0) sender.sendMessage("No tracked supply drop matches: " + args[1]);
        else sender.sendMessage("More than one drop matches that prefix; use more characters.");
    }

    private void reload(CommandSender sender) {
        try {
            module.reload();
            sender.sendMessage("AirSupport configuration reloaded. Check the console for validation messages.");
        } catch (RuntimeException exception) {
            sender.sendMessage("AirSupport reload failed: " + exception.getMessage());
        }
    }

    /** @param args the arguments after "airsupport" */
    public List<String> tabComplete(String[] args) {
        List<String> result = new ArrayList<>();

        if (args.length == 1) {
            result.addAll(List.of(GIVE, LIST, REMOVE, CLEAR, RELOAD));
        } else if (args.length == 2 && args[0].equalsIgnoreCase(GIVE)) {
            Bukkit.getOnlinePlayers().forEach(player -> result.add(player.getName()));
        } else if (args.length == 3 && args[0].equalsIgnoreCase(GIVE)) {
            result.addAll(List.of(RADIO_SUPPLY, RADIO_AIRSTRIKE));
        } else if (args.length == 2 && args[0].equalsIgnoreCase(REMOVE)) {
            result.addAll(service.dropIdPrefixes());
        }

        String input = args[args.length - 1].toLowerCase(Locale.ROOT);
        return result.stream().filter(value -> value.toLowerCase(Locale.ROOT).startsWith(input)).sorted().toList();
    }
}
