package dev.anvilcraft.pigeonplus.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.anvilcraft.pigeonplus.fluid.GasFluid;
import dev.dubhe.anvilcraft.client.support.FluidRenderHelper;
import net.minecraft.util.ARGB;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FluidRenderHelper.class)
public class FluidRenderHelperMixin {
    @ModifyExpressionValue(method = "renderFluidBox(Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;"
        + "Lnet/neoforged/neoforge/transfer/fluid/FluidResource;FFFFFFILcom/mojang/blaze3d/vertex/VertexConsumer;"
        + "Lcom/mojang/blaze3d/vertex/PoseStack$Pose;ILjava/util/Set;ZFLnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;color(II)I"))
    private int pigeonplus$applyTankGasAlpha(int color, @Local(argsOnly = true) FluidResource fluid,
                                            @Local(argsOnly = true, ordinal = 6) float fill) {
        if (!(fluid.getFluid() instanceof GasFluid)) {
            return color;
        }
        // 气体充满容器，以透明度表示装量，少量气体也要可见。
        return ARGB.color(24 + Math.round(168 * Math.clamp(fill, 0, 1)), color);
    }
}
