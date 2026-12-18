package dev.anvilcraft.pigeonplus.util;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** 客户端预测和服务端结算必须使用相同的目标排除条件。 */
public final class PunchTargeting {
    private PunchTargeting() {
    }

    static Vec3 horizontal(Vec3 look) {
        Vec3 forward = new Vec3(look.x, 0, look.z);
        if (forward.lengthSqr() < 1E-6) {
            return new Vec3(0, 0, 1);
        }
        return forward.normalize();
    }

    public static boolean canHit(Player player, LivingEntity target) {
        return target != player && target.isAlive() && !target.isSpectator()
            && (!(target instanceof Player other) || player.canHarmPlayer(other))
            && !player.isPassengerOfSameVehicle(target);
    }
}
