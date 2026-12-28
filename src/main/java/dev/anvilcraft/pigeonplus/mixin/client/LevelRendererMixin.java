package dev.anvilcraft.pigeonplus.mixin.client;

import dev.anvilcraft.pigeonplus.client.renderer.NozzleExhaustRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
    // 喷焰先按不透明场景裁剪，再与光柱、玻璃一起参加透明合成。
    @Inject(method = "executeOit", at = @At("HEAD"))
    private void pigeonplus$prepareNozzleVolume(CallbackInfo ci) {
        NozzleExhaustRenderer.prepareTransparency();
    }
}
