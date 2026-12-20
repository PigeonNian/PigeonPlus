package dev.anvilcraft.pigeonplus.mixin.client;

import dev.anvilcraft.lib.v2.cube.client.CubeHighlightEvents;
import dev.anvilcraft.pigeonplus.client.AddonCubeSelection;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 同一帧已提交整机轮廓时，避免再叠加 AnvilLib 的单格描边。 */
@Mixin(CubeHighlightEvents.class)
public class CubeHighlightEventsMixin {
    @Inject(method = "highlight", at = @At("HEAD"), cancellable = true)
    private static void pigeonplus$skipSubmittedOutline(ExtractBlockOutlineRenderStateEvent event, CallbackInfo ci) {
        if (event.getBlockPos().equals(event.getLevelRenderState().getRenderData(AddonCubeSelection.SUBMITTED_OUTLINE))) {
            ci.cancel();
        }
    }
}
