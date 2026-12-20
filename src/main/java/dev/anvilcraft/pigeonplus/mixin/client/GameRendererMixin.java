package dev.anvilcraft.pigeonplus.mixin.client;

import dev.anvilcraft.pigeonplus.client.particle.NozzleParticleGroup;
import dev.anvilcraft.pigeonplus.client.renderer.NozzleExhaustRenderer;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    // 置顶辅助线可能清空主深度，喷管粒子与喷焰合成前仍需要世界遮挡。
    @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/LevelRenderer;render(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;"
            + "ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Z)V"),
        index = 4)
    private boolean pigeonplus$preserveParticleDepth(boolean required) {
        var renderer = (GameRenderer) (Object) this;
        return required || NozzleParticleGroup.hasVisibleParticles(renderer.gameRenderState().levelRenderState.particlesRenderState);
    }

    // 相机状态中的基础投影不含行走、受伤和传送门变换，深度还原必须使用最终上传的矩阵。
    @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)"
            + "Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"), index = 0)
    private Matrix4f pigeonplus$captureProjection(Matrix4f projection) {
        NozzleExhaustRenderer.beginFrame(projection);
        return projection;
    }
}
