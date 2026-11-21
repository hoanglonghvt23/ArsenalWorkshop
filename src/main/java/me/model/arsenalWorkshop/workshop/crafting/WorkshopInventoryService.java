package me.model.arsenalWorkshop.workshop.crafting;

import me.model.arsenalWorkshop.item.ItemResolver;
import me.model.arsenalWorkshop.workshop.data.WorkshopIngredient;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public final class WorkshopInventoryService {

    private final ItemResolver itemResolver;

    public WorkshopInventoryService(ItemResolver itemResolver) {
        this.itemResolver = Objects.requireNonNull(itemResolver, "itemResolver");
    }

    public Optional<WorkshopConsumptionPlan> createConsumptionPlan(Player player, List<WorkshopIngredient> ingredients) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(ingredients, "ingredients");
        requireMainThread();

        Map<String, Integer> requiredItems = aggregateIngredients(ingredients);
        ItemStack[] contents = player.getInventory().getStorageContents();
        Map<Integer, Integer> removals = new HashMap<>();

        for (Map.Entry<String, Integer> requirement : requiredItems.entrySet()) {
            String itemId = requirement.getKey();
            int remaining = requirement.getValue();

            for (int slot = 0; slot < contents.length && remaining > 0; slot++) {
                ItemStack stack = contents[slot];

                if (stack == null || stack.getType().isAir()) continue;
                if (!itemResolver.matches(stack, itemId)) continue;

                int alreadyReserved = removals.getOrDefault(slot, 0);
                int available = stack.getAmount() - alreadyReserved;

                if (available <= 0) continue;

                int take = Math.min(available, remaining);

                removals.merge(slot, take, Integer::sum);
                remaining -= take;
            }

            if (remaining > 0) return Optional.empty();
        }

        return Optional.of(new WorkshopConsumptionPlan(removals));
    }

    public boolean canFitOutput(Player player, WorkshopConsumptionPlan plan, ItemStack output) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plan, "plan");
        Objects.requireNonNull(output, "output");
        requireMainThread();

        ItemStack[] simulatedContents = cloneContents(player.getInventory().getStorageContents());

        applyPlanToContents(simulatedContents, plan);

        Inventory simulatedInventory = Bukkit.createInventory(null, simulatedContents.length);
        simulatedInventory.setContents(simulatedContents);

        Map<Integer, ItemStack> leftovers = simulatedInventory.addItem(output.clone());

        return leftovers.isEmpty();
    }

    public boolean commit(Player player, WorkshopConsumptionPlan plan, ItemStack output) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plan, "plan");
        Objects.requireNonNull(output, "output");
        requireMainThread();

        ItemStack[] originalContents = cloneContents(player.getInventory().getStorageContents());
        ItemStack[] updatedContents = cloneContents(originalContents);

        applyPlanToContents(updatedContents, plan);

        player.getInventory().setStorageContents(updatedContents);

        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(output.clone());

        if (leftovers.isEmpty()) return true;

        player.getInventory().setStorageContents(originalContents);

        return false;
    }

    private Map<String, Integer> aggregateIngredients(List<WorkshopIngredient> ingredients) {
        Map<String, Integer> result = new LinkedHashMap<>();

        for (WorkshopIngredient ingredient : ingredients) {
            result.merge(ingredient.itemId(), ingredient.amount(), Integer::sum);
        }

        return result;
    }

    private void applyPlanToContents(ItemStack[] contents, WorkshopConsumptionPlan plan) {
        for (Map.Entry<Integer, Integer> removal : plan.getSlotRemovals().entrySet()) {
            int slot = removal.getKey();
            int amount = removal.getValue();

            ItemStack stack = contents[slot];

            if (stack == null) throw new IllegalStateException("Inventory changed while applying workshop consumption plan.");

            int newAmount = stack.getAmount() - amount;

            if (newAmount < 0) throw new IllegalStateException("Workshop consumption plan attempted to remove too many items.");

            if (newAmount == 0) {
                contents[slot] = null;
                continue;
            }

            stack.setAmount(newAmount);
        }
    }

    private ItemStack[] cloneContents(ItemStack[] contents) {
        ItemStack[] cloned = new ItemStack[contents.length];

        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            cloned[i] = item == null ? null : item.clone();
        }

        return cloned;
    }

    private void requireMainThread() {
        if (!Bukkit.isPrimaryThread()) throw new IllegalStateException("Workshop inventory operations must run on the server main thread.");
    }
}