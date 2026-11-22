package me.model.arsenalWorkshop.airsupport.data;

public enum StrikePattern {
    /** One bomb on the target. */
    SINGLE,
    /** A line of bombs dropped one after another across the target, along the direction the radio user is facing it from. */
    CARPET,
    /** Shells landing at random points inside a circle around the target over several seconds. */
    BARRAGE,
    /** One bomb that bursts in mid-air and scatters smaller bombs. */
    CLUSTER
}
