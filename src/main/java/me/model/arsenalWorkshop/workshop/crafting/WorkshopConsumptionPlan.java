package me.model.arsenalWorkshop.workshop.crafting;

import java.util.Map;
import java.util.Objects;

public final class WorkshopConsumptionPlan {

    private final Map<Integer, Integer> slotRemovals;

    public WorkshopConsumptionPlan(Map<Integer, Integer> slotRemovals) {
        this.slotRemovals = Map.copyOf(Objects.requireNonNull(slotRemovals, "slotRemovals"));
    }

    public Map<Integer, Integer> getSlotRemovals() {
        return slotRemovals;
    }

    public boolean isEmpty() {
        return slotRemovals.isEmpty();
    }
}