package me.mzy.tawami.simulation.physics;

/**
 * Sleep/wake policy for soft-body vehicles.
 *
 * <p>A vehicle with no motion events - no significant node motion, no driver
 * input, no contacts, no deformation - for a bounded number of substeps has
 * its physics calculation frozen. Motion (an impact, a fall, driver input, or
 * being struck by another vehicle) wakes it and calculation resumes. A
 * vehicle frozen by an unloaded chunk ({@link #FROZEN}) is owned externally
 * and never wakes from this policy.
 *
 * <p>States:
 * <ul>
 *     <li>{@link SleepState#AWAKE}: full simulation every substep.</li>
 *     <li>{@link SleepState#SLEEPING}: physics frozen; collision bounds kept
 *     static so moving vehicles can still strike it and wake it.</li>
 *     <li>{@link SleepState#FROZEN}: offline / unloaded chunk; fully suspended
 *     by the client lifecycle, not simulated here.</li>
 * </ul>
 */
public final class PhysicsSleepPolicy {
    /** Maximum squared node speed (m&sup2;/s&sup2;) below which a vehicle is still. */
    public static final float STILL_SPEED_SQ = 0.05f * 0.05f;
    /** Squared wake speed threshold, with hysteresis above the still threshold. */
    public static final float WAKE_SPEED_SQ = 0.20f * 0.20f;
    /** Squared centre-of-mass acceleration below which the vehicle is quiet. */
    public static final float QUIET_ACCEL_SQ = 0.25f * 0.25f;
    /** Substeps a vehicle must be still, contact-free and input-free before sleeping. */
    public static final int SLEEP_DELAY_SUBSTEPS = 200; // 100 ms at 2000 Hz
    /** Substeps before sleeping when the vehicle is outside the player's view. */
    public static final int OFFSCREEN_SLEEP_DELAY_SUBSTEPS = 40; // 20 ms at 2000 Hz

    public enum SleepState { AWAKE, SLEEPING, FROZEN }

    private final SoftBodyVehicle vehicle;
    private SleepState state = SleepState.AWAKE;
    private int quietSubsteps;

    public PhysicsSleepPolicy(SoftBodyVehicle vehicle) {
        this.vehicle = vehicle;
    }

    public SleepState state() {
        return state;
    }

    public boolean isAwake() {
        return state == SleepState.AWAKE;
    }

    public boolean isSleeping() {
        return state == SleepState.SLEEPING;
    }

    public boolean isFrozen() {
        return state == SleepState.FROZEN;
    }

    /**
     * Called once per substep, before integration. Returns {@code true} when
     * this vehicle should be simulated this substep. Contacts are reported
     * separately through {@link #noteContact} because they are only discovered
     * during the narrow phase of the same substep.
     *
     * @param subDt the substep delta time
     * @param hasInput whether the player is driving this vehicle this substep
     * @param deforming whether a deform/break group fired on this vehicle recently
     */
    public boolean beginSubstep(float subDt, boolean hasInput, boolean deforming) {
        if (state == SleepState.FROZEN) {
            return false;
        }

        boolean moving = vehicle.maxNodeSpeedSq > WAKE_SPEED_SQ
                || vehicle.comAccelSq > QUIET_ACCEL_SQ;

        if (state == SleepState.SLEEPING) {
            // 玩家重新看向该车立即唤醒，避免转头时车辆仍处于冻结。
            if (moving || hasInput || deforming || vehicle.visibleToPlayer) {
                wake();
                return true;
            }
            return false;
        }

        // AWAKE
        if (moving || hasInput || deforming || vehicle.visibleToPlayer) {
            quietSubsteps = 0;
            return true;
        }

        // 不在玩家视线内时更快冻结，节省后台物理开销。
        int delay = vehicle.visibleToPlayer ? SLEEP_DELAY_SUBSTEPS : OFFSCREEN_SLEEP_DELAY_SUBSTEPS;
        quietSubsteps++;
        if (quietSubsteps >= delay) {
            sleep();
            return false;
        }
        return true;
    }

    /** Record that a contact involved this vehicle this substep; wakes a sleeping vehicle. */
    public void noteContact() {
        if (state == SleepState.SLEEPING) {
            wake();
        }
    }

    /** Record that the player is driving this vehicle; wakes a sleeping vehicle. */
    public void noteInput() {
        if (state == SleepState.SLEEPING) {
            wake();
        }
    }

    public void wake() {
        if (state == SleepState.SLEEPING) {
            state = SleepState.AWAKE;
            quietSubsteps = 0;
            vehicle.collisionResetRevision++;
        }
    }

    public void sleep() {
        state = SleepState.SLEEPING;
        quietSubsteps = 0;
    }

    /** Suspended by an unloaded chunk; owned externally, never wakes here. */
    public void freeze() {
        state = SleepState.FROZEN;
        quietSubsteps = 0;
    }

    /** Restore a frozen vehicle to simulated when its chunks reload. */
    public void unfreeze() {
        if (state == SleepState.FROZEN) {
            state = SleepState.AWAKE;
            quietSubsteps = 0;
        }
    }

    public void reset() {
        state = SleepState.AWAKE;
        quietSubsteps = 0;
    }
}
