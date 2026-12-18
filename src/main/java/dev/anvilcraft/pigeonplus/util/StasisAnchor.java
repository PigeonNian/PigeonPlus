package dev.anvilcraft.pigeonplus.util;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import org.jspecify.annotations.Nullable;

/** 锁定坐标随目标实体同步，晚进入追踪范围的玩家也能取得同一位置。 */
record StasisAnchor(BlockPos beacon, Vec3 position, float yaw, float pitch) {
    static final AttachmentSyncHandler<StasisAnchor> SYNC = new AttachmentSyncHandler<>() {
        @Override
        public void write(RegistryFriendlyByteBuf buffer, StasisAnchor anchor, boolean initialSync) {
            buffer.writeBlockPos(anchor.beacon);
            buffer.writeVec3(anchor.position);
            buffer.writeFloat(anchor.yaw);
            buffer.writeFloat(anchor.pitch);
        }

        @Override
        public StasisAnchor read(IAttachmentHolder holder, RegistryFriendlyByteBuf buffer, @Nullable StasisAnchor previous) {
            var anchor = new StasisAnchor(buffer.readBlockPos(), buffer.readVec3(), buffer.readFloat(), buffer.readFloat());
            anchor.holdClient((Entity) holder);
            return anchor;
        }
    };

    static StasisAnchor capture(Entity entity, BlockPos beacon) {
        return new StasisAnchor(beacon.immutable(), entity.position(), entity.getYRot(), entity.getXRot());
    }

    void holdClient(Entity entity) {
        if (entity instanceof LivingEntity living) {
            // 清除锁定前尚未走完的网络插值，避免解锁时向旧目标移动。
            living.lerpTo(position.x, position.y, position.z, yaw, pitch, 0);
            living.hurtTime = 0;
            living.hurtDuration = 0;
            living.walkAnimation.setSpeed(0);
            living.walkDistO = living.walkDist;
        }
        hold(entity);
    }

    void hold(Entity entity) {
        // moveTo 同时重置实体渲染和锁链使用的两组上一刻坐标。
        entity.moveTo(position, yaw, pitch);
        entity.setDeltaMovement(Vec3.ZERO);
        entity.fallDistance = 0;
    }
}
