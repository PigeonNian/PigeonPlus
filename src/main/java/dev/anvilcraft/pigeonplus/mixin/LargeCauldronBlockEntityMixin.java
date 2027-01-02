package dev.anvilcraft.pigeonplus.mixin;

import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil;
import dev.anvilcraft.pigeonplus.util.PotionParticleUtil;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LargeCauldronBlockEntity.class)
public class LargeCauldronBlockEntityMixin {
    @Inject(method = "serverTick", at = @At("TAIL"))
    private static void pigeonplus$emitPropellantParticles(
        Level level,
        BlockPos pos,
        BlockState state,
        LargeCauldronBlockEntity entity,
        CallbackInfo ci
    ) {
        if (level instanceof ServerLevel serverLevel && entity.isMainPart()) {
            if (entity.isIgnited()) {
                NozzleExhaustUtil.JetPropellant propellant = NozzleExhaustUtil.getAvailableJetPropellant(entity);
                if (propellant != null) {
                    NozzleExhaustUtil.spawnPropellantParticles(serverLevel, pos, propellant);
                }
            }
        }
    }

    @Inject(method = "serverTick", at = @At("TAIL"))
    private static void pigeonplus$emitPotionParticles(
        Level level,
        BlockPos pos,
        BlockState state,
        LargeCauldronBlockEntity entity,
        CallbackInfo ci
    ) {
        if (entity.isMainPart()) {
            PotionParticleUtil.emitLargeCauldronParticles(level, pos, entity.getFluids());
        }
    }

    @Inject(method = "tryIgnite", at = @At("RETURN"), cancellable = true)
    private void pigeonplus$igniteMixedPropellant(boolean simulate, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            return;
        }
        LargeCauldronBlockEntity main = ((LargeCauldronBlockEntity) (Object) this).getMainPart();
        if (main.isIgnited() || !NozzleExhaustUtil.hasAnyPropellant(main)) {
            return;
        }
        // 推进剂按整锅配方匹配，不需要像单层可燃流体那样调整层序。
        if (!simulate) {
            main.setIgnited(true);
        }
        cir.setReturnValue(true);
    }

    @Inject(method = "canIgniteTopFluid", at = @At("RETURN"), cancellable = true)
    private void pigeonplus$allowMixedPropellantIgnition(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()
            && NozzleExhaustUtil.hasAnyPropellant((LargeCauldronBlockEntity) (Object) this)) {
            cir.setReturnValue(true);
        }
    }
}
