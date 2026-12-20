package dev.anvilcraft.pigeonplus.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.anvilcraft.pigeonplus.client.renderer.GasContainerRenderUtil;
import dev.anvilcraft.pigeonplus.util.BlenderStirring;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.client.renderer.FluidRenderLayers.Layer;
import dev.dubhe.anvilcraft.client.renderer.blockentity.LargeCauldronBlockEntityRenderer;
import dev.dubhe.anvilcraft.client.renderer.blockentity.state.LargeCauldronRenderState.ItemRenderState;
import dev.dubhe.anvilcraft.client.renderer.blockentity.state.LargeCauldronRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(LargeCauldronBlockEntityRenderer.class)
public class LargeCauldronBlockEntityRendererMixin {
    @Inject(method = "extractRenderState(Ldev/dubhe/anvilcraft/block/entity/LargeCauldronBlockEntity;"
        + "Ldev/dubhe/anvilcraft/client/renderer/blockentity/state/LargeCauldronRenderState;FLnet/minecraft/world/phys/Vec3;"
        + "Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At("TAIL"))
    private void pigeonplus$stirItems(LargeCauldronBlockEntity tank, LargeCauldronRenderState state, float partialTick,
                                      Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking, CallbackInfo ci) {
        var level = tank.getLevel();
        if (level == null || state.getItems().isEmpty() || !BlenderStirring.isStirringBelowLargeCauldron(level, tank.getBlockPos())) {
            return;
        }
        float base = BlenderStirring.angle(level, partialTick);
        var items = state.getItems();
        for (int i = 0; i < items.size(); i++) {
            var item = items.get(i);
            float dx = item.x() - 0.5f;
            float dz = item.z() - 0.5f;
            double angle = BlenderStirring.angleAt(base, Math.hypot(dx, dz));
            double theta = Math.toRadians(angle);
            double cos = Math.cos(theta);
            double sin = Math.sin(theta);
            items.set(i, new ItemRenderState(item.item(), (float) (0.5 + dx * cos + dz * sin), item.y(),
                (float) (0.5 - dx * sin + dz * cos), item.rotation() + (float) angle));
        }
    }

    @ModifyExpressionValue(method = "extractRenderState(Ldev/dubhe/anvilcraft/block/entity/LargeCauldronBlockEntity;"
        + "Ldev/dubhe/anvilcraft/client/renderer/blockentity/state/LargeCauldronRenderState;FLnet/minecraft/world/phys/Vec3;"
        + "Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At(value = "INVOKE",
        target = "Ldev/dubhe/anvilcraft/client/renderer/FluidRenderLayers;create(Ljava/util/List;J)Ljava/util/List;"))
    private List<Layer> pigeonplus$mixGases(List<Layer> layers) {
        return GasContainerRenderUtil.mixGases(layers);
    }
}
