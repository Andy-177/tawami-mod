package me.mzy.tawami.minecraft.client.minecraft;

import java.util.List;
import me.mzy.tawami.minecraft.client.ClientVehicleManager;
import me.mzy.tawami.minecraft.client.TawamiClient;
import me.mzy.tawami.simulation.physics.*;
import me.mzy.tawami.assets.jbeam.*;
import me.mzy.tawami.minecraft.client.physics.*;
import me.mzy.tawami.minecraft.network.VehicleSyncPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Minecraft state is captured/published only at the caller-thread step barrier. */
public final class MinecraftPhysicsHost implements PhysicsStepHost {
    private final MinecraftVoxelSampler sampler = new MinecraftVoxelSampler();
    private final BlockPos.Mutable blockPos = new BlockPos.Mutable();
    private final float[] riderAnchor = new float[3];

    /** Set once the {@link PhysicsWorld} exists; used to nominate the player-driven vehicle. */
    private PhysicsWorld world;

    public void setWorld(PhysicsWorld world) {
        this.world = world;
    }

    @Override public void capture(List<SoftBodyVehicle> vehicles, VoxelSnapshot terrain, double dt) {
        var mc = MinecraftClient.getInstance();
        var world_ = mc.world;
        PlayerEntity player = mc.player;
        SoftBodyVehicle playerVehicle = null;
        if (player != null) {
            for (SoftBodyVehicle vehicle : vehicles) {
                var entity = ClientVehicleManager.entityFor(vehicle);
                if (entity != null && !entity.isRemoved() && entity.hasPassenger(player)) {
                    playerVehicle = vehicle;
                    break;
                }
            }
        }
        if (world != null) {
            world.setPlayerDrivenVehicle(playerVehicle);
        }

        for (SoftBodyVehicle vehicle : vehicles) {
            var entity = ClientVehicleManager.entityFor(vehicle);
            if (entity == null || entity.isRemoved()) continue;
            vehicle.setWorldOrigin(entity.getX(), entity.getY(), entity.getZ());

            // 视线感知：不在玩家前方视线内的车更快进入休眠，节省后台物理开销。
            boolean visible = false;
            if (player != null) {
                if (entity.hasPassenger(player)) {
                    visible = true;
                } else {
                    double dx = entity.getX() - player.getX();
                    double dy = entity.getY() - player.getY();
                    double dz = entity.getZ() - player.getZ();
                    double distSq = dx * dx + dy * dy + dz * dz;
                    if (distSq > 0.0 && distSq < 16384.0) { // 128 m 范围内
                        double dist = Math.sqrt(distSq);
                        float yaw = player.getYaw();
                        float pitch = player.getPitch();
                        double lookX = -Math.sin(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch));
                        double lookY = -Math.sin(Math.toRadians(pitch));
                        double lookZ = Math.cos(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch));
                        double dot = (lookX * dx + lookY * dy + lookZ * dz) / dist;
                        visible = dot > 0.25; // 约 75° 视锥
                    }
                }
            }
            vehicle.visibleToPlayer = visible;

            sampler.capture(world_, vehicle, terrain, blockPos, dt);
        }
    }

    @Override public void publish(List<SoftBodyVehicle> vehicles) {
        for (SoftBodyVehicle vehicle : vehicles) {
            var entity = ClientVehicleManager.entityFor(vehicle);
            if (entity == null || entity.isRemoved()) continue;
            vehicle.nodes.writeRenderBuffer();
            entity.setVelocity(0, 0, 0);
            entity.setPos(vehicle.entityX + vehicle.localOriginShift[0],
                    vehicle.entityY + vehicle.localOriginShift[1],
                    vehicle.entityZ + vehicle.localOriginShift[2]);
            boolean isEye = vehicle.resolveRiderAnchor(riderAnchor);
            entity.setRiderAnchor(riderAnchor[0], riderAnchor[1], riderAnchor[2], isEye);
            if (ClientPlayNetworking.canSend(VehicleSyncPayload.ID)) {
                ClientPlayNetworking.send(new VehicleSyncPayload(entity.getId(),
                        entity.getX(), entity.getY(), entity.getZ(), entity.getYaw(),
                        new VehicleSyncPayload.RiderAnchor(riderAnchor[0], riderAnchor[1], riderAnchor[2], isEye)));
            }
        }
    }
}
