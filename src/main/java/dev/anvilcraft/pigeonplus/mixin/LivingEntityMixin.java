package dev.anvilcraft.pigeonplus.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.anvilcraft.pigeonplus.block.entity.AirIntakeBlockEntity;
import dev.anvilcraft.pigeonplus.util.StasisTimeFreezeManager;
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
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntities("
            + "Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;"
            + "Ljava/util/function/Predicate;)Ljava/util/List;")
    )
    private List<Entity> pigeonplus$filterIntakeNeighbors(List<Entity> neighbors) {
        AirIntakeBlockEntity.excludePulledNeighbors((LivingEntity) (Object) this, neighbors);
        return neighbors;
    }

    @Inject(method = "hurt", at = @At("HEAD"))
    private void pigeonplus$clearStasisInvulnerableTimeBeforeHurt(
        DamageSource source,
        float amount,
        CallbackInfoReturnable<Boolean> cir
    ) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (StasisTimeFreezeManager.isFrozen(entity)) {
            entity.invulnerableTime = 0;
        }
    }

    @Inject(method = "hurt", at = @At("RETURN"))
    private void pigeonplus$clearStasisInvulnerableTimeAfterHurt(
        DamageSource source,
        float amount,
        CallbackInfoReturnable<Boolean> cir
    ) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (StasisTimeFreezeManager.isFrozen(entity)) {
            entity.invulnerableTime = 0;
        }
    }
}
