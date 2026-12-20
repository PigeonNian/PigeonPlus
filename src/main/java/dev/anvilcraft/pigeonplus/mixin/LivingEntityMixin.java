package dev.anvilcraft.pigeonplus.mixin;

import dev.anvilcraft.pigeonplus.util.StasisTimeFreezeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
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
