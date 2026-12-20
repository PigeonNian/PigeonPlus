package dev.anvilcraft.pigeonplus.init;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

public final class AddonDamageTypes {
    public static final ResourceKey<DamageType> NOZZLE_EXHAUST = ResourceKey.create(
        Registries.DAMAGE_TYPE,
        AnvilCraftPigeonPlus.of("nozzle_exhaust")
    );

    /**
     * 火箭重拳直接命中造成的伤害。
     */
    public static final ResourceKey<DamageType> ROCKET_PUNCH = ResourceKey.create(
        Registries.DAMAGE_TYPE,
        AnvilCraftPigeonPlus.of("rocket_punch")
    );

    /**
     * 被火箭重拳击飞的敌人撞上墙壁时的额外伤害。
     */
    public static final ResourceKey<DamageType> ROCKET_PUNCH_WALL_SLAM = ResourceKey.create(
        Registries.DAMAGE_TYPE,
        AnvilCraftPigeonPlus.of("rocket_punch_wall_slam")
    );

    /**
     * 上勾拳造成的伤害。
     */
    public static final ResourceKey<DamageType> UPPERCUT = ResourceKey.create(
        Registries.DAMAGE_TYPE,
        AnvilCraftPigeonPlus.of("uppercut")
    );

    /**
     * 裂地重拳砸地造成的伤害。
     */
    public static final ResourceKey<DamageType> SEISMIC_SLAM = ResourceKey.create(
        Registries.DAMAGE_TYPE,
        AnvilCraftPigeonPlus.of("seismic_slam")
    );

    /**
     * 大型烟花在空中爆炸时，坐在火箭上的玩家死亡。
     *
     * <p>即「逃逸塔没能启动」——玩家本应被逃逸塔带走，却跟着火箭一起炸了。
     */
    public static final ResourceKey<DamageType> ESCAPE_TOWER_FAILURE = ResourceKey.create(
        Registries.DAMAGE_TYPE,
        AnvilCraftPigeonPlus.of("escape_tower_failure")
    );

    private AddonDamageTypes() {
    }

    public static DamageSource nozzleExhaust(Level level) {
        return level.damageSources().source(NOZZLE_EXHAUST);
    }

    public static DamageSource rocketPunch(Level level, @Nullable Entity attacker) {
        return level.damageSources().source(ROCKET_PUNCH, attacker);
    }

    public static DamageSource rocketPunchWallSlam(Level level, @Nullable Entity attacker) {
        return level.damageSources().source(ROCKET_PUNCH_WALL_SLAM, attacker);
    }

    public static DamageSource uppercut(Level level, @Nullable Entity attacker) {
        return level.damageSources().source(UPPERCUT, attacker);
    }

    public static DamageSource seismicSlam(Level level, @Nullable Entity attacker) {
        return level.damageSources().source(SEISMIC_SLAM, attacker);
    }

    public static DamageSource escapeTowerFailure(Level level, @Nullable Entity rocket) {
        return level.damageSources().source(ESCAPE_TOWER_FAILURE, rocket);
    }
}
