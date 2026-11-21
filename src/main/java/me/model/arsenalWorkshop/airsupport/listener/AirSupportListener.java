package me.model.arsenalWorkshop.airsupport.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import me.model.arsenalWorkshop.airsupport.AirSupportRequestResult;
import me.model.arsenalWorkshop.airsupport.AirSupportService;
import me.model.arsenalWorkshop.airsupport.TargetValidator;
import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;
import me.model.arsenalWorkshop.airsupport.data.AirSupportType;
import me.model.arsenalWorkshop.airsupport.gui.AirSupportConfirmHolder;
import me.model.arsenalWorkshop.airsupport.gui.AirSupportGuiService;
import me.model.arsenalWorkshop.airsupport.input.CoordinatePromptService;
import me.model.arsenalWorkshop.airsupport.runtime.SupplyDropRuntime;
import me.model.arsenalWorkshop.airsupport.supply.SupplyChestManager;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.item.ItemResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;
import java.util.UUID;

/**
 * Radio interaction, chat coordinate input, the confirmation GUI and supply chest events.
 * Accepted requests live in the registry, so quitting or dying never cancels them.
 */
public final class AirSupportListener implements Listener {
    public static final String PERMISSION_SUPPLY = "arsenal.airsupport.supplydrop";
    public static final String PERMISSION_STRIKE = "arsenal.airsupport.airstrike";

    private final AirSupportService service;
    private final CoordinatePromptService prompts;
    private final AirSupportGuiService guiService;
    private final SupplyChestManager chestManager;
    private final ItemResolver itemResolver;
    private final SchedulerManager schedulerManager;

    public AirSupportListener(
            AirSupportService service,
            CoordinatePromptService prompts,
            AirSupportGuiService guiService,
            SupplyChestManager chestManager,
            ItemResolver itemResolver,
            SchedulerManager schedulerManager
    ) {
        this.service = Objects.requireNonNull(service, "service");
        this.prompts = Objects.requireNonNull(prompts, "prompts");
        this.guiService = Objects.requireNonNull(guiService, "guiService");
        this.chestManager = Objects.requireNonNull(chestManager, "chestManager");
        this.itemResolver = Objects.requireNonNull(itemResolver, "itemResolver");
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
    }

    // ---------------------------------------------------------------- radios

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        ItemStack item = event.getItem();
        if (item == null || item.getType().isAir()) return;

        AirSupportSettings settings = service.getSettings();
        AirSupportType type = identifyRadio(settings, item);
        if (type == null) return;

        event.setCancelled(true);
        event.setUseItemInHand(Event.Result.DENY);
        event.setUseInteractedBlock(Event.Result.DENY);

        Player player = event.getPlayer();
        String permission = type == AirSupportType.SUPPLY_DROP ? PERMISSION_SUPPLY : PERMISSION_STRIKE;

        if (!player.hasPermission(permission)) {
            player.sendMessage(ChatColor.RED + "You do not have permission to use this radio.");
            return;
        }

        int remaining = service.cooldownRemaining(player.getUniqueId(), type);

        if (remaining > 0) {
            player.sendMessage(ChatColor.RED + "The radio is on cooldown: " + remaining + "s remaining.");
            return;
        }

        prompts.begin(player.getUniqueId(), type, player.getWorld().getUID(), settings.promptTimeoutSeconds());

        player.sendMessage(ChatColor.GOLD + (type == AirSupportType.SUPPLY_DROP ? "Supply Drop Radio" : "Air Strike Radio")
                + ChatColor.YELLOW + ": type the target coordinates in chat as " + ChatColor.WHITE + "X Y Z"
                + ChatColor.YELLOW + " (world: " + player.getWorld().getName() + "), or type " + ChatColor.WHITE + "cancel"
                + ChatColor.YELLOW + ". Expires in " + settings.promptTimeoutSeconds() + "s.");
    }

    private AirSupportType identifyRadio(AirSupportSettings settings, ItemStack item) {
        if (settings.supplyRadioEnabled() && matches(item, settings.supplyRadio().itemId())) return AirSupportType.SUPPLY_DROP;
        if (settings.strikeRadioEnabled() && matches(item, settings.strikeRadio().itemId())) return AirSupportType.AIR_STRIKE;

        return null;
    }

    private boolean matches(ItemStack item, String itemId) {
        try {
            return itemResolver.matches(item, itemId);
        } catch (RuntimeException exception) {
            return false;
        }
    }

    // ---------------------------------------------------------------- chat input

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();

        if (!prompts.isPrompting(player.getUniqueId())) return;

        event.setCancelled(true);

        String text = PlainTextComponentSerializer.plainText().serialize(event.message());

        // Bukkit/world access must happen on the main thread.
        schedulerManager.runSync(() -> handleChatInput(player, text));
    }

    private void handleChatInput(Player player, String text) {
        UUID playerId = player.getUniqueId();
        CoordinatePromptService.Session session = prompts.get(playerId);

        if (session == null || !player.isOnline()) return;

        if (text.trim().equalsIgnoreCase("cancel")) {
            prompts.end(playerId);
            player.sendMessage(ChatColor.YELLOW + "Request cancelled.");
            return;
        }

        int[] coordinates = CoordinatePromptService.parseCoordinates(text);

        if (coordinates == null) {
            player.sendMessage(ChatColor.RED + "Invalid input. Type three numbers like: 120 70 -340 (or cancel).");
            return;
        }

        World world = player.getServer().getWorld(session.worldId());

        if (world == null) {
            prompts.end(playerId);
            player.sendMessage(ChatColor.RED + "The target world is not available.");
            return;
        }

        TargetValidator.Result validation = service.previewTarget(session.type(), world, coordinates[0], coordinates[1], coordinates[2]);

        if (!validation.valid()) {
            player.sendMessage(ChatColor.RED + validation.reason() + " Type new coordinates or cancel.");
            return;
        }

        prompts.end(playerId);
        guiService.openConfirm(player, session.type(), session.worldId(), coordinates[0], coordinates[1], coordinates[2]);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        prompts.end(event.getPlayer().getUniqueId());
    }

    // ---------------------------------------------------------------- confirmation GUI

    @EventHandler
    public void onGuiClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();

        if (!(top.getHolder() instanceof AirSupportConfirmHolder holder)) return;

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() != top) return;

        int slot = event.getRawSlot();

        if (slot == AirSupportConfirmHolder.CANCEL_SLOT) {
            if (holder.resolve()) player.sendMessage(ChatColor.YELLOW + "Request cancelled.");
            player.closeInventory();
            return;
        }

        if (slot != AirSupportConfirmHolder.CONFIRM_SLOT) return;
        if (!holder.resolve()) return;

        player.closeInventory();

        AirSupportRequestResult result = service.requestManual(
                player.getUniqueId(),
                holder.getType(),
                holder.getWorldId(),
                holder.getX(),
                holder.getY(),
                holder.getZ()
        );

        player.sendMessage((result.accepted() ? ChatColor.GREEN : ChatColor.RED) + result.message());
    }

    @EventHandler
    public void onGuiDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof AirSupportConfirmHolder) event.setCancelled(true);
    }

    // ---------------------------------------------------------------- supply chests

    @EventHandler
    public void onChestClose(InventoryCloseEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();

        if (holder instanceof AirSupportConfirmHolder) return;

        Location location = event.getInventory().getLocation();
        if (location == null) return;

        SupplyDropRuntime drop = chestManager.find(location.getBlock());
        if (drop != null) drop.requestCheck();
    }

    @EventHandler(ignoreCancelled = true)
    public void onChestBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        SupplyDropRuntime drop = chestManager.find(block);

        if (drop != null) chestManager.forget(drop);
    }
}
