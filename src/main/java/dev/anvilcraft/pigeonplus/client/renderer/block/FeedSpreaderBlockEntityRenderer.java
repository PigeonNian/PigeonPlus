package dev.anvilcraft.pigeonplus.client.renderer.block;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.anvilcraft.pigeonplus.block.entity.FeedSpreaderBlockEntity;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

public class FeedSpreaderBlockEntityRenderer extends MovingPartsRenderer<FeedSpreaderBlockEntity> {
    public static final StandaloneModelKey<BlockStateModel> BUCKET_MODEL = new StandaloneModelKey<>(() -> "feed_spreader_bucket");
    public static final StandaloneModelKey<BlockStateModel> PISTON_MODEL = new StandaloneModelKey<>(() -> "feed_spreader_piston");
    private static final float MAX_PISTON_DROP = 15.0F / 16.0F;

    public FeedSpreaderBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    void collect(
        FeedSpreaderBlockEntity blockEntity,
        float partialTick,
        PoseStack poseStack,
        Parts parts
    ) {
        poseStack.pushPose();
        FeedSpreaderBlockEntityRenderer.applyBucketTransform(blockEntity, partialTick, poseStack);
        parts.add(BUCKET_MODEL, poseStack);
        poseStack.popPose();

        poseStack.pushPose();
        FeedSpreaderBlockEntityRenderer.applyPistonTransform(blockEntity, partialTick, poseStack);
        parts.add(PISTON_MODEL, poseStack);
        poseStack.popPose();
    }

    private static void applyBucketTransform(
        FeedSpreaderBlockEntity blockEntity,
        float partialTick,
        PoseStack poseStack
    ) {
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(
            720.0F * FeedSpreaderBlockEntityRenderer.easeInOut(blockEntity.getBucketRotation(partialTick))));
        poseStack.translate(-0.5F, -0.5F, -0.5F);
    }

    private static void applyPistonTransform(
        FeedSpreaderBlockEntity blockEntity,
        float partialTick,
        PoseStack poseStack
    ) {
        poseStack.translate(0.0F, -MAX_PISTON_DROP * blockEntity.getPistonPress(partialTick), 0.0F);
    }

    private static float easeInOut(float progress) {
        return progress * progress * progress * (progress * (progress * 6.0F - 15.0F) + 10.0F);
    }
}
