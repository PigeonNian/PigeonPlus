package dev.anvilcraft.pigeonplus.client.renderer.block;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.anvilcraft.pigeonplus.block.entity.LargeFireworksRocketBlockEntity;
import dev.anvilcraft.pigeonplus.entity.LargeFireworksRocketEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** 珍珠在箭尖显示逃逸塔的装填状态，亮度取自箭尖所在位置。 */
public class LargeFireworksRocketBlockEntityRenderer
    implements BlockEntityRenderer<LargeFireworksRocketBlockEntity, LargeFireworksRocketBlockEntityRenderer.State> {
    private final ItemModelResolver resolver;

    public static final class State extends BlockEntityRenderState {
        private final ItemStackRenderState pearl = new ItemStackRenderState();
    }

    public LargeFireworksRocketBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        resolver = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(LargeFireworksRocketBlockEntity entity, State state, float partialTick, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, camera, breaking);
        state.pearl.clear();
        var level = entity.getLevel();
        if (level != null && entity.getPearlCount() > 0) {
            BlockPos pos = entity.getBlockPos();
            state.lightCoords = net.minecraft.client.renderer.LevelRenderer.getLightCoords(
                level, pos.above((int) LargeFireworksRocketEntity.PEARL_RENDER_HEIGHT));
            resolver.updateForTopItem(state.pearl, new ItemStack(Items.ENDER_PEARL), ItemDisplayContext.GROUND,
                level, null, (int) pos.asLong());
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.pearl.isEmpty()) {
            pose.pushPose();
            pose.translate(0.5, LargeFireworksRocketEntity.PEARL_RENDER_HEIGHT, 0.5);
            float scale = LargeFireworksRocketEntity.PEARL_RENDER_SCALE;
            pose.scale(scale, scale, scale);
            state.pearl.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    @Override
    public AABB getRenderBoundingBox(LargeFireworksRocketBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        double top = pos.getY() + LargeFireworksRocketEntity.PEARL_RENDER_HEIGHT + 1.0;
        return new AABB(
            pos.getX() - 1.0, pos.getY(), pos.getZ() - 1.0,
            pos.getX() + 2.0, top, pos.getZ() + 2.0
        );
    }
}
