package dev.anvilcraft.pigeonplus.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.anvilcraft.pigeonplus.block.LargeTntBlock;
import dev.anvilcraft.pigeonplus.entity.LargeTntEntity;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.dubhe.anvilcraft.block.state.Cube3x3PartHalf;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.TntMinecartRenderer;
import net.minecraft.client.renderer.entity.TntRenderer;
import net.minecraft.client.renderer.entity.state.TntRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;

public class LargeTntRenderer extends EntityRenderer<LargeTntEntity, TntRenderState> {
    private final BlockModelResolver resolver;

    public LargeTntRenderer(EntityRendererProvider.Context context) {
        super(context);
        resolver = context.getBlockModelResolver();
        shadowRadius = 1.5f;
    }

    @Override
    public TntRenderState createRenderState() {
        return new TntRenderState();
    }

    @Override
    public void extractRenderState(LargeTntEntity entity, TntRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.fuseRemainingInTicks = entity.getFuse() - partialTick + 1;
        resolver.update(state.blockState, AddonBlocks.LARGE_TNT.get().defaultBlockState()
            .setValue(LargeTntBlock.PART, Cube3x3PartHalf.MID_CENTER), TntRenderer.BLOCK_DISPLAY_CONTEXT);
    }

    @Override
    public void submit(TntRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        float pulse = 1 + TntRenderer.getSwellAmount(state.fuseRemainingInTicks);
        pose.scale(pulse, pulse, pulse);
        pose.translate(-0.5, 1, -0.5);
        TntMinecartRenderer.submitWhiteSolidBlock(state.blockState, pose, collector, state.lightCoords,
            TntRenderer.isLit(state.fuseRemainingInTicks), state.outlineColor);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }
}
