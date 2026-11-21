package me.model.arsenalWorkshop.weapon.data;

public final class PenetrationContext {

    private final double maxWall;
    private double wallPenetrated;

    public PenetrationContext(double maxWall) {
        this.maxWall = Math.max(0.0, maxWall);
    }

    public double getMaxWall() {
        return maxWall;
    }

    public double getWallPenetrated() {
        return wallPenetrated;
    }

    public double getRemainingWall() {
        return Math.max(0.0, maxWall - wallPenetrated);
    }

    public boolean canPenetrate() {
        return wallPenetrated < maxWall;
    }

    public void addWall(double amount) {
        if (amount <= 0.0) {
            return;
        }

        wallPenetrated += amount;
    }
}