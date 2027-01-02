package dev.anvilcraft.pigeonplus.client.event;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.client.renderer.block.StasisBeaconBlockEntityRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = AnvilCraftPigeonPlus.MOD_ID, value = Dist.CLIENT)
public class StasisBeaconRenderEventListener {
    @SubscribeEvent
    public static void onRenderAfterLevel(RenderLevelStageEvent.AfterLevel event) {
        RenderTarget mainTarget = Minecraft.getInstance().getMainRenderTarget();
        RenderTarget weatherTarget = event.getLevelRenderer().getWeatherTarget();
        if (weatherTarget != null) {
            mainTarget.copyDepthFrom(weatherTarget);
        }
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        poseStack.pushPose();
        poseStack.last().pose().mul(event.getModelViewMatrix());
        StasisBeaconBlockEntityRenderer.renderDeferredChains(poseStack, bufferSource, camera);
        bufferSource.endBatch(RenderTypes.translucentMovingBlock());
        poseStack.popPose();
    }
}
