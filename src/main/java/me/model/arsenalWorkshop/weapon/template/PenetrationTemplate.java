package me.model.arsenalWorkshop.weapon.template;

import org.bukkit.Material;

import java.util.List;

public final class PenetrationTemplate {

    private final double armor;
    private final double wall;
    private final List<Material> blocks;

    private PenetrationTemplate(Builder builder) {
        this.armor = builder.armor;
        this.wall = builder.wall;
        this.blocks = List.copyOf(builder.blocks);
    }

    public double getArmor() {
        return armor;
    }

    public double getWall() {
        return wall;
    }

    public List<Material> getBlocks() {
        return blocks;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {

        private double armor;
        private double wall;
        private List<Material> blocks = List.of();

        public Builder armor(double armor) {
            this.armor = armor;
            return this;
        }

        public Builder wall(double wall) {
            this.wall = wall;
            return this;
        }

        public Builder blocks(List<Material> blocks) {
            this.blocks = blocks == null ? List.of() : List.copyOf(blocks);
            return this;
        }

        public PenetrationTemplate build() {
            return new PenetrationTemplate(this);
        }
    }
}