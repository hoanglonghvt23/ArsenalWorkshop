package me.model.arsenalWorkshop.weapon.service;
import dev.lone.itemsadder.api.ItemsAdder;
import me.model.arsenalWorkshop.ammunition.data.AmmunitionItemData;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.item.MagazineItemFactory;
import me.model.arsenalWorkshop.magazine.MagazineItemData;
import me.model.arsenalWorkshop.magazine.MagazineRuntime;

import me.model.arsenalWorkshop.registry.AmmunitionRegistry;
import me.model.arsenalWorkshop.registry.MagazineRegistry;
import me.model.arsenalWorkshop.weapon.WeaponRuntimeManager;
import me.model.arsenalWorkshop.weapon.data.FireContext;
import me.model.arsenalWorkshop.magazine.MagazineTemplate;
import me.model.arsenalWorkshop.weapon.data.WeaponItemData;
import me.model.arsenalWorkshop.weapon.processor.WeaponAudioProcessor;
import me.model.arsenalWorkshop.weapon.template.ReloadTemplate;
import me.model.arsenalWorkshop.weapon.type.FireResult;
import me.model.arsenalWorkshop.weapon.data.WeaponRuntime;
import me.model.arsenalWorkshop.weapon.processor.WeaponFireProcessor;
import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;
import me.model.arsenalWorkshop.weapon.type.ReloadResult;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public final class WeaponService {
    private final WeaponRuntimeManager runtimeManager;
    private final WeaponFireProcessor fireProcessor;
    private final WeaponAudioProcessor audioProcessor;
    private final WeaponItemData weaponItemData;
    private final MagazineRegistry magazineRegistry;
    private final MagazineItemData magazineItemData;
    private final SchedulerManager schedulerManager;
    private final MagazineItemFactory magazineItemFactory;
    private final WeaponDurabilityService durabilityService;
    private final Random random = new Random();

    public WeaponService(
            WeaponRuntimeManager runtimeManager,
            WeaponFireProcessor fireProcessor,
            WeaponItemData weaponItemData,
            MagazineRegistry magazineRegistry,
            MagazineItemData magazineItemData,
            MagazineItemFactory magazineItemFactory,
            SchedulerManager schedulerManager,
            WeaponAudioProcessor audioProcessor,
            WeaponDurabilityService durabilityService
    ) {
        this.runtimeManager = Objects.requireNonNull(runtimeManager, "runtimeManager");
        this.fireProcessor = Objects.requireNonNull(fireProcessor, "fireProcessor");
        this.weaponItemData = Objects.requireNonNull(weaponItemData, "weaponItemData");
        this.magazineRegistry = Objects.requireNonNull(magazineRegistry, "magazineRegistry");
        this.magazineItemData = Objects.requireNonNull(magazineItemData, "magazineItemData");
        this.magazineItemFactory = Objects.requireNonNull(magazineItemFactory, "magazineItemFactory");
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
        this.audioProcessor = Objects.requireNonNull(audioProcessor, "audioProcessor");
        this.durabilityService = Objects.requireNonNull(durabilityService, "durabilityService");
    }

    private MissileLockService missileLock;

    public void setMissileLock(MissileLockService missileLock) {
        this.missileLock = missileLock;
    }

    public FireResult fire(Player player) {
        Objects.requireNonNull(player, "player");

        WeaponRuntime runtime = runtimeManager.get(player.getUniqueId());

        if (runtime == null) return FireResult.NO_WEAPON;
        if (runtime.isReloading()) return FireResult.RELOADING;
        if (runtime.isJammed()) return FireResult.JAMMED;

        if (runtime.isDrawing(System.currentTimeMillis())) return FireResult.EQUIPPING;

        WeaponTemplate template = runtime.getTemplate();
        ReloadTemplate reload = template.getReload();

        if (reload == null) {
            audioProcessor.playDryFire(player, template);
            return FireResult.EMPTY_MAGAZINE;
        }

        switch (reload.getType()) {
            case MAGAZINE -> {
                MagazineRuntime magazine = runtime.getMagazine();
                if (magazine == null || magazine.isEmpty()) {
                    audioProcessor.playDryFire(player, template);
                    return FireResult.EMPTY_MAGAZINE;
                }
            }

            case INDIVIDUAL -> {
                if (runtime.getInternalAmmo() <= 0) {
                    audioProcessor.playDryFire(player, template);
                    return FireResult.EMPTY_MAGAZINE;
                }
            }
        }

        long currentTime = System.currentTimeMillis();
        long fireInterval = calculateFireInterval(template.getFireRateRpm());

        if (currentTime - runtime.getLastFireTime() < fireInterval) return FireResult.COOLDOWN;

        if (durabilityService.isBroken(player.getInventory().getItemInMainHand())) {
            durabilityService.explode(player);
            runtimeManager.remove(player.getUniqueId());
            return FireResult.BROKEN;
        }

        // A heat seeker is never fired blind.
        if (template.getRocket() != null && template.getRocket().homing() != null && missileLock.lockedTarget(player) == null) {
            audioProcessor.playDryFire(player, template);
            return FireResult.NO_LOCK;
        }

        ItemStack heldWeapon = player.getInventory().getItemInMainHand();
        double jamChance = template.getJamChance() + durabilityService.extraJamChance(heldWeapon);

        if (jamChance > 0.0 && random.nextDouble() < jamChance) {
            runtime.setJammed(true);
            audioProcessor.playJam(player, template);
            return FireResult.JAMMED;
        }

        ItemStack weaponItem = player.getInventory().getItemInMainHand();

        switch (reload.getType()) {
            case MAGAZINE -> {
                MagazineRuntime magazine = runtime.getMagazine();
                magazine.setCurrentAmmo(magazine.getCurrentAmmo() - 1);

                if (magazine.isEmpty()) {
                    runtime.setMagazine(null);
                    weaponItemData.clearMagazine(weaponItem);
                } else {
                    weaponItemData.writeMagazine(weaponItem, magazine);
                }
            }

            case INDIVIDUAL -> {
                runtime.setInternalAmmo(runtime.getInternalAmmo() - 1);
                weaponItemData.writeInternalAmmo(weaponItem, runtime.getInternalAmmo());
            }
        }

        runtime.registerShot(currentTime, runtime.getLastFireTime());
        runtime.setLastFireTime(currentTime);

        audioProcessor.playFire(player, template);
        runtime.setWearSpreadMultiplier(durabilityService.spreadMultiplier(weaponItem));
        durabilityService.registerShot(player, weaponItem, template.getShotsPerDurability());

        FireContext context = new FireContext(player, runtime);
        fireProcessor.process(context);

        return FireResult.SUCCESS;
    }

    private long calculateFireInterval(int fireRateRpm) {
        if (fireRateRpm <= 0) {
            return Long.MAX_VALUE;
        }

        return Math.round(60000.0 / fireRateRpm);
    }

    public FireResult unjam(Player player) {
        Objects.requireNonNull(player, "player");

        WeaponRuntime runtime = runtimeManager.get(player.getUniqueId());

        if (runtime == null) return FireResult.NO_WEAPON;
        if (!runtime.isJammed()) return FireResult.NOT_JAMMED;
        if (runtime.isUnjamming()) return FireResult.UNJAMMING;

        double duration = 2.0;

        runtime.setUnjamming(true);
        runtime.setUnjamStartTime(System.currentTimeMillis());
        runtime.setUnjamDurationMillis((long) (duration * 1000L));

        audioProcessor.playUnjam(player, runtime.getTemplate());
        BukkitTask task = schedulerManager.runLater(() -> {
            if (!runtime.isUnjamming()) return;
            runtime.setJammed(false);
            runtime.setUnjamming(false);
            runtime.setUnjamTask(null);
            runtime.setUnjamStartTime(0L);
            runtime.setUnjamDurationMillis(0L);
        }, secondsToTicks(duration));

        runtime.setUnjamTask(task);

        return FireResult.UNJAMMING;
    }

    public ReloadResult reload(Player player) {
        Objects.requireNonNull(player, "player");

        UUID playerId = player.getUniqueId();
        WeaponRuntime runtime = runtimeManager.get(playerId);

        if (runtime == null) return ReloadResult.NO_WEAPON;
        if (runtime.isReloading()) return ReloadResult.ALREADY_RELOADING;
        if (runtime.isJammed()) return ReloadResult.JAMMED;
        if (runtime.isDrawing(System.currentTimeMillis())) return ReloadResult.EQUIPPING;

        ReloadTemplate reload = runtime.getTemplate().getReload();
        if (reload == null) return ReloadResult.NO_MAGAZINE;

        ReloadResult result;

        switch (reload.getType()) {
            case MAGAZINE -> {
                MagazineRuntime currentMagazine = runtime.getMagazine();

                if (currentMagazine == null) {
                    result = reloadFirstMagazine(player, runtime, reload.getDuration());
                } else {
                    result = reloadMagazine(player, runtime, reload.getDuration());
                }
            }

            case INDIVIDUAL -> result = reloadIndividual(player, runtime, reload);

            default -> {
                return ReloadResult.NO_MAGAZINE;
            }
        }

        if (result == ReloadResult.SUCCESS) audioProcessor.playReload(player, runtime.getTemplate());

        return result;
    }

    private ReloadResult reloadFirstMagazine(Player player, WeaponRuntime runtime, double duration) {
        List<String> compatibleMagazineIds = runtime.getTemplate().getMagazineIds();
        ItemStack magazineItem = findCompatibleMagazine(player.getInventory(), compatibleMagazineIds);
        if (magazineItem == null) {
            return ReloadResult.NO_MAGAZINE;
        }
        MagazineRuntime newMagazine = magazineItemData.readRuntime(magazineItem);
        if (newMagazine == null) {
            return ReloadResult.INVALID_MAGAZINE;
        }

        MagazineTemplate magazineTemplate = magazineRegistry.get(newMagazine.getTemplateId());
        if (magazineTemplate == null) {
            return ReloadResult.INVALID_MAGAZINE;
        }
        player.getInventory().removeItem(magazineItem);
        runtime.setPendingMagazine(newMagazine);
        runtime.setReloading(true);
        prepareReloadTimer(runtime, duration);
        long delay = secondsToTicks(duration);
        BukkitTask task = schedulerManager.runLater(() -> {
            if (!runtime.isReloading()) {
                return;
            }
            MagazineRuntime pendingMagazine = runtime.getPendingMagazine();
            if (pendingMagazine == null) {
                finishReload(runtime);
                return;
            }

            runtime.setMagazine(pendingMagazine);
            runtime.setPendingMagazine(null);

            ItemStack weaponItem = player.getInventory().getItemInMainHand();
            weaponItemData.writeMagazine(weaponItem, pendingMagazine);
            finishReload(runtime);

        }, delay);

        runtime.setReloadTask(task);

        return ReloadResult.SUCCESS;
    }

    private ReloadResult reloadMagazine(Player player, WeaponRuntime runtime, double duration) {
        PlayerInventory inventory = player.getInventory();
        List<String> compatibleMagazineIds = runtime.getTemplate().getMagazineIds();

        ItemStack newMagazineItem = findCompatibleMagazine(inventory, compatibleMagazineIds);
        if (newMagazineItem == null) {
            return ReloadResult.NO_MAGAZINE;
        }
        MagazineRuntime newMagazine = magazineItemData.readRuntime(newMagazineItem);
        if (newMagazine == null) {
            return ReloadResult.INVALID_MAGAZINE;
        }
        MagazineTemplate newMagazineTemplate = magazineRegistry.get(newMagazine.getTemplateId());
        if (newMagazineTemplate == null) {
            return ReloadResult.INVALID_MAGAZINE;
        }
        MagazineRuntime oldMagazine = runtime.getMagazine();

        inventory.removeItem(newMagazineItem);
        runtime.setPendingMagazine(newMagazine);
        runtime.setReloading(true);
        prepareReloadTimer(runtime, duration);
        long delay = secondsToTicks(duration);
        BukkitTask task = schedulerManager.runLater(() -> {
            if (!runtime.isReloading()) {
                return;
            }

            MagazineRuntime pendingMagazine = runtime.getPendingMagazine();
            if (pendingMagazine == null) {
                finishReload(runtime);
                return;
            }

            if (oldMagazine != null) {
                boolean returned = returnMagazineToInventory(player, oldMagazine);
                if (!returned) {
                    returnMagazineToInventory(player, pendingMagazine);
                    runtime.setPendingMagazine(null);
                    runtime.setReloading(false);
                    runtime.cancelReloadTask();

                    clearReloadTimer(runtime);
                    return;
                }
            }

            runtime.setMagazine(pendingMagazine);
            runtime.setPendingMagazine(null);

            ItemStack weaponItem = player.getInventory().getItemInMainHand();
            weaponItemData.writeMagazine(weaponItem, pendingMagazine);
            finishReload(runtime);

        }, delay);
        runtime.setReloadTask(task);
        return ReloadResult.SUCCESS;
    }

    /**
     * Reloads ammunition one round at a time.
     */
    private ReloadResult reloadIndividual(Player player, WeaponRuntime runtime, ReloadTemplate reload) {
        int capacity = reload.getInternalCapacity();

        if (runtime.getInternalAmmo() >= capacity) {
            return ReloadResult.MAGAZINE_FULL;
        }

        List<String> compatibleMagazineIds = runtime.getTemplate().getMagazineIds();

        ItemStack sourceContainer = findCompatibleAmmoContainer(
                player.getInventory(),
                compatibleMagazineIds
        );

        if (sourceContainer == null) {
            return ReloadResult.NO_AMMUNITION;
        }

        runtime.setReloading(true);
        prepareReloadTimer(runtime, reload.getDuration());

        long delay = secondsToTicks(reload.getDuration());

        BukkitTask task = schedulerManager.runTimer(() -> {
            if (!runtime.isReloading()) {
                runtime.cancelReloadTask();
                clearReloadTimer(runtime);
                return;
            }

            if (runtime.getInternalAmmo() >= capacity) {
                finishReload(runtime);
                return;
            }

            ItemStack currentContainer = findCompatibleAmmoContainer(
                    player.getInventory(),
                    compatibleMagazineIds
            );

            if (currentContainer == null) {
                finishReload(runtime);
                return;
            }

            if (!consumeOneFromContainer(currentContainer)) {
                finishReload(runtime);
                return;
            }

            runtime.setInternalAmmo(runtime.getInternalAmmo() + 1);

            ItemStack weaponItem = player.getInventory().getItemInMainHand();
            weaponItemData.writeInternalAmmo(weaponItem, runtime.getInternalAmmo());

            if (runtime.getInternalAmmo() >= capacity) {
                finishReload(runtime);
                return;
            }

            // Restart the countdown so the HUD shows the timer again for the next round.
            prepareReloadTimer(runtime, reload.getDuration());

        }, delay, delay);

        runtime.setReloadTask(task);

        return ReloadResult.SUCCESS;
    }

    private ItemStack findCompatibleAmmoContainer(PlayerInventory inventory, List<String> compatibleMagazineIds) {
        for (ItemStack item : inventory.getStorageContents()) {
            if (item == null || item.getType().isAir()) continue;

            MagazineRuntime magazine = magazineItemData.readRuntime(item);
            if (magazine == null) continue;
            if (!compatibleMagazineIds.contains(magazine.getTemplateId())) continue;
            if (magazine.getCurrentAmmo() <= 0) continue;

            return item;
        }

        return null;
    }

    private boolean consumeOneFromContainer(ItemStack item) {
        MagazineRuntime container = magazineItemData.readRuntime(item);

        if (container == null) return false;
        if (container.getCurrentAmmo() <= 0) return false;

        container.setCurrentAmmo(container.getCurrentAmmo() - 1);
        magazineItemData.writeRuntime(item, container);

        return true;
    }

    private ItemStack findCompatibleMagazine(PlayerInventory inventory, List<String> magazineIds) {
        for (ItemStack item : inventory.getContents()) {
            if (item == null || item.getType().isAir()) {
                continue;
            }
            String magazineId = magazineItemData.readMagazineId(item);
            if (magazineId == null) {
                continue;
            }
            if (magazineIds.contains(magazineId) && magazineItemData.readCurrentAmmo(item) > 0) {
                return item;
            }
        }

        return null;
    }

    private boolean returnMagazineToInventory(Player player, MagazineRuntime magazine) {
        ItemStack item;
        try {
            item = magazineItemFactory.create(magazine.getTemplateId(), magazine.getCurrentAmmo());
        } catch (IllegalArgumentException exception) {
            return false;
        }
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(item);
        if (!leftovers.isEmpty()) {
            leftovers.values().forEach(leftover -> player.getWorld().dropItemNaturally(player.getLocation(), leftover));
        }
        return true;
    }

    public void cancelReload(Player player) {
        Objects.requireNonNull(player, "player");
        UUID playerId = player.getUniqueId();
        WeaponRuntime runtime = runtimeManager.get(playerId);

        if (runtime == null || !runtime.isReloading()) {
            return;
        }

        MagazineRuntime pendingMagazine = runtime.getPendingMagazine();
        if (pendingMagazine != null) {
            boolean returned = returnMagazineToInventory(player, pendingMagazine);
            if (returned) {
                runtime.setPendingMagazine(null);
            }
        }

        runtime.setReloading(false);
        runtime.cancelReloadTask();

        clearReloadTimer(runtime);
    }

    private void prepareReloadTimer(WeaponRuntime runtime, double duration) {
        runtime.setReloadStartTime(System.currentTimeMillis());
        runtime.setReloadDurationMillis((long) (duration * 1000L));
    }

    private void finishReload(WeaponRuntime runtime) {
        runtime.setReloading(false);
        runtime.cancelReloadTask();
        clearReloadTimer(runtime);
    }

    private void clearReloadTimer(WeaponRuntime runtime) {
        runtime.setReloadStartTime(0L);
        runtime.setReloadDurationMillis(0L);
    }

    private long secondsToTicks(double seconds) {
        if (seconds <= 0.0) {
            return 0L;
        }
        return Math.max(1L, Math.round(seconds * 20.0));
    }
}