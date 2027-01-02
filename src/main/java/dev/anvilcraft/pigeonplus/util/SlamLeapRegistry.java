package dev.anvilcraft.pigeonplus.util;

import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class SlamLeapRegistry {
    private static final Map<UUID, Leap> LEAPS = new HashMap<>();

    private SlamLeapRegistry() {
    }

    /**
     * 一次前跃的初速。
     *
     * @param direction 水平单位方向
     * @param speed     水平速度（格/tick）
     * @param upSpeed   垂直初速（格/tick）
     * @param ticksLeft 还需手动接管的 tick 数（用完后交还原版物理）
     */
    public record Leap(Vec3 direction, double speed, double upSpeed, int ticksLeft) {
    }

    public static void start(UUID uuid, Vec3 direction, double speed, double upSpeed, int ticks) {
        LEAPS.put(uuid, new Leap(direction, speed, upSpeed, ticks));
    }

    public static @Nullable Leap get(UUID uuid) {
        return LEAPS.get(uuid);
    }

    public static boolean isLeaping(UUID uuid) {
        return LEAPS.containsKey(uuid);
    }

    public static void stop(UUID uuid) {
        LEAPS.remove(uuid);
    }

    /**
     * 递减剩余接管 tick，归零即移除（此后由原版物理接续）。
     */
    public static void tick(UUID uuid) {
        Leap leap = LEAPS.get(uuid);
        if (leap == null) {
            return;
        }
        if (leap.ticksLeft() <= 1) {
            LEAPS.remove(uuid);
        } else {
            LEAPS.put(uuid, new Leap(leap.direction(), leap.speed(), leap.upSpeed(), leap.ticksLeft() - 1));
        }
    }

    /**
     * 该 tick 的位移量（恒定，不受摩擦影响）。
     */
    public static Vec3 leapVelocity(Leap leap) {
        return new Vec3(
            leap.direction().x * leap.speed(),
            leap.upSpeed(),
            leap.direction().z * leap.speed()
        );
    }
}
