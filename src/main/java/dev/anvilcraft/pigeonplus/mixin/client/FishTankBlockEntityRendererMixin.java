package dev.anvilcraft.pigeonplus.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.datafixers.util.Pair;
import com.mojang.math.Axis;
import dev.anvilcraft.pigeonplus.fluid.GasFluid;
import dev.anvilcraft.pigeonplus.util.BlenderStirring;
import dev.dubhe.anvilcraft.block.entity.FishTankBlockEntity;
import dev.dubhe.anvilcraft.client.renderer.blockentity.FishTankRenderer;
import dev.dubhe.anvilcraft.client.renderer.blockentity.state.FishTankRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.ItemClusterRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

@Mixin(FishTankRenderer.class)
public class FishTankBlockEntityRendererMixin {
    @Unique
    private final Map<FishTankRenderState, Float> pigeonplus$angles = new WeakHashMap<>();

    @Inject(method = "extractRenderState(Ldev/dubhe/anvilcraft/block/entity/FishTankBlockEntity;"
        + "Ldev/dubhe/anvilcraft/client/renderer/blockentity/state/FishTankRenderState;FLnet/minecraft/world/phys/Vec3;"
        + "Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At("RETURN"))
    private void pigeonplus$extractStirring(FishTankBlockEntity tank, FishTankRenderState state, float partialTick,
                                            Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking, CallbackInfo ci) {
        var level = tank.getLevel();
        if (level != null && !state.getStacks().isEmpty() && BlenderStirring.isStirring(level, tank.getBlockPos().below())) {
            pigeonplus$angles.put(state, BlenderStirring.angle(level, partialTick));
        } else {
            pigeonplus$angles.remove(state);
        }
    }

    @WrapOperation(method = "submit(Ldev/dubhe/anvilcraft/client/renderer/blockentity/state/FishTankRenderState;"
        + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;"
        + "Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = @At(value = "INVOKE",
        target = "Ldev/dubhe/anvilcraft/client/renderer/blockentity/FishTankRenderer;submitItemsInTank(Ljava/util/List;"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;"
            + "Lnet/minecraft/util/RandomSource;FIJI)V"))
    private void pigeonplus$stirItems(List<Pair<ItemStack, ItemClusterRenderState>> items, PoseStack pose, SubmitNodeCollector collector,
                                      RandomSource random, float fill, int light, long seed, int ticks, Operation<Void> original,
                                      @Local(argsOnly = true) FishTankRenderState state) {
        var fluid = state.getResource();
        float height = fluid != null && fluid.getFluid() instanceof GasFluid ? 0 : fill;
        Float angle = pigeonplus$angles.get(state);
        pose.pushPose();
        if (angle != null) {
            pose.translate(0.5f, 0, 0.5f);
            pose.mulPose(Axis.YP.rotationDegrees(angle));
            pose.translate(-0.5f, 0, -0.5f);
        }
        original.call(items, pose, collector, random, height, light, seed, ticks);
        pose.popPose();
    }
}
