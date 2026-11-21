package me.model.arsenalWorkshop.airsupport.supply;

import me.model.arsenalWorkshop.airsupport.data.LootEntry;
import me.model.arsenalWorkshop.airsupport.data.SupplyDropDefinition;
import me.model.arsenalWorkshop.item.ItemResolver;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Rolls configured loot into a container. Every roll picks one valid entry with equal probability,
 * independently of previous rolls, so the same entry can be picked repeatedly.
 */
public final class SupplyLootService {
    private final ItemResolver itemResolver;
    private final Logger logger;

    public SupplyLootService(ItemResolver itemResolver, Logger logger) {
        this.itemResolver = Objects.requireNonNull(itemResolver, "itemResolver");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public boolean hasValidEntries(SupplyDropDefinition definition) {
        for (LootEntry entry : definition.entries()) {
            if (isValid(entry)) return true;
        }

        return false;
    }

    /** @return the number of stacks placed; 0 means nothing could be generated. */
    public int fill(Inventory inventory, SupplyDropDefinition definition) {
        List<LootEntry> valid = new ArrayList<>();

        for (LootEntry entry : definition.entries()) {
            if (isValid(entry)) {
                valid.add(entry);
                continue;
            }

            logger.warning("[AirSupport] Supply drop '" + definition.id() + "' references unknown item '" + entry.itemId() + "'; entry ignored.");
        }

        if (valid.isEmpty()) {
            logger.severe("[AirSupport] Supply drop '" + definition.id() + "' has no valid loot entries.");
            return 0;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        int rolls = random.nextInt(definition.minRolls(), definition.maxRolls() + 1);
        int stacks = 0;

        for (int roll = 0; roll < rolls; roll++) {
            LootEntry entry = valid.get(random.nextInt(valid.size()));
            int amount = random.nextInt(entry.minAmount(), entry.maxAmount() + 1);

            int placed = addStacks(inventory, entry, amount);

            if (placed < 0) {
                logger.warning("[AirSupport] Supply drop '" + definition.id() + "' container is full; remaining rolls skipped.");
                break;
            }

            stacks += placed;
        }

        return stacks;
    }

    private boolean isValid(LootEntry entry) {
        try {
            return itemResolver.exists(entry.itemId());
        } catch (RuntimeException exception) {
            return false;
        }
    }

    /** @return stacks placed, or -1 when the inventory had no room for part of the amount. */
    private int addStacks(Inventory inventory, LootEntry entry, int amount) {
        ItemStack prototype;

        try {
            prototype = itemResolver.create(entry.itemId(), 1);
        } catch (RuntimeException exception) {
            logger.log(Level.WARNING, "[AirSupport] Could not create loot item '" + entry.itemId() + "'; entry skipped for this roll.", exception);
            return 0;
        }

        int maxStack = Math.max(1, prototype.getMaxStackSize());
        int remaining = amount;
        int placed = 0;

        while (remaining > 0) {
            int size = Math.min(remaining, maxStack);
            ItemStack stack = prototype.clone();
            stack.setAmount(size);

            Map<Integer, ItemStack> leftovers = inventory.addItem(stack);

            if (!leftovers.isEmpty()) return -1;

            remaining -= size;
            placed++;
        }

        return placed;
    }
}
