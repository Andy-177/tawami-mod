package me.mzy.tawami.simulation.physics;

/**
 * Collision level-of-detail for one vehicle.
 *
 * <ul>
 *     <li>{@link #FULL}: every triangle meshlet, full narrow phase.</li>
 *     <li>{@link #REDUCED}: reduced triangle-mesh precision.</li>
 *     <li>{@link #STATIC_PROXY}: a single simplified static proxy; cheap to hit.</li>
 *     <li>{@link #FROZEN}: no collision computation at all.</li>
 * </ul>
 */
public enum CollisionLod {
    FULL,
    REDUCED,
    STATIC_PROXY,
    FROZEN
}
