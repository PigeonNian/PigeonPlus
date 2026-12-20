package dev.anvilcraft.pigeonplus.client.event;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.anvilcraft.lib.v2.rendering.foundation.FeatureRendering;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.client.renderer.block.StasisBeaconBlockEntityRenderer;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = AnvilCraftPigeonPlus.MOD_ID, value = Dist.CLIENT)
public class StasisBeaconRenderEventListener {
    @SubscribeEvent
    public static void onRenderAfterLevel(RenderLevelStageEvent.AfterLevel event) {
        var storage = StasisBeaconBlockEntityRenderer.submitDeferredChains(event.getLevelRenderState().cameraRenderState.pos);
        if (storage == null) {
            return;
        }
        var renderer = Minecraft.getInstance().gameRenderer;
        var modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix().mul(event.getModelViewMatrix());
        try {
            FeatureRendering.draw(renderer.featureRenderDispatcher(), storage, renderer.mainRenderTarget());
        } finally {
            modelView.popMatrix();
        }
    }
}
