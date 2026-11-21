package me.model.arsenalWorkshop.weapon.data;

public final class PenetrationResult {

    public enum Status {
        NO_BLOCK,
        STOPPED,
        PENETRATED
    }

    private final Status status;
    private final ShotResult nextShot;
    private final int blocksPenetrated;

    private PenetrationResult(Status status, ShotResult nextShot, int blocksPenetrated) {
        this.status = status;
        this.nextShot = nextShot;
        this.blocksPenetrated = blocksPenetrated;
    }

    public static PenetrationResult noBlock(int blocksPenetrated) {
        return new PenetrationResult(Status.NO_BLOCK, null, blocksPenetrated);
    }

    public static PenetrationResult stopped(int blocksPenetrated) {
        return new PenetrationResult(Status.STOPPED, null, blocksPenetrated);
    }

    public static PenetrationResult penetrated(ShotResult nextShot, int blocksPenetrated) {
        return new PenetrationResult(Status.PENETRATED, nextShot, blocksPenetrated);
    }

    public Status getStatus() {
        return status;
    }

    public ShotResult getNextShot() {
        return nextShot;
    }

    public int getBlocksPenetrated() {
        return blocksPenetrated;
    }
}