package dev.anvilcraft.pigeonplus.mixin;

import dev.anvilcraft.pigeonplus.client.RocketPunchAnimState;
import dev.anvilcraft.pigeonplus.client.SeismicSlamClientState;
import dev.anvilcraft.pigeonplus.network.RocketPunchCancelPacket;
import dev.anvilcraft.pigeonplus.util.ObstructionUtil;
import dev.anvilcraft.pigeonplus.util.PunchTargeting;
import dev.anvilcraft.pigeonplus.util.RocketPunchDashRegistry;
import dev.anvilcraft.pigeonplus.util.SlamLeapRegistry;
import dev.anvilcraft.pigeonplus.util.UppercutAscentRegistry;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 在原版摩擦和重力生效前执行技能位移，避免起步速度随地面材质变化。 */
@Mixin(LivingEntity.class)
public class LivingEntityTravelMixin {
    /** 客户端预测命中用的判定半径（格），与 {@code RocketPunchManager} 保持同量级。 */
    private static final double PREDICT_HIT_RADIUS = 1.6;

    // 仅允许擦过障碍时向上翻越，正面碰撞由移动后的水平碰撞标志判定。
    private static final double CLIMB_MAX_OBSTRUCTION = 0.5;

    private static final double CLIMB_MIN_SPEED = 0.35;
    private static final double CLIMB_MAX_SPEED = 0.8;

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void pigeonplus$rocketPunchDash(Vec3 input, CallbackInfo ci) {
        // 集成服务端与客户端共用静态位移表，每刻只能由本地玩家递减一次。
        if (!((Object) this instanceof LocalPlayer player)) {
            return;
        }

        if (SeismicSlamClientState.isFlightAborting()) {
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0f;
            player.move(MoverType.SELF, new Vec3(0, -SeismicSlamClientState.abortFallSpeed(), 0));
            ci.cancel();
            return;
        }

        Vec3 flightTarget = SeismicSlamClientState.flightTarget();
        if (flightTarget != null) {
            Vec3 toTarget = flightTarget.subtract(player.position());
            double distance = toTarget.length();
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0f;
            if (distance > 1E-4) {
                // 每 tick 走固定步长，且不超过剩余距离，避免越过目标来回抖
                double step = Math.min(SeismicSlamClientState.flightMaxStep(), distance);
                player.move(MoverType.SELF, toTarget.normalize().scale(step));
            }
            ci.cancel();
            return;
        }

        // 起跳结束后恢复初速，让原版物理继续计算抛物线和空中转向。
        SlamLeapRegistry.Leap leap = SlamLeapRegistry.get(player.getUUID());
        if (leap != null) {
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0f;
            Vec3 velocity = SlamLeapRegistry.leapVelocity(leap);
            player.move(MoverType.SELF, velocity);
            SlamLeapRegistry.tick(player.getUUID());
            if (!SlamLeapRegistry.isLeaping(player.getUUID())) {
                player.setDeltaMovement(velocity);
                player.syncVelocity = true;
            }
            ci.cancel();
            return;
        }

        UppercutAscentRegistry.Ascent ascent = UppercutAscentRegistry.get(player.getUUID());
        if (ascent != null) {
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0f;
            player.move(MoverType.SELF, UppercutAscentRegistry.ascentVelocity(ascent));
            UppercutAscentRegistry.tick(player.getUUID());
            ci.cancel();
            return;
        }

        RocketPunchDashRegistry.Dash dash = RocketPunchDashRegistry.get(player.getUUID());
        if (dash == null) {
            return;
        }

        // 客户端先停下以免等待回包期间穿过目标，伤害由服务端结算。
        if (pigeonplus$hasTargetAhead(player)) {
            pigeonplus$stopOnHit(player);
            ci.cancel();
            return;
        }

        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0f;

        // 第一次翻越确定的上升速度持续到冲刺结束。
        if (!dash.climbing()) {
            double blocked = ObstructionUtil.obstructionRatio(player, dash.direction(), dash.speed());
            if (blocked > 0 && blocked < CLIMB_MAX_OBSTRUCTION) {
                double t = 1 - blocked / CLIMB_MAX_OBSTRUCTION;
                double climbSpeed = CLIMB_MIN_SPEED + (CLIMB_MAX_SPEED - CLIMB_MIN_SPEED) * t;
                RocketPunchDashRegistry.climb(player.getUUID(), climbSpeed);
                dash = RocketPunchDashRegistry.get(player.getUUID());
                if (dash == null) {
                    ci.cancel();
                    return;
                }
            }
        }

        Vec3 motion = dash.direction().scale(dash.speed());
        if (dash.climbing()) {
            motion = motion.add(0, dash.climbSpeed(), 0);
        }
        player.move(MoverType.SELF, motion);
        RocketPunchDashRegistry.tick(player.getUUID());

        // 翻越期间允许贴墙上升，普通撞墙才通知服务端提前结束冲刺。
        if (!dash.climbing() && player.horizontalCollision) {
            pigeonplus$stopOnHit(player);
            ClientPacketDistributor.sendToServer(new RocketPunchCancelPacket());
        }

        ci.cancel();
    }

    @Unique
    private static void pigeonplus$stopOnHit(Player player) {
        RocketPunchDashRegistry.stop(player.getUUID());
        player.setDeltaMovement(Vec3.ZERO);
        RocketPunchAnimState.triggerHit();
    }

    @Unique
    private boolean pigeonplus$hasTargetAhead(Player player) {
        AABB box = player.getBoundingBox().inflate(PREDICT_HIT_RADIUS);
        for (LivingEntity candidate : player.level().getEntitiesOfClass(LivingEntity.class, box)) {
            if (PunchTargeting.canHit(player, candidate)) {
                return true;
            }
        }
        return false;
    }
}
