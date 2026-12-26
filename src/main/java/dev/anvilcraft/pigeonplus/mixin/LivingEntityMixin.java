package dev.anvilcraft.pigeonplus.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.anvilcraft.pigeonplus.block.entity.AirIntakeBlockEntity;
import dev.anvilcraft.pigeonplus.util.StasisTimeFreezeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    // 原版以同一份列表判定拥挤伤害和实体推挤，必须在两者之前过滤。
    @ModifyExpressionValue(
        method = "pushEntities",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getPushableEntities("
            + "Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;")
    )
    private List<Entity> pigeonplus$filterIntakeNeighbors(List<Entity> neighbors) {
        AirIntakeBlockEntity.excludePulledNeighbors((LivingEntity) (Object) this, neighbors);
        return neighbors;
    }

    @Inject(method = "hurtServer", at = @At("HEAD"))
    private void pigeonplus$clearStasisInvulnerableTimeBeforeHurt(
        ServerLevel level,
        DamageSource source,
        float amount,
        CallbackInfoReturnable<Boolean> cir
    ) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (StasisTimeFreezeManager.isFrozen(entity)) {
            entity.setInvulnerableTime(0);
        }
    }

    @Inject(method = "hurtServer", at = @At("RETURN"))
    private void pigeonplus$clearStasisInvulnerableTimeAfterHurt(
        ServerLevel level,
        DamageSource source,
        float amount,
        CallbackInfoReturnable<Boolean> cir
    ) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (StasisTimeFreezeManager.isFrozen(entity)) {
            entity.setInvulnerableTime(0);
        }
    }
}
