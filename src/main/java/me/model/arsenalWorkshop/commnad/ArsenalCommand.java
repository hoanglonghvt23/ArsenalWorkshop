package me.model.arsenalWorkshop.commnad;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.airsupport.AirSupportCommand;
import me.model.arsenalWorkshop.drone.DroneService;
import me.model.arsenalWorkshop.explosive.data.ExplosiveTemplate;
import me.model.arsenalWorkshop.item.ExplosiveItemFactory;
import me.model.arsenalWorkshop.item.MagazineItemFactory;
import me.model.arsenalWorkshop.item.WeaponItemFactory;
import me.model.arsenalWorkshop.magazine.MagazineTemplate;
import me.model.arsenalWorkshop.player.skin.PlayerSkinService;
import me.model.arsenalWorkshop.registry.ExplosiveRegistry;
import me.model.arsenalWorkshop.registry.MagazineRegistry;
import me.model.arsenalWorkshop.registry.WeaponItemRegistry;
import me.model.arsenalWorkshop.weapon.data.WeaponItemMapping;
import me.model.arsenalWorkshop.toolskin.ToolSkinRegistry;
import me.model.arsenalWorkshop.vehicle.VehicleCommand;
import me.model.arsenalWorkshop.workshop.service.WorkshopGuiService;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.function.Supplier;
import java.util.logging.Level;

public final class ArsenalCommand implements CommandExecutor, TabCompleter {

    private static final String PERMISSION_ADMIN = "arsenal.admin";
    private static final String SUBCOMMAND_RELOAD = "reload";
    private static final String SUBCOMMAND_GIVE = "give";
    private static final String SUBCOMMAND_SKIN = "skin";
    private static final String SUBCOMMAND_WORKSHOP = "workshop";
    private static final String SUBCOMMAND_AIRSUPPORT = "airsupport";
    private static final String SUBCOMMAND_VEHICLE = "vehicle";
    private static final String SUBCOMMAND_DRONE = "drone";

    private static final String SKIN_ADD = "add";

    private static final String TYPE_WEAPON = "weapon";
    private static final String TYPE_MAGAZINE = "magazine";
    private static final String TYPE_EXPLOSIVE = "explosive";

    private final ArsenalWorkshop plugin;

    private final WeaponItemFactory weaponItemFactory;
    private final WeaponItemRegistry weaponItemRegistry;

    private final MagazineItemFactory magazineItemFactory;
    private final MagazineRegistry magazineRegistry;

    private final ExplosiveItemFactory explosiveItemFactory;
    private final ExplosiveRegistry explosiveRegistry;

    private final PlayerSkinService playerSkinService;
    private final WorkshopGuiService workshopGuiService;
    private final ToolSkinRegistry toolSkinRegistry;
    private final AirSupportCommand airSupportCommand;
    private final VehicleCommand vehicleCommand;
    private final DroneService droneService;
    private final Supplier<String> reloader;

    public ArsenalCommand(
            ArsenalWorkshop plugin,
            WeaponItemFactory weaponItemFactory,
            WeaponItemRegistry weaponItemRegistry,
            MagazineItemFactory magazineItemFactory,
            MagazineRegistry magazineRegistry,
            ExplosiveItemFactory explosiveItemFactory,
            ExplosiveRegistry explosiveRegistry,
            PlayerSkinService playerSkinService,
            WorkshopGuiService workshopGuiService,
            ToolSkinRegistry toolSkinRegistry,
            AirSupportCommand airSupportCommand,
            VehicleCommand vehicleCommand,
            DroneService droneService,
            Supplier<String> reloader
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.weaponItemFactory = Objects.requireNonNull(weaponItemFactory, "weaponItemFactory");
        this.weaponItemRegistry = Objects.requireNonNull(weaponItemRegistry, "weaponItemRegistry");
        this.magazineItemFactory = Objects.requireNonNull(magazineItemFactory, "magazineItemFactory");
        this.magazineRegistry = Objects.requireNonNull(magazineRegistry, "magazineRegistry");
        this.explosiveItemFactory = Objects.requireNonNull(explosiveItemFactory, "explosiveItemFactory");
        this.explosiveRegistry = Objects.requireNonNull(explosiveRegistry, "explosiveRegistry");
        this.playerSkinService = Objects.requireNonNull(playerSkinService, "playerSkinService");
        this.workshopGuiService = Objects.requireNonNull(workshopGuiService, "workshopGuiService");
        this.toolSkinRegistry = Objects.requireNonNull(toolSkinRegistry, "toolSkinRegistry");
        this.airSupportCommand = Objects.requireNonNull(airSupportCommand, "airSupportCommand");
        this.vehicleCommand = Objects.requireNonNull(vehicleCommand, "vehicleCommand");
        this.droneService = Objects.requireNonNull(droneService, "droneService");
        this.reloader = Objects.requireNonNull(reloader, "reloader");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Everyone may open their skin collection; every other subcommand is admin only.
        boolean skinView = args.length == 1 && args[0].equalsIgnoreCase(SUBCOMMAND_SKIN);
        if (!skinView && !sender.hasPermission(PERMISSION_ADMIN)) {
            sender.sendMessage("You do not have permission to use this command. Use /arsenal skin to view your skins.");
            return true;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase(SUBCOMMAND_RELOAD)) {
            String error = reloader.get();
            sender.sendMessage(error == null ? "ArsenalWorkshop reloaded: all configs reread and gameplay rebuilt." : error);
            return true;
        }

        // Console may add skins (DeluxeMenus point shop runs it as console after taking points).
        if (args.length >= 2 && args[0].equalsIgnoreCase(SUBCOMMAND_SKIN) && args[1].equalsIgnoreCase(SKIN_ADD)) {
            addSkin(sender, args);
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        if (args.length == 0) {
            sendUsage(player);
            return true;
        }

        String subCommand = args[0].toLowerCase(Locale.ROOT);

        if (skinView) {
            workshopGuiService.openSkinCollection(player, 0);
            return true;
        }

        switch (subCommand) {
            case SUBCOMMAND_GIVE -> handleGive(player, args);
            case SUBCOMMAND_SKIN -> handleSkin(player, args);
            case SUBCOMMAND_WORKSHOP -> handleWorkshop(player, args);
            case SUBCOMMAND_AIRSUPPORT -> airSupportCommand.handle(player, Arrays.copyOfRange(args, 1, args.length));
            case SUBCOMMAND_VEHICLE -> vehicleCommand.handle(player, Arrays.copyOfRange(args, 1, args.length));
            case SUBCOMMAND_DRONE -> droneService.give(player, args.length >= 2 ? args[1] : null);
            default -> sendUsage(player);
        }

        return true;
    }

    private void handleWorkshop(Player player, String[] args) {
        if (args.length != 1) {
            player.sendMessage("Usage: /arsenal workshop");
            return;
        }

        workshopGuiService.openMain(player);
    }

    private void handleGive(Player player, String[] args) {
        if (args.length != 3) {
            player.sendMessage("Usage: /arsenal give <weapon|magazine|explosive> <id>");
            return;
        }

        String type = args[1].toLowerCase(Locale.ROOT);
        String id = args[2];

        switch (type) {
            case TYPE_WEAPON -> giveWeapon(player, id);
            case TYPE_MAGAZINE -> giveMagazine(player, id);
            case TYPE_EXPLOSIVE -> giveExplosive(player, id);
            default -> player.sendMessage("Unknown item type: " + type);
        }
    }

    private void handleSkin(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("Usage: /arsenal skin add <player> <item_id>");
            return;
        }

        String action = args[1].toLowerCase(Locale.ROOT);

        switch (action) {
            case SKIN_ADD -> addSkin(player, args);
            default -> player.sendMessage("Unknown skin action: " + action);
        }
    }

    private void addSkin(CommandSender sender, String[] args) {
        if (args.length != 4) {
            sender.sendMessage("Usage: /arsenal skin add <player> <item_id>");
            return;
        }

        Player target = Bukkit.getPlayerExact(args[2]);

        if (target == null) {
            sender.sendMessage("Player is not online: " + args[2]);
            return;
        }

        String itemId = args[3];
        WeaponItemMapping mapping = weaponItemRegistry.get(itemId);

        if (mapping == null && !toolSkinRegistry.contains(itemId)) {
            sender.sendMessage("Unknown weapon or tool skin: " + itemId);
            return;
        }

        if (mapping != null && mapping.isDefaultSkin()) {
            sender.sendMessage("Default skins do not need to be unlocked.");
            return;
        }

        UUID targetId = target.getUniqueId();

        if (!playerSkinService.isLoaded(targetId)) {
            sender.sendMessage("Skin data is not loaded for player: " + target.getName());
            return;
        }

        playerSkinService.unlockSkin(targetId, itemId).whenComplete((result, throwable) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (throwable != null) {
                plugin.getLogger().log(Level.SEVERE, "Failed to add skin " + itemId + " to player " + targetId, throwable);
                sender.sendMessage("Failed to add skin because of a database error.");
                return;
            }

            switch (result) {
                case SUCCESS -> {
                    sender.sendMessage("Added skin " + itemId + " to " + target.getName() + ".");
                    target.sendMessage("You unlocked weapon skin: " + itemId);
                }

                case ALREADY_OWNED -> sender.sendMessage(target.getName() + " already owns skin " + itemId + ".");
                case NOT_LOADED -> sender.sendMessage("Skin data is not loaded for " + target.getName() + ".");
                case DATABASE_DISABLED -> sender.sendMessage("Database is disabled.");
                default -> sender.sendMessage("Unable to add skin. Result: " + result);
            }
        }));
    }

    private void giveWeapon(Player player, String itemId) {
        if (!weaponItemRegistry.contains(itemId)) {
            player.sendMessage("Unknown weapon item: " + itemId);
            return;
        }

        try {
            ItemStack item = weaponItemFactory.create(itemId);
            giveItem(player, item);
            player.sendMessage("Weapon created: " + itemId);
        } catch (IllegalArgumentException exception) {
            player.sendMessage("Failed to create weapon: " + exception.getMessage());
        }
    }

    private void giveMagazine(Player player, String magazineId) {
        if (!magazineRegistry.contains(magazineId)) {
            player.sendMessage("Unknown magazine: " + magazineId);
            return;
        }

        try {
            ItemStack item = magazineItemFactory.create(magazineId);
            giveItem(player, item);
            player.sendMessage("Magazine created: " + magazineId);
        } catch (IllegalArgumentException exception) {
            player.sendMessage("Failed to create magazine: " + exception.getMessage());
        }
    }

    private void giveExplosive(Player player, String explosiveId) {
        if (!explosiveRegistry.contains(explosiveId)) {
            player.sendMessage("Unknown explosive: " + explosiveId);
            return;
        }

        try {
            ItemStack item = explosiveItemFactory.create(explosiveId);
            giveItem(player, item);
            player.sendMessage("Explosive created: " + explosiveId);
        } catch (IllegalArgumentException exception) {
            player.sendMessage("Failed to create explosive: " + exception.getMessage());
        }
    }

    private void giveItem(Player player, ItemStack item) {
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(item);
        if (!leftovers.isEmpty()) leftovers.values().forEach(leftover -> player.getWorld().dropItemNaturally(player.getLocation(), leftover));
    }

    private void sendUsage(Player player) {
        player.sendMessage("Usage:");
        player.sendMessage("/arsenal give <weapon|magazine|explosive> <id>");
        player.sendMessage("/arsenal skin");
        player.sendMessage("/arsenal skin add <player> <item_id>");
        player.sendMessage("/arsenal workshop");
        AirSupportCommand.sendUsage(player);
        VehicleCommand.sendUsage(player);
        player.sendMessage("/arsenal drone [id]");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission(PERMISSION_ADMIN)) return args.length == 1 ? filter(List.of(SUBCOMMAND_SKIN), args[0]) : List.of();

        if (args.length >= 2 && args[0].equalsIgnoreCase(SUBCOMMAND_AIRSUPPORT)) {
            return sender.hasPermission(AirSupportCommand.PERMISSION_ADMIN) ? airSupportCommand.tabComplete(Arrays.copyOfRange(args, 1, args.length)) : List.of();
        }

        if (args.length >= 2 && args[0].equalsIgnoreCase(SUBCOMMAND_VEHICLE)) return vehicleCommand.tabComplete(Arrays.copyOfRange(args, 1, args.length));

        if (args.length == 1) return filter(List.of(SUBCOMMAND_GIVE, SUBCOMMAND_SKIN, SUBCOMMAND_WORKSHOP, SUBCOMMAND_AIRSUPPORT, SUBCOMMAND_VEHICLE, SUBCOMMAND_DRONE, SUBCOMMAND_RELOAD), args[0]);

        if (args.length == 2) {
            if (args[0].equalsIgnoreCase(SUBCOMMAND_DRONE)) return filter(droneService.ids(), args[1]);
            if (args[0].equalsIgnoreCase(SUBCOMMAND_GIVE)) return filter(List.of(TYPE_WEAPON, TYPE_MAGAZINE, TYPE_EXPLOSIVE), args[1]);
            if (args[0].equalsIgnoreCase(SUBCOMMAND_SKIN)) return filter(List.of(SKIN_ADD), args[1]);
        }

        if (args.length == 3 && args[0].equalsIgnoreCase(SUBCOMMAND_GIVE)) {
            if (args[1].equalsIgnoreCase(TYPE_WEAPON)) return filter(weaponItemRegistry.values().stream().map(WeaponItemMapping::getId).toList(), args[2]);
            if (args[1].equalsIgnoreCase(TYPE_MAGAZINE)) return filter(magazineRegistry.values().stream().map(MagazineTemplate::getId).toList(), args[2]);
            if (args[1].equalsIgnoreCase(TYPE_EXPLOSIVE)) return filter(explosiveRegistry.values().stream().map(ExplosiveTemplate::getId).toList(), args[2]);
        }

        if (args.length == 3 && args[0].equalsIgnoreCase(SUBCOMMAND_SKIN) && args[1].equalsIgnoreCase(SKIN_ADD)) {
            return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[2]);
        }

        if (args.length == 4 && args[0].equalsIgnoreCase(SUBCOMMAND_SKIN) && args[1].equalsIgnoreCase(SKIN_ADD)) {
            List<String> skinIds = new ArrayList<>(weaponItemRegistry.values().stream().filter(mapping -> !mapping.isDefaultSkin()).map(WeaponItemMapping::getId).toList());
            toolSkinRegistry.values().forEach(skin -> skinIds.add(skin.itemId()));
            return filter(skinIds, args[3]);
        }

        return List.of();
    }

    private List<String> filter(List<String> values, String input) {
        String lowerInput = input.toLowerCase(Locale.ROOT);
        return values.stream().filter(value -> value.toLowerCase(Locale.ROOT).startsWith(lowerInput)).sorted().toList();
    }
}