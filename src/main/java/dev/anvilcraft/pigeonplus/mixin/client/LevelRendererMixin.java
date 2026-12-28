package dev.anvilcraft.pigeonplus.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.anvilcraft.pigeonplus.client.renderer.NozzleExhaustRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Consumer;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Shadow
    @Final
    private LevelTargetBundle targets;

    // 普通模式将玻璃和不透明地形画在同一个通道，通道关闭前不能采样其深度附件。
    @WrapOperation(method = "*", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/LevelRenderer;executeClassicTransparency("
            + "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;"
            + "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender$ImprovedFogTextures;"
            + "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;"
            + "Lcom/mojang/renderpearl/api/commands/RenderPass;Z)V"))
    private void pigeonplus$deferGlass(
        LevelRenderer renderer, ChunkSectionsToRender chunks, ChunkSectionsToRender.@Nullable ImprovedFogTextures fog,
        FeatureRenderDispatcher.PreparedFrame features, RenderPass pass, boolean waterMask, Operation<Void> original,
        @Share("classic") LocalRef<@Nullable Consumer<RenderPass>> classic
    ) {
        if (NozzleExhaustRenderer.drawBeforeGlass()) {
            classic.set(next -> original.call(renderer, chunks, fog, features, next, waterMask));
        } else {
            original.call(renderer, chunks, fog, features, pass, waterMask);
        }
    }

    @Inject(method = "*", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/LevelRenderer;executeOutline("
            + "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;)V"))
    private void pigeonplus$drawGlassAfterFlames(CallbackInfo ci, @Share("classic") LocalRef<@Nullable Consumer<RenderPass>> classic) {
        var draw = classic.get();
        if (draw == null) {
            return;
        }
        NozzleExhaustRenderer.drawClassicVolume();
        var main = targets.main.get();
        var nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
            () -> "Translucency after nozzle", RenderPassLayouts.COLOR_DEPTH,
            Objects.requireNonNull(main.getColorTextureView()), Optional.empty(),
            Objects.requireNonNull(main.getDepthTextureView()), OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("WaterMaskSampler", Objects.requireNonNull(targets.waterMask.get().getColorTextureView()), nearest);
            draw.accept(pass);
        }
    }

    // 喷焰先按不透明场景裁剪，再与光柱、玻璃一起参加透明合成。
    @Inject(method = "executeOit", at = @At("HEAD"))
    private void pigeonplus$prepareNozzleVolume(CallbackInfo ci) {
        NozzleExhaustRenderer.prepareTransparency();
    }
}
