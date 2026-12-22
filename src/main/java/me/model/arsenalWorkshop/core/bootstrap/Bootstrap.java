package me.model.arsenalWorkshop.core.bootstrap;

import java.util.Map;
import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.airsupport.AirSupportCommand;
import me.model.arsenalWorkshop.airsupport.AirSupportModule;
import me.model.arsenalWorkshop.ammunition.data.AmmunitionItemData;
import me.model.arsenalWorkshop.armor.processor.ArmorProcessor;
import me.model.arsenalWorkshop.item.ArmorTooltipBuilder;
import me.model.arsenalWorkshop.armor.type.ArmorSlot;
import me.model.arsenalWorkshop.commnad.ArsenalCommand;
import me.model.arsenalWorkshop.config.model.ToolSkinConfig;
import me.model.arsenalWorkshop.config.model.RepairConfig;
import me.model.arsenalWorkshop.config.model.MedicalConfig;
import me.model.arsenalWorkshop.config.model.GuideConfig;
import me.model.arsenalWorkshop.config.model.ExpeditionConfig;
import me.model.arsenalWorkshop.config.model.UtilityConfig;
import me.model.arsenalWorkshop.utility.ContainerItemService;
import me.model.arsenalWorkshop.utility.ContainerListener;
import me.model.arsenalWorkshop.utility.UtilityListener;
import me.model.arsenalWorkshop.utility.TrapService;
import me.model.arsenalWorkshop.utility.UtilityService;
import me.model.arsenalWorkshop.armor.processor.ArmorEffectService;
import me.model.arsenalWorkshop.utility.UtilitySettings;
import me.model.arsenalWorkshop.expedition.ExpeditionListener;
import me.model.arsenalWorkshop.expedition.ExpeditionService;
import me.model.arsenalWorkshop.expedition.ExpeditionSettings;
import me.model.arsenalWorkshop.guide.GuideCommand;
import me.model.arsenalWorkshop.guide.GuideService;
import me.model.arsenalWorkshop.guide.GuideSettings;
import me.model.arsenalWorkshop.medical.MedicalListener;
import me.model.arsenalWorkshop.medical.MedicalService;
import me.model.arsenalWorkshop.medical.MedicalSettings;
import me.model.arsenalWorkshop.pose.PoseCommand;
import me.model.arsenalWorkshop.pose.PoseListener;
import me.model.arsenalWorkshop.pose.PoseService;
import me.model.arsenalWorkshop.repair.RepairListener;
import me.model.arsenalWorkshop.repair.RepairService;
import me.model.arsenalWorkshop.repair.RepairSettings;
import me.model.arsenalWorkshop.toolskin.ToolSkinRegistry;
import me.model.arsenalWorkshop.toolskin.ToolSkinService;
import me.model.arsenalWorkshop.vehicle.VehicleCommand;
import me.model.arsenalWorkshop.vehicle.VehicleAssemblyListener;
import me.model.arsenalWorkshop.vehicle.VehicleAssemblyService;
import me.model.arsenalWorkshop.config.model.AssemblyConfig;
import me.model.arsenalWorkshop.vehicle.VehicleListener;
import me.model.arsenalWorkshop.vehicle.VehicleRegistry;
import me.model.arsenalWorkshop.vehicle.VehicleService;
import me.model.arsenalWorkshop.vehicle.VehicleHotbar;
import me.model.arsenalWorkshop.vehicle.VehicleTargets;
import me.model.arsenalWorkshop.config.ConfigManager;
import me.model.arsenalWorkshop.drone.DroneListener;
import me.model.arsenalWorkshop.drone.DroneService;
import me.model.arsenalWorkshop.drone.DroneSettings;
import me.model.arsenalWorkshop.config.loader.ConfigException;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;
import me.model.arsenalWorkshop.config.loader.ConfigRegistry;
import me.model.arsenalWorkshop.config.model.*;
import me.model.arsenalWorkshop.core.command.CommandManager;
import me.model.arsenalWorkshop.core.event.EventManager;

import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.core.scheduler.WeaponScheduler;
import me.model.arsenalWorkshop.core.service.ServiceContainer;
import me.model.arsenalWorkshop.database.connection.DatabaseManager;
import me.model.arsenalWorkshop.database.connection.DatabaseSettings;
import me.model.arsenalWorkshop.database.provider.DatabaseProvider;
import me.model.arsenalWorkshop.database.provider.MySqlDatabaseProvider;
import me.model.arsenalWorkshop.database.provider.SqliteDatabaseProvider;
import me.model.arsenalWorkshop.database.repository.PlayerSkinRepository;
import me.model.arsenalWorkshop.database.schema.DatabaseSchema;
import me.model.arsenalWorkshop.database.schema.MySqlDatabaseSchema;
import me.model.arsenalWorkshop.database.schema.SqliteDatabaseSchema;
import me.model.arsenalWorkshop.explosive.ActiveExplosiveRegistry;
import me.model.arsenalWorkshop.explosive.ActivePersistentEffectRegistry;
import me.model.arsenalWorkshop.explosive.ExplosiveEffectDispatcher;
import me.model.arsenalWorkshop.explosive.ExplosiveScheduler;
import me.model.arsenalWorkshop.explosive.data.ExplosiveItemData;
import me.model.arsenalWorkshop.explosive.listener.ExplosiveListener;
import me.model.arsenalWorkshop.explosive.processor.*;
import me.model.arsenalWorkshop.explosive.service.ExplosiveService;
import me.model.arsenalWorkshop.item.*;
import me.model.arsenalWorkshop.magazine.MagazineHudService;
import me.model.arsenalWorkshop.magazine.MagazineItemData;
import me.model.arsenalWorkshop.player.listener.PlayerSkinListener;
import me.model.arsenalWorkshop.player.skin.PlayerSkinCache;
import me.model.arsenalWorkshop.player.skin.PlayerSkinService;
import me.model.arsenalWorkshop.registry.*;
import me.model.arsenalWorkshop.template.factory.*;
import me.model.arsenalWorkshop.template.loader.*;
import me.model.arsenalWorkshop.weapon.service.MissileLockService;
import me.model.arsenalWorkshop.weapon.service.*;
import me.model.arsenalWorkshop.weapon.WeaponRuntimeManager;
import me.model.arsenalWorkshop.weapon.data.WeaponItemData;
import me.model.arsenalWorkshop.weapon.listener.WeaponDeathListener;
import me.model.arsenalWorkshop.weapon.listener.WeaponEquipmentListener;
import me.model.arsenalWorkshop.weapon.listener.WeaponInteractionListener;
import me.model.arsenalWorkshop.weapon.processor.*;
import me.model.arsenalWorkshop.weapon.template.RocketTemplate;
import me.model.arsenalWorkshop.workshop.crafting.WorkshopInventoryService;
import me.model.arsenalWorkshop.workshop.listener.WorkshopGuiListener;
import me.model.arsenalWorkshop.workshop.listener.WorkshopInteractionListener;
import me.model.arsenalWorkshop.workshop.service.WorkshopCraftingService;
import me.model.arsenalWorkshop.workshop.service.WorkshopGuiService;
import me.model.arsenalWorkshop.workshop.service.WorkshopWeaponSkinService;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;

public final class Bootstrap {
    private final ArsenalWorkshop plugin;

    private ServiceContainer services;
    private ConfigManager configManager;
    private boolean gameplayEnabled;
    private final SchedulerManager schedulerManager;
    private final EventManager eventManager;
    private final CommandManager commandManager;

    private WeaponScheduler weaponScheduler;
    private ExplosiveScheduler explosiveScheduler;
    private WeaponTriggerService weaponTriggerService;
    private RepairService repairService;
    private MedicalService medicalService;
    private PoseService poseService;
    private ExpeditionService expeditionService;
    private UtilityService utilityService;
    private TrapService trapService;
    private ArmorEffectService armorEffectService;
    private ContainerItemService containerItemService;
    private VehicleService vehicleService;
    private DroneService droneService;
    private VehicleAssemblyService assemblyService;
    /** PlaceholderAPI expansion (typed Object so the class is only loaded when PlaceholderAPI is present). */
    private Object skinPlaceholders;
    private RocketService rocketService;
    private FlameService flameService;
    private AirSupportModule airSupportModule;

    private DatabaseManager databaseManager;
    private volatile boolean active;
    private PlayerSkinService playerSkinService;

    public Bootstrap(ArsenalWorkshop plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.services = new ServiceContainer();
        this.schedulerManager = new SchedulerManager(plugin);
        this.eventManager = new EventManager(plugin);
        this.commandManager = new CommandManager(plugin);
    }

    public void enable() {
        active = true;

        plugin.getLogger().info("========================================");
        plugin.getLogger().info("Starting ArsenalWorkshop...");
        plugin.getLogger().info("Paper Version : " + plugin.getServer().getVersion());
        plugin.getLogger().info("Plugin Version: " + plugin.getPluginMeta().getVersion());

        registerCoreServices();

        ConfigLoader configLoader = new ConfigLoader(plugin);
        ConfigRegistry configRegistry = new ConfigRegistry();
        configManager = new ConfigManager(configRegistry);

        configManager.register(new MainConfig(configLoader));
        configManager.register(new WeaponConfig(configLoader));
        configManager.register(new MagazineConfig(configLoader));
        configManager.register(new ArmorConfig(configLoader));
        configManager.register(new ExplosiveConfig(configLoader));
        configManager.register(new WorkshopConfig(configLoader));
        configManager.register(new ItemConfig(configLoader));
        configManager.register(new AirSupportConfig(configLoader));
        configManager.register(new ToolSkinConfig(configLoader));
        configManager.register(new RepairConfig(configLoader));
        configManager.register(new MedicalConfig(configLoader));
        configManager.register(new GuideConfig(configLoader));
        configManager.register(new ExpeditionConfig(configLoader));
        configManager.register(new UtilityConfig(configLoader));
        configManager.register(new VehicleConfig(configLoader));
        configManager.register(new DroneConfig(configLoader));
        configManager.register(new AssemblyConfig(configLoader));

        configManager.loadAll();

        services.registerService(ConfigManager.class, configManager);

        initializeDatabase(configManager);
    }

    public void disable() {
        active = false;
        gameplayEnabled = false;

        stopGameplay();
        if (databaseManager != null) databaseManager.close();
    }

    private void registerCoreServices() {
        services.registerService(SchedulerManager.class, schedulerManager);
        services.registerService(EventManager.class, eventManager);
        services.registerService(CommandManager.class, commandManager);
    }

    private void registerSkinPlaceholders() {
        unregisterSkinPlaceholders();
        if (!Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) return;
        me.model.arsenalWorkshop.player.skin.SkinPlaceholders expansion =
                new me.model.arsenalWorkshop.player.skin.SkinPlaceholders(playerSkinService);
        expansion.register();
        skinPlaceholders = expansion;
    }

    private void unregisterSkinPlaceholders() {
        if (skinPlaceholders instanceof me.model.arsenalWorkshop.player.skin.SkinPlaceholders expansion) {
            expansion.unregister();
        }
        skinPlaceholders = null;
    }

    private void stopGameplay() {
        if (weaponScheduler != null) weaponScheduler.stop();
        if (weaponTriggerService != null) weaponTriggerService.clear();
        if (repairService != null) repairService.clear();
        if (medicalService != null) medicalService.clear();
        if (poseService != null) poseService.clear();
        if (expeditionService != null) expeditionService.clear();
        if (containerItemService != null) containerItemService.clear();
        if (utilityService != null) utilityService.clear();
        if (trapService != null) trapService.clear();
        if (armorEffectService != null) armorEffectService.clear();
        if (droneService != null) droneService.clear();
        if (assemblyService != null) assemblyService.shutdown();
        if (vehicleService != null) vehicleService.shutdown();
        if (services.containsService(WeaponScopeService.class)) services.getService(WeaponScopeService.class).clear();
        unregisterSkinPlaceholders();
        if (rocketService != null) rocketService.clear();
        if (flameService != null) flameService.clear();
        if (playerSkinService != null) playerSkinService.clear();
        if (airSupportModule != null) airSupportModule.stop();
        if (explosiveScheduler != null) explosiveScheduler.stop();
    }

    /**
     * Rereads every config file and rebuilds all gameplay objects (registries, services, listeners, timers).
     * The database connection is kept. Thrown explosives, flying rockets and flames, and pending radio
     * strikes are dropped. If a config file cannot be parsed nothing is touched; if a template is invalid
     * gameplay stays down until the file is fixed and the command is run again.
     *
     * @return null on success, otherwise a message for the sender
     */
    public String reload() {
        if (!active || !gameplayEnabled) return "Gameplay is not enabled yet (database still starting, or a previous reload failed: fix the config and retry).";

        try {
            configManager.reloadAll();
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "Reload aborted, a config file could not be read.", exception);
            return "Reload aborted, nothing changed: " + exception.getMessage();
        }

        releaseHeldWeapons();
        gameplayEnabled = false;
        stopGameplay();
        HandlerList.unregisterAll(plugin);
        Bukkit.getScheduler().cancelTasks(plugin);

        services = new ServiceContainer();
        registerCoreServices();
        services.registerService(ConfigManager.class, configManager);
        services.registerService(DatabaseManager.class, databaseManager);

        try {
            enableGameplay(configManager);
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "Reload failed, gameplay is disabled until the config is fixed.", exception);
            return "Reload failed, gameplay is disabled until fixed (run /arsenal reload again): " + exception.getMessage();
        }

        restoreHeldWeapons();

        return null;
    }

    /** Gives back pending magazines and writes the live ammo to the items before the runtimes are dropped. */
    private void releaseHeldWeapons() {
        if (!services.containsService(WeaponService.class)) return;

        WeaponService weaponService = services.getService(WeaponService.class);
        WeaponEquipmentService equipmentService = services.getService(WeaponEquipmentService.class);
        WeaponHudService hudService = services.getService(WeaponHudService.class);
        WeaponScopeService scopeService = services.getService(WeaponScopeService.class);

        for (Player player : Bukkit.getOnlinePlayers()) {
            weaponService.cancelReload(player);
            scopeService.disable(player);
            equipmentService.unequip(player, player.getInventory().getItemInMainHand());
            hudService.stop(player);
        }
    }

    private void restoreHeldWeapons() {
        WeaponEquipmentService equipmentService = services.getService(WeaponEquipmentService.class);
        WeaponHudService hudService = services.getService(WeaponHudService.class);

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (equipmentService.equip(player, player.getInventory().getItemInMainHand())) hudService.start(player);
        }
    }

    private void initializeDatabase(ConfigManager configManager) {
        MainConfig mainConfig = configManager.get(MainConfig.class);
        DatabaseSettings settings = mainConfig.getDatabaseSettings(plugin.getDataFolder().toPath());

        DatabaseProvider provider = switch (settings.type()) {
            case MYSQL -> new MySqlDatabaseProvider();
            case SQLITE -> new SqliteDatabaseProvider();
        };

        DatabaseSchema schema = switch (settings.type()) {
            case MYSQL -> new MySqlDatabaseSchema();
            case SQLITE -> new SqliteDatabaseSchema();
        };

        databaseManager = new DatabaseManager(settings, provider, schema);

        services.registerService(DatabaseManager.class, databaseManager);

        if (!settings.enabled()) {
            plugin.getLogger().warning("Database is disabled.");
            enableGameplay(configManager);
            return;
        }

        plugin.getLogger().info("Initializing " + settings.type() + " database...");

        databaseManager.initialize().whenComplete((ignored, throwable) -> {
            if (!active) return;

            if (throwable != null) {
                plugin.getLogger().log(Level.SEVERE, "Failed to initialize database.", throwable);
                Bukkit.getScheduler().runTask(plugin, () -> Bukkit.getPluginManager().disablePlugin(plugin));
                return;
            }

            plugin.getLogger().info(settings.type() + " database initialized successfully.");

            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!active) return;
                enableGameplay(configManager);
            });
        });
    }

    private void validateRocketExplosives(WeaponRegistry weaponRegistry, ExplosiveRegistry explosiveRegistry) {
        weaponRegistry.values().forEach(weapon -> {
            RocketTemplate rocket = weapon.getRocket();
            if (rocket == null) return;
            if (explosiveRegistry.contains(rocket.explosiveId())) return;

            throw new ConfigException("Weapon '" + weapon.getId() + "' references unknown explosive '" + rocket.explosiveId() + "' in rocket.explosive");
        });
    }

    private void enableGameplay(ConfigManager configManager) {
        //Player Skin
        PlayerSkinRepository playerSkinRepository = new PlayerSkinRepository(databaseManager);
        PlayerSkinCache playerSkinCache = new PlayerSkinCache();
        playerSkinService = new PlayerSkinService(playerSkinRepository, playerSkinCache);

        services.registerService(PlayerSkinRepository.class, playerSkinRepository);
        services.registerService(PlayerSkinCache.class, playerSkinCache);
        services.registerService(PlayerSkinService.class, playerSkinService);

        eventManager.registerListener(new PlayerSkinListener(plugin, playerSkinService));

        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID playerId = player.getUniqueId();

            playerSkinService.load(playerId).exceptionally(throwable -> {
                plugin.getLogger().log(Level.SEVERE, "Failed to load weapon skins for player " + playerId, throwable);
                return null;
            });
        }

        //Magazine
        MagazineRegistry magazineRegistry = new MagazineRegistry();
        MagazineTemplateFactory magazineTemplateFactory = new MagazineTemplateFactory();
        MagazineConfig magazineConfig = configManager.get(MagazineConfig.class);
        MagazineTemplateLoader magazineTemplateLoader = new MagazineTemplateLoader(magazineConfig.getConfiguration(), magazineRegistry, magazineTemplateFactory);
        magazineTemplateLoader.load();

        MagazineItemData magazineItemData = new MagazineItemData(plugin, magazineRegistry);

        services.registerService(MagazineRegistry.class, magazineRegistry);
        services.registerService(MagazineItemData.class, magazineItemData);

        //Magazine Item
        MagazineItemFactory magazineItemFactory = new MagazineItemFactory(magazineRegistry, magazineItemData);
        services.registerService(MagazineItemFactory.class, magazineItemFactory);

        // Action bar "current / capacity" while a magazine is held
        services.registerService(MagazineHudService.class, new MagazineHudService(magazineItemData, magazineRegistry, schedulerManager));

        //Explosive
        ExplosiveRegistry explosiveRegistry = new ExplosiveRegistry();
        VehicleTargets vehicleTargets = new VehicleTargets();
        ExplosiveTemplateFactory explosiveTemplateFactory = new ExplosiveTemplateFactory();
        ExplosiveConfig explosiveConfig = configManager.get(ExplosiveConfig.class);
        ExplosiveTemplateLoader explosiveTemplateLoader = new ExplosiveTemplateLoader(explosiveConfig.getConfiguration(), explosiveRegistry, explosiveTemplateFactory);
        explosiveTemplateLoader.load();

        ExplosiveItemData explosiveItemData = new ExplosiveItemData(plugin, explosiveRegistry);
        ExplosiveItemFactory explosiveItemFactory = new ExplosiveItemFactory(explosiveRegistry, explosiveItemData);

        ActiveExplosiveRegistry activeExplosiveRegistry = new ActiveExplosiveRegistry();
        ActivePersistentEffectRegistry persistentEffectRegistry = new ActivePersistentEffectRegistry();

        ExplosiveEffectDispatcher explosiveEffectDispatcher = new ExplosiveEffectDispatcher(List.of(
                new DamageEffectProcessor(vehicleTargets),
                new KnockbackEffectProcessor(),
                new PotionExplosiveEffectProcessor(),
                new FlashEffectProcessor(),
                new FireEffectProcessor(),
                new SmokeEffectProcessor(),
                new ParticleExplosiveEffectProcessor(),
                new AudioExplosiveEffectProcessor(),
                new TerrainEffectProcessor(),
                new ZoneEffectProcessor()
        ));

        ExplosiveThrowProcessor explosiveThrowProcessor = new ExplosiveThrowProcessor();
        ExplosivePhysicsProcessor explosivePhysicsProcessor = new ExplosivePhysicsProcessor(plugin.getServer());
        ExplosiveDetonationProcessor explosiveDetonationProcessor = new ExplosiveDetonationProcessor(plugin.getServer(), explosiveEffectDispatcher, persistentEffectRegistry);
        ExplosiveService explosiveService = new ExplosiveService(
                explosiveRegistry,
                explosiveItemData,
                explosiveThrowProcessor,
                activeExplosiveRegistry,
                100
        );
        explosiveScheduler = new ExplosiveScheduler(
                plugin.getServer(),
                schedulerManager,
                activeExplosiveRegistry,
                persistentEffectRegistry,
                explosivePhysicsProcessor,
                explosiveDetonationProcessor,
                1
        );

        services.registerService(ExplosiveRegistry.class, explosiveRegistry);
        services.registerService(ExplosiveItemData.class, explosiveItemData);
        services.registerService(ExplosiveItemFactory.class, explosiveItemFactory);
        services.registerService(ActiveExplosiveRegistry.class, activeExplosiveRegistry);
        services.registerService(ActivePersistentEffectRegistry.class, persistentEffectRegistry);
        services.registerService(ExplosiveService.class, explosiveService);
        services.registerService(ExplosiveScheduler.class, explosiveScheduler);
        eventManager.registerListener(new ExplosiveListener(explosiveItemData, explosiveService));
        explosiveScheduler.start();

        //Weapon
        WeaponRegistry weaponRegistry = new WeaponRegistry();
        WeaponTemplateFactory weaponTemplateFactory = new WeaponTemplateFactory();
        WeaponConfig weaponConfig = configManager.get(WeaponConfig.class);
        WeaponTemplateLoader weaponTemplateLoader = new WeaponTemplateLoader(weaponConfig.getConfigurations(), weaponRegistry, weaponTemplateFactory);
        weaponTemplateLoader.load();

        WeaponRuntimeManager runtimeManager = new WeaponRuntimeManager();
        WeaponItemData weaponItemData = new WeaponItemData(plugin);
        WeaponEquipmentService weaponEquipmentService = new WeaponEquipmentService(runtimeManager, weaponRegistry, weaponItemData);
        WeaponHudService weaponHudService = new WeaponHudService(runtimeManager, schedulerManager);

        SpreadProcessor spreadProcessor = new SpreadProcessor();
        HitLocationProcessor hitLocationProcessor = new HitLocationProcessor();
        //Armor
        ArmorRegistry armorRegistry = new ArmorRegistry();
        ArmorConfig armorConfig = configManager.get(ArmorConfig.class);
        armorRegistry.clear();
        for (ArmorSlot slot : ArmorSlot.values()) {
            new ArmorTemplateLoader(armorConfig.getConfiguration(slot), armorRegistry, new ArmorTemplateFactory(slot)).load();
        }

        MainConfig mainConfig = configManager.get(MainConfig.class);
        ArmorProcessor armorProcessor = new ArmorProcessor(armorRegistry, mainConfig.getNetheriteBlockRatio(), mainConfig.getNetheritePenetrationThreshold());
        services.registerService(ArmorRegistry.class, armorRegistry);

        GunHitTracker gunHitTracker = new GunHitTracker();
        DamageProcessor damageProcessor = new DamageProcessor(
                hitLocationProcessor,
                gunHitTracker,
                armorProcessor
        );
        PenetrationProcessor penetrationProcessor = new PenetrationProcessor();
        RecoilProcessor recoilProcessor = new RecoilProcessor();
        ProjectileVisualProcessor projectileVisualProcessor = new ProjectileVisualProcessor();
        WeaponAudioProcessor audioProcessor = new WeaponAudioProcessor();
        BlockImpactProcessor blockImpactProcessor = new BlockImpactProcessor();

        validateRocketExplosives(weaponRegistry, explosiveRegistry);

        rocketService = new RocketService(plugin.getServer(), schedulerManager, new RocketProcessor(vehicleTargets), explosiveRegistry, explosiveDetonationProcessor, vehicleTargets);
        flameService = new FlameService(plugin.getServer(), schedulerManager, runtimeManager, spreadProcessor, new FlameProcessor(vehicleTargets));

        WeaponFireProcessor fireProcessor = new WeaponFireProcessor(
                spreadProcessor,
                damageProcessor,
                penetrationProcessor,
                recoilProcessor,
                projectileVisualProcessor,
                blockImpactProcessor,
                rocketService,
                flameService,
                weaponItemData, vehicleTargets
        );

        ItemResolver itemResolver = new NamespacedItemResolver();
        WeaponDurabilityService durabilityService = new WeaponDurabilityService(weaponItemData);

        WeaponService weaponService = new WeaponService(
                runtimeManager,
                fireProcessor,
                weaponItemData,
                magazineRegistry,
                magazineItemData,
                magazineItemFactory,
                schedulerManager,
                audioProcessor,
                durabilityService
        );

        MissileLockService missileLock = new MissileLockService(plugin.getServer(), schedulerManager, runtimeManager, vehicleTargets);
        weaponService.setMissileLock(missileLock);
        fireProcessor.setMissileLock(missileLock);
        WeaponScopeService weaponScopeService = new WeaponScopeService(plugin, runtimeManager);
        armorProcessor.setHelmetOverride(weaponScopeService::effectiveHelmet);
        eventManager.registerListener(new me.model.arsenalWorkshop.weapon.listener.ScopeHelmetListener(plugin, weaponScopeService));
        weaponTriggerService = new WeaponTriggerService(runtimeManager, weaponService);
        weaponScheduler = new WeaponScheduler(schedulerManager, weaponTriggerService, recoilProcessor);
        weaponScheduler.start();

        services.registerService(WeaponRegistry.class, weaponRegistry);
        services.registerService(WeaponRuntimeManager.class, runtimeManager);
        services.registerService(WeaponFireProcessor.class, fireProcessor);
        services.registerService(WeaponService.class, weaponService);
        services.registerService(RocketService.class, rocketService);
        services.registerService(FlameService.class, flameService);
        services.registerService(WeaponItemData.class, weaponItemData);
        services.registerService(WeaponEquipmentService.class, weaponEquipmentService);
        services.registerService(WeaponHudService.class, weaponHudService);
        services.registerService(WeaponTriggerService.class, weaponTriggerService);
        services.registerService(WeaponScheduler.class, weaponScheduler);
        services.registerService(WeaponScopeService.class, weaponScopeService);

        repairService = new RepairService(plugin, schedulerManager, itemResolver, weaponItemData, durabilityService,
                RepairSettings.load(configManager.get(RepairConfig.class).getConfiguration()));
        services.registerService(RepairService.class, repairService);
        eventManager.registerListener(new RepairListener(repairService, schedulerManager));

        medicalService = new MedicalService(plugin, schedulerManager, itemResolver,
                MedicalSettings.load(configManager.get(MedicalConfig.class).getConfiguration()));
        services.registerService(MedicalService.class, medicalService);
        eventManager.registerListener(new MedicalListener(medicalService, gunHitTracker));
        Bukkit.getOnlinePlayers().forEach(medicalService::restore);

        registerSkinPlaceholders();

        poseService = new PoseService(plugin);
        services.registerService(PoseService.class, poseService);
        eventManager.registerListener(new PoseListener(poseService));
        PoseCommand poseCommand = new PoseCommand(poseService);
        commandManager.registerCommand("sit", poseCommand);
        commandManager.registerCommand("lay", poseCommand);

        GuideCommand guideCommand = new GuideCommand(new GuideService(
                GuideSettings.load(configManager.get(GuideConfig.class).getConfiguration())));
        commandManager.registerCommand("guide", guideCommand);
        commandManager.registerCommand("help", guideCommand);
        eventManager.registerListener(guideCommand);

        ExpeditionSettings expeditionSettings = ExpeditionSettings.load(configManager.get(ExpeditionConfig.class).getConfiguration());
        if (expeditionSettings.enabled() && itemResolver.exists(expeditionSettings.radioItem())) {
            expeditionService = new ExpeditionService(plugin, schedulerManager, expeditionSettings);
            eventManager.registerListener(new ExpeditionListener(expeditionService, itemResolver, expeditionSettings));
            Bukkit.getOnlinePlayers().forEach(expeditionService::restore);
        } else {
            expeditionService = null;
            if (expeditionSettings.enabled()) plugin.getLogger().warning("Expedition radio is off: the item " + expeditionSettings.radioItem() + " does not exist.");
        }

        armorEffectService = new ArmorEffectService(armorProcessor, schedulerManager);
        armorEffectService.start();
        eventManager.registerListener(armorEffectService);

        UtilitySettings utilitySettings = UtilitySettings.load(configManager.get(UtilityConfig.class).getConfiguration());
        if (utilitySettings.enabled()) {
            utilityService = new UtilityService(plugin, schedulerManager, itemResolver, utilitySettings);
            utilityService.start();
            containerItemService = new ContainerItemService(plugin, itemResolver, utilityService, magazineItemData, utilitySettings);
            trapService = new TrapService(plugin, schedulerManager, itemResolver, utilityService, utilitySettings,
                    explosiveRegistry, explosiveDetonationProcessor, medicalService);
            trapService.start();
            eventManager.registerListener(new UtilityListener(utilityService, containerItemService, trapService));
            eventManager.registerListener(new ContainerListener(containerItemService));
        } else {
            utilityService = null;
            containerItemService = null;
            trapService = null;
        }

        eventManager.registerListener(new WeaponDeathListener(gunHitTracker, configManager.get(MainConfig.class).getGunDeathMessage()));
        eventManager.registerListener(new WeaponInteractionListener(weaponService, weaponTriggerService, weaponEquipmentService, weaponItemData, weaponHudService, weaponScopeService,
                player -> repairService.isRepairing(player) || (droneService != null && droneService.isFlying(player)) || (vehicleService != null && vehicleService.hasCannonControl(player))));
        eventManager.registerListener(new WeaponEquipmentListener(weaponEquipmentService, weaponService, weaponItemData, weaponHudService, schedulerManager, weaponTriggerService, weaponScopeService));

        //Weapon Item
        WeaponItemRegistry weaponItemRegistry = new WeaponItemRegistry();
        ItemConfig itemConfig = configManager.get(ItemConfig.class);
        WeaponItemLoader weaponItemLoader = new WeaponItemLoader(itemConfig.getConfiguration(), weaponItemRegistry);
        weaponItemLoader.load();

        weaponItemRegistry.rebuildIndexes();
        weaponItemRegistry.validateDefaults();

        WeaponItemFactory weaponItemFactory = new WeaponItemFactory(plugin, weaponItemRegistry, weaponRegistry, magazineRegistry);

        services.registerService(WeaponItemRegistry.class, weaponItemRegistry);
        services.registerService(WeaponItemFactory.class, weaponItemFactory);

        //Workshop

        WorkshopRegistry workshopRegistry = new WorkshopRegistry();
        WorkshopCategoryFactory workshopCategoryFactory = new WorkshopCategoryFactory();
        WorkshopRecipeFactory workshopRecipeFactory = new WorkshopRecipeFactory();

        WorkshopConfig workshopConfig = configManager.get(WorkshopConfig.class);

        Map<String, DroneSettings> droneSettings = DroneSettings.load(configManager.get(DroneConfig.class).getConfiguration(), itemResolver, explosiveRegistry, plugin.getLogger());
        WorkshopRecipeLoader workshopRecipeLoader = new WorkshopRecipeLoader(
                workshopConfig,
                workshopRegistry,
                workshopCategoryFactory,
                workshopRecipeFactory,
                weaponRegistry,
                magazineRegistry,
                explosiveRegistry,
                itemResolver,
                droneSettings.keySet()
        );
        workshopRecipeLoader.load();
        ArmorTooltipBuilder armorTooltipBuilder = new ArmorTooltipBuilder(armorRegistry);
        WorkshopInventoryService workshopInventoryService = new WorkshopInventoryService(itemResolver);
        WorkshopWeaponSkinService workshopWeaponSkinService = new WorkshopWeaponSkinService(weaponItemRegistry, playerSkinService);
        WorkshopCraftingService workshopCraftingService = new WorkshopCraftingService(
                workshopInventoryService,
                itemResolver,
                weaponItemRegistry,
                weaponItemFactory,
                magazineItemFactory,
                explosiveItemFactory,
                armorTooltipBuilder,
                playerSkinService
        );

        ToolSkinRegistry toolSkinRegistry = new ToolSkinRegistry();
        toolSkinRegistry.load(configManager.get(ToolSkinConfig.class).getConfiguration(), itemResolver);
        ToolSkinService toolSkinService = new ToolSkinService(plugin, toolSkinRegistry, playerSkinService, itemResolver, weaponItemData);
        services.registerService(ToolSkinRegistry.class, toolSkinRegistry);
        services.registerService(ToolSkinService.class, toolSkinService);

        WorkshopGuiService workshopGuiService = new WorkshopGuiService(
                workshopRegistry,
                itemResolver,
                weaponItemRegistry,
                workshopWeaponSkinService,
                magazineItemFactory,
                explosiveItemFactory,
                armorTooltipBuilder,
                weaponRegistry,
                toolSkinRegistry,
                toolSkinService,
                mainConfig.getWorkshopGuiGlyphExtra(),
                magazineRegistry
        );
        WorkshopGuiListener workshopGuiListener = new WorkshopGuiListener(workshopGuiService, workshopCraftingService, toolSkinService);
        
        String workshopItemId = mainConfig.getWorkshopItemId();
        WorkshopInteractionListener workshopInteractionListener = new WorkshopInteractionListener(workshopItemId, workshopGuiService);

        services.registerService(ItemResolver.class, itemResolver);
        services.registerService(WorkshopRegistry.class, workshopRegistry);
        services.registerService(WorkshopInventoryService.class, workshopInventoryService);
        services.registerService(WorkshopWeaponSkinService.class, workshopWeaponSkinService);
        services.registerService(WorkshopCraftingService.class, workshopCraftingService);
        services.registerService(WorkshopGuiService.class, workshopGuiService);

        eventManager.registerListener(workshopGuiListener);
        eventManager.registerListener(workshopInteractionListener);

        //Air Support
        airSupportModule = new AirSupportModule(
                plugin,
                configManager.get(AirSupportConfig.class),
                schedulerManager,
                eventManager,
                itemResolver,
                explosiveService,
                explosiveRegistry,
                activeExplosiveRegistry
        );
        services.registerService(AirSupportModule.class, airSupportModule);
        airSupportModule.start();

        //Vehicle
        VehicleHotbar vehicleHotbar = new VehicleHotbar(plugin, player -> {
            weaponTriggerService.stop(player);
            weaponService.cancelReload(player);
            weaponScopeService.disable(player);
            weaponEquipmentService.unequip(player, player.getInventory().getItemInMainHand());
            weaponHudService.stop(player);
        }, player -> {
            if (plugin.isEnabled() && weaponEquipmentService.equip(player, player.getInventory().getItemInMainHand())) weaponHudService.start(player);
        });
        plugin.getServer().getOnlinePlayers().forEach(vehicleHotbar::restore);
        VehicleRegistry vehicleRegistry = new VehicleRegistry();
        vehicleRegistry.load(configManager.get(VehicleConfig.class).getConfiguration(), itemResolver, explosiveRegistry);
        vehicleService = new VehicleService(plugin, schedulerManager, itemResolver, vehicleRegistry, rocketService, vehicleHotbar, weaponScopeService);
        vehicleTargets.bind(vehicleService);
        schedulerManager.runSync(vehicleService::loadExisting);
        services.registerService(VehicleService.class, vehicleService);
        eventManager.registerListener(new VehicleListener(vehicleService, vehicleHotbar, schedulerManager, repairService));

        //Vehicle assembly
        assemblyService = new VehicleAssemblyService(plugin, schedulerManager, itemResolver, vehicleService, repairService,
                configManager.get(AssemblyConfig.class).getConfiguration());
        vehicleTargets.bind(assemblyService);
        schedulerManager.runSync(assemblyService::loadExisting);
        eventManager.registerListener(new VehicleAssemblyListener(assemblyService, schedulerManager));

        //Drone
        droneService = new DroneService(plugin, schedulerManager, itemResolver, vehicleHotbar, weaponScopeService, gunHitTracker,
                droneSettings,
                explosiveRegistry, explosiveDetonationProcessor, vehicleTargets,
                vehicleService, medicalService, airSupportModule.getService());
        armorProcessor.setEquipmentOverride(droneService::equipmentOf);
        services.registerService(DroneService.class, droneService);
        workshopCraftingService.setDroneItems(droneService::createItem);
        workshopGuiService.setDroneItems(droneService::createItem);
        eventManager.registerListener(new DroneListener(droneService, schedulerManager));
        plugin.getServer().getOnlinePlayers().forEach(droneService::restore);

        //Command
        ArsenalCommand arsenalCommand = new ArsenalCommand(
                plugin,
                weaponItemFactory,
                weaponItemRegistry,
                magazineItemFactory,
                magazineRegistry,
                explosiveItemFactory,
                explosiveRegistry,
                playerSkinService,
                workshopGuiService,
                toolSkinRegistry,
                new AirSupportCommand(airSupportModule),
                new VehicleCommand(vehicleService),
                droneService,
                this::reload
        );
        commandManager.registerCommand("arsenal", arsenalCommand, arsenalCommand);

        gameplayEnabled = true;

        plugin.getLogger().info("ArsenalWorkshop started successfully.");
        plugin.getLogger().info("========================================");
    }

}