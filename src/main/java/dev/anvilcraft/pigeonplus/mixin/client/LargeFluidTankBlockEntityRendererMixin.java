package dev.anvilcraft.pigeonplus.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.anvilcraft.pigeonplus.client.renderer.GasContainerRenderUtil;
import dev.anvilcraft.pigeonplus.client.renderer.GasTankRenderContext;
import dev.anvilcraft.pigeonplus.fluid.GasFluid;
import dev.dubhe.anvilcraft.block.entity.LargeFluidTankBlockEntity;
import dev.dubhe.anvilcraft.client.renderer.blockentity.LargeFluidTankBlockEntityRenderer;
import dev.dubhe.anvilcraft.client.support.FluidRenderHelper;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Comparator;
import java.util.List;

@Mixin(LargeFluidTankBlockEntityRenderer.class)
public class LargeFluidTankBlockEntityRendererMixin {
    private static final float TANK_W = 4 / 16f + 0.001f;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void pigeonplus$renderGasAboveLiquid(
        LargeFluidTankBlockEntity tank,
        float tickDelta,
        PoseStack ms,
        MultiBufferSource vertexConsumers,
        int light,
        int overlay,
        CallbackInfo ci
    ) {
        if (!tank.isMainPart()) {
            return;
        }
        var stored = tank.getStoredFluids();
        if (!GasContainerRenderUtil.hasGas(stored)) {
            return;
        }
        List<FluidStack> fluids = stored.stream()
            .filter(fluid -> !fluid.isEmpty())
            .sorted(Comparator
                .comparingInt(FluidStack::getAmount)
                .reversed()
                .thenComparing(fluid -> BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString()))
            .toList();

        long totalAmount = fluids.stream().mapToLong(FluidStack::getAmount).sum();
        long renderAmount = tank.isEnhanced()
            ? Math.max(totalAmount, LargeFluidTankBlockEntity.infinityThreshold())
            : LargeFluidTankBlockEntity.BASE_CAPACITY;
        GasContainerRenderUtil.renderLayeredFluidBox(
            fluids,
            renderAmount,
            TANK_W - 1f,
            TANK_W - 1f,
            TANK_W - 1f,
            2f - TANK_W,
            2f - TANK_W,
            2f - TANK_W,
            vertexConsumers,
            ms,
            light
        );
        ci.cancel();
    }

    @Inject(method = "drawFluidInTank", at = @At("HEAD"), cancellable = true)
    private static void pigeonplus$renderGasAsFullTank(
        PoseStack ps,
        MultiBufferSource mbs,
        int light,
        FluidStack fluid,
        double layerBottom,
        double layerTop,
        CallbackInfo ci
    ) {
        if (!(fluid.getFluid() instanceof GasFluid)) {
            return;
        }
        float fill = Mth.clamp((float) (layerTop - layerBottom), 0f, 1f);
        GasTankRenderContext.renderWithFill(fill, () -> FluidRenderHelper.INSTANCE.renderFluidBox(
            fluid,
            TANK_W - 1f,
            TANK_W - 1f,
            TANK_W - 1f,
            2f - TANK_W,
            2f - TANK_W,
            2f - TANK_W,
            mbs,
            ps,
            light,
            true,
            false
        ));
        ci.cancel();
    }
}
