package dev.anvilcraft.pigeonplus.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.anvilcraft.pigeonplus.client.renderer.GasContainerRenderUtil;
import dev.dubhe.anvilcraft.client.renderer.FluidRenderLayers.Layer;
import dev.dubhe.anvilcraft.client.renderer.LargeFluidTankRenderUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(LargeFluidTankRenderUtil.class)
public class LargeFluidTankBlockEntityRendererMixin {
    @ModifyReturnValue(method = "worldLayers", at = @At("RETURN"))
    private static List<Layer> pigeonplus$mixGases(List<Layer> layers) {
        return GasContainerRenderUtil.mixGases(layers);
    }
}
