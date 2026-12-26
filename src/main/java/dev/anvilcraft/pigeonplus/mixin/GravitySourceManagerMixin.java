package dev.anvilcraft.pigeonplus.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.anvilcraft.pigeonplus.block.entity.IntakeSight;
import dev.dubhe.anvilcraft.util.GravityManager.GravitySource;
import dev.dubhe.anvilcraft.util.GravityManager.GravitySourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 在引力相加前过滤进气口，避免墙体影响同一位置的其他引力源。 */
@Mixin(GravitySourceManager.class)
public abstract class GravitySourceManagerMixin {
    private static final String SAMPLE = "Ldev/dubhe/anvilcraft/util/GravityManager$GravitySourceManager;calculateGravityVector("
        + "Ldev/dubhe/anvilcraft/util/GravityManager$GravitySource;Lnet/minecraft/world/phys/Vec3;D)Lnet/minecraft/world/phys/Vec3;";

    @WrapOperation(
        method = {
            "calculateGravityVector(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/Vec3;DZ)Lnet/minecraft/world/phys/Vec3;",
            "calculateOrbitalGravity"
        },
        at = @At(value = "INVOKE", target = SAMPLE)
    )
    private static Vec3 pigeonplus$checkIntake(
        GravitySource source, Vec3 position, double gravity, Operation<Vec3> original, @Local(argsOnly = true) Level level
    ) {
        Vec3 force = original.call(source, position, gravity);
        return !force.equals(Vec3.ZERO) && IntakeSight.blocked(level, source, position) ? Vec3.ZERO : force;
    }

    @WrapOperation(method = "calculateSweptGravity", at = @At(value = "INVOKE", target = SAMPLE))
    private static Vec3 pigeonplus$checkSweptIntake(
        GravitySource source, Vec3 position, double gravity, Operation<Vec3> original, @Local(argsOnly = true) Entity entity
    ) {
        return IntakeSight.blocked(entity.level(), source, position) ? Vec3.ZERO : original.call(source, position, gravity);
    }
}
