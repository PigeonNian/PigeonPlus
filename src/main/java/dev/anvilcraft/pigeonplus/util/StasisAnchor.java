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
            Vec3.STREAM_CODEC.encode(buffer, anchor.position);
            buffer.writeFloat(anchor.yaw);
            buffer.writeFloat(anchor.pitch);
        }

        @Override
        public StasisAnchor read(IAttachmentHolder holder, RegistryFriendlyByteBuf buffer, @Nullable StasisAnchor previous) {
            var anchor = new StasisAnchor(buffer.readBlockPos(), Vec3.STREAM_CODEC.decode(buffer), buffer.readFloat(), buffer.readFloat());
            anchor.holdClient((Entity) holder);
            return anchor;
        }
    };

    static StasisAnchor capture(Entity entity, BlockPos beacon) {
        return new StasisAnchor(beacon.immutable(), entity.position(), entity.getYRot(), entity.getXRot());
    }

    void holdClient(Entity entity) {
        // 清除锁定前尚未走完的网络插值，避免解锁时向旧目标移动。
        entity.getInterpolation().cancel();
        if (entity instanceof LivingEntity living) {
            living.hurtTime = 0;
            living.hurtDuration = 0;
            living.walkAnimation.stop();
        }
        hold(entity);
    }

    void hold(Entity entity) {
        // 同时重置渲染使用的上一刻坐标，避免冻结期间出现位移。
        entity.snapTo(position, yaw, pitch);
        entity.setDeltaMovement(Vec3.ZERO);
        entity.fallDistance = 0;
    }
}
