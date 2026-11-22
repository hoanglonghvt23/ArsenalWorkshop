package me.model.arsenalWorkshop.airsupport;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;
import me.model.arsenalWorkshop.airsupport.gui.AirSupportGuiService;
import me.model.arsenalWorkshop.airsupport.input.CoordinatePromptService;
import me.model.arsenalWorkshop.airsupport.listener.AirSupportListener;
import me.model.arsenalWorkshop.airsupport.runtime.ActiveAirSupportRegistry;
import me.model.arsenalWorkshop.airsupport.strike.StrikeProcessor;
import me.model.arsenalWorkshop.airsupport.supply.SupplyChestManager;
import me.model.arsenalWorkshop.airsupport.supply.SupplyDropProcessor;
import me.model.arsenalWorkshop.airsupport.supply.SupplyLootService;
import me.model.arsenalWorkshop.config.model.AirSupportConfig;
import me.model.arsenalWorkshop.core.event.EventManager;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.explosive.ActiveExplosiveRegistry;
import me.model.arsenalWorkshop.explosive.service.ExplosiveService;
import me.model.arsenalWorkshop.item.ItemResolver;
import me.model.arsenalWorkshop.registry.ExplosiveRegistry;
import me.model.arsenalWorkshop.registry.SupplyDropRegistry;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;

import java.util.Objects;

/**
 * Wires the AirSupport subsystem together and owns its lifecycle (start, reload, stop).
 */
public final class AirSupportModule {
    private final ArsenalWorkshop plugin;
    private final AirSupportConfig config;
    private final AirSupportSettingsParser parser;
    private final ActiveAirSupportRegistry active = new ActiveAirSupportRegistry();
    private final CoordinatePromptService prompts = new CoordinatePromptService();
    private final RadioCooldownTracker cooldowns = new RadioCooldownTracker();

    private final AirSupportService service;
    private final AutoSupplyDropPlanner planner;
    private final AirSupportScheduler scheduler;
    private final AirSupportListener listener;
    private final ItemResolver itemResolver;

    public AirSupportModule(
            ArsenalWorkshop plugin,
            AirSupportConfig config,
            SchedulerManager schedulerManager,
            EventManager eventManager,
            ItemResolver itemResolver,
            ExplosiveService explosiveService,
            ExplosiveRegistry explosiveRegistry,
            ActiveExplosiveRegistry activeExplosiveRegistry
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.config = Objects.requireNonNull(config, "config");
        this.itemResolver = Objects.requireNonNull(itemResolver, "itemResolver");
        this.parser = new AirSupportSettingsParser(plugin.getLogger());

        AirSupportSettingsParser.Result parsed = parser.parse(config.getConfiguration());

        SupplyDropRegistry definitions = new SupplyDropRegistry();
        ChunkTicketManager tickets = new ChunkTicketManager(plugin, plugin.getServer());
        TargetValidator validator = new TargetValidator();
        SupplyLootService lootService = new SupplyLootService(itemResolver, plugin.getLogger());
        SupplyChestManager chestManager = new SupplyChestManager(plugin, active, tickets);
        SupplyDropProcessor supplyProcessor = new SupplyDropProcessor(plugin.getServer(), active, chestManager, lootService, validator, plugin.getLogger());
        RestrictionChecker restrictionChecker = new RestrictionChecker();
        StrikeProcessor strikeProcessor = new StrikeProcessor(plugin.getServer(), explosiveService, activeExplosiveRegistry, active, tickets, validator, plugin.getLogger());

        this.service = new AirSupportService(
                plugin.getServer(),
                plugin.getLogger(),
                definitions,
                active,
                cooldowns,
                tickets,
                validator,
                restrictionChecker,
                lootService,
                supplyProcessor,
                chestManager,
                strikeProcessor,
                explosiveRegistry,
                itemResolver,
                parsed.settings()
        );

        this.planner = new AutoSupplyDropPlanner(plugin.getServer(), schedulerManager, service, plugin.getLogger());
        this.scheduler = new AirSupportScheduler(schedulerManager, service, planner, prompts, cooldowns);
        this.listener = new AirSupportListener(service, prompts, new AirSupportGuiService(), chestManager, schedulerManager);

        service.applySettings(parsed);
        eventManager.registerListener(listener);
    }

    public AirSupportService getService() {
        return service;
    }

    public ItemResolver getItemResolver() {
        return itemResolver;
    }

    public void start() {
        AirSupportSettings settings = service.getSettings();

        if (!settings.enabled()) {
            plugin.getLogger().warning("AirSupport is disabled.");
            return;
        }

        planner.reset(settings);
        scheduler.start(settings.tickIntervalTicks());
        plugin.getLogger().info("AirSupport started.");
    }

    /**
     * Reloads airsupport.yml. Operations already in flight keep their own immutable snapshot and finish normally;
     * the automatic timer restarts from the new settings.
     */
    public void reload() {
        scheduler.stop();
        planner.stop();

        config.reload();
        service.applySettings(parser.parse(config.getConfiguration()));

        start();
    }

    public void stop() {
        scheduler.stop();
        planner.stop();
        prompts.clear();
        service.shutdown();

        for (Player player : plugin.getServer().getOnlinePlayers()) {
            InventoryHolder holder = player.getOpenInventory().getTopInventory().getHolder();
            if (holder instanceof me.model.arsenalWorkshop.airsupport.gui.AirSupportConfirmHolder) player.closeInventory();
        }
    }
}
