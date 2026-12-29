package me.mzy.tawami.simulation.physics;

/**
 * Policy mapping vehicle state (sleep, activity, distance, occupancy) to a
 * {@link CollisionLod}.
 */
public final class CollisionLodPolicy {
    /** Meshlets per candidate task under full precision. */
    public static final int FULL_MESHLETS_PER_TASK = 16;
    /** Meshlets per candidate task under reduced precision. */
    public static final int REDUCED_MESHLETS_PER_TASK = 4;
    /** Static proxies skip meshlet iteration entirely. */
    public static final int STATIC_PROXY_MESHLETS_PER_TASK = 0;

    private CollisionLodPolicy() {
    }

    /**
     * Choose the collision LOD for one vehicle this substep.
     *
     * @param vehicle the vehicle
     * @param sleepState current sleep state
     * @param playerDriven whether the player is driving this vehicle
     * @param activity activity factor in {@code 0..1}
     * @param distant whether the vehicle is outside the player's view/cull range
     * @return the collision LOD
     */
    public static CollisionLod lodFor(SoftBodyVehicle vehicle,
                                      PhysicsSleepPolicy.SleepState sleepState,
                                      boolean playerDriven,
                                      float activity,
                                      boolean distant) {
        if (sleepState == PhysicsSleepPolicy.SleepState.FROZEN) {
            return CollisionLod.FROZEN;
        }
        if (sleepState == PhysicsSleepPolicy.SleepState.SLEEPING) {
            return CollisionLod.STATIC_PROXY;
        }
        if (!playerDriven && distant) {
            return CollisionLod.REDUCED;
        }
        if (!playerDriven && activity < 0.25f) {
            return CollisionLod.REDUCED;
        }
        return CollisionLod.FULL;
    }

    public static int meshletsPerTask(CollisionLod lod) {
        return switch (lod) {
            case FULL -> FULL_MESHLETS_PER_TASK;
            case REDUCED -> REDUCED_MESHLETS_PER_TASK;
            case STATIC_PROXY, FROZEN -> STATIC_PROXY_MESHLETS_PER_TASK;
        };
    }

    /** How many meshlet slots to skip between processed meshlets (1 = every meshlet). */
    public static int meshletStride(CollisionLod lod) {
        return switch (lod) {
            case FULL -> 1;
            case REDUCED -> 2;
            case STATIC_PROXY -> 4;
            case FROZEN -> 1;
        };
    }
}
