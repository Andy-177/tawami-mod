package me.mzy.tawami.simulation.physics;

/**
 * Compute budget allocation across vehicles.
 *
 * <p>Large calculations are prioritized for the vehicle the player is driving.
 * For every other vehicle the share grows with its activity amplitude: a still
 * or slowly moving vehicle receives the minimum floor, while a vehicle that is
 * deforming or colliding receives progressively more.
 *
 * <p>When a collision just occurs, a large burst of narrow-phase work appears;
 * the contact budget applies a "less then more" schedule: resolve an
 * approximate subset first to relieve pressure, then gradually raise the budget
 * so subsequent substeps become more precise.
 */
public final class ComputeAllocationPolicy {
    /** Floor allocation so a slow non-player vehicle still receives some compute. */
    private static final float MIN_ALLOCATION = 0.10f;
    /** Initial share of the contact budget when a collision burst begins. */
    private static final float CONTACT_BUDGET_FLOOR = 0.25f;
    /** Substeps over which the contact budget ramps back to full after a burst. */
    private static final int CONTACT_BUDGET_RAMP_SUBSTEPS = 8;

    private ComputeAllocationPolicy() {
    }

    /**
     * Compute share for one vehicle in {@code 0..1}. The player-driven vehicle
     * receives the full share. Other vehicles are scaled by activity amplitude
     * squared, so the smaller the motion/deformation the smaller the share;
     * static-proxy and frozen vehicles stay at the floor.
     *
     * @param playerDriven whether the player drives this vehicle
     * @param activity activity amplitude in {@code 0..1} (motion + deformation)
     * @param lod this vehicle's collision level of detail
     * @return allocation share clamped to {@code [MIN_ALLOCATION, 1]}
     */
    public static float allocationFor(boolean playerDriven, float activity, CollisionLod lod) {
        if (playerDriven) {
            return 1.0f;
        }
        if (lod == CollisionLod.FROZEN || lod == CollisionLod.STATIC_PROXY) {
            return MIN_ALLOCATION;
        }
        // Square the amplitude so gentle motion is penalised more heavily than
        // brisk motion; a still undeforming vehicle trends to the floor.
        float share = activity * activity;
        return Math.max(MIN_ALLOCATION, share);
    }

    /**
     * Contact-resolution budget for one vehicle this substep under the
     * "less then more" schedule.
     *
     * @param baseBudget the configured contact budget per vehicle
     * @param allocation this vehicle's compute share from {@link #allocationFor}
     * @param collisionStreak consecutive substeps this vehicle has had contacts;
     *        {@code 0} means no contact this substep and the budget resets
     * @return the number of contacts this vehicle may resolve this substep
     */
    public static int contactBudget(int baseBudget, float allocation, int collisionStreak) {
        if (collisionStreak <= 0) {
            return baseBudget;
        }
        float ramp = Math.min(1.0f, (float) collisionStreak / CONTACT_BUDGET_RAMP_SUBSTEPS);
        float share = CONTACT_BUDGET_FLOOR + (1.0f - CONTACT_BUDGET_FLOOR) * ramp;
        return Math.max(1, (int) Math.floor(baseBudget * allocation * share));
    }
}
