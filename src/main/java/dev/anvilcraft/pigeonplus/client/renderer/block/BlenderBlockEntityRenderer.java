package dev.anvilcraft.pigeonplus.client.renderer.block;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.anvilcraft.pigeonplus.block.BlenderBlock;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.jspecify.annotations.Nullable;

import java.util.Map;

public class BlenderBlockEntityRenderer<T extends BlockEntity> extends MovingPartsRenderer<T> {
    public static final StandaloneModelKey<BlockStateModel> IRON = new StandaloneModelKey<>(() -> "blender_head");
    public static final StandaloneModelKey<BlockStateModel> BLAZE = new StandaloneModelKey<>(() -> "blender_head_blaze");
    private static final float ROTATION_DEGREES_PER_TICK = 45.0f;

    private static final float HEAD_LIFT = 0.875f;

    private static final double RENDER_BOX_REACH = 1.0;
    private static final double RENDER_BOX_HEIGHT = 4.0;

    private static final Map<BlenderBlock.BlenderHead, StandaloneModelKey<BlockStateModel>> HEAD_MODELS = Map.of(
        BlenderBlock.BlenderHead.IRON, IRON,
        BlenderBlock.BlenderHead.BLAZE, BLAZE
    );

    public BlenderBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    void collect(
        T blockEntity,
        float partialTick,
        PoseStack poseStack,
        Parts parts
    ) {
        StandaloneModelKey<BlockStateModel> headLocation = BlenderBlockEntityRenderer.headLocation(blockEntity.getBlockState());
        if (headLocation == null) {
            return;
        }
        poseStack.pushPose();
        BlenderBlockEntityRenderer.applyTransform(blockEntity, partialTick, poseStack);
        parts.add(headLocation, poseStack);
        poseStack.popPose();
    }

    @Nullable
    private static StandaloneModelKey<BlockStateModel> headLocation(BlockState blockState) {
        return HEAD_MODELS.get(blockState.getValue(BlenderBlock.HEAD));
    }

    private static <T extends BlockEntity> void applyTransform(
        T blockEntity,
        float partialTick,
        PoseStack poseStack
    ) {
        Level level = blockEntity.getLevel();
        if (level == null) {
            return;
        }
        BlockState blockState = blockEntity.getBlockState();
        boolean hasCauldronAbove = BlenderBlockEntityRenderer.isLargeCauldronCore(
            level, blockEntity.getBlockPos().above(2));
        float angle = blockState.getValue(BlenderBlock.WORKING)
            ? (level.getGameTime() + partialTick) * ROTATION_DEGREES_PER_TICK
            : 0.0f;
        poseStack.translate(0.0, HEAD_LIFT, 0.0);
        poseStack.translate(0.5, 0.5, 0.5);
        if (hasCauldronAbove) {
            poseStack.scale(3.0f, 3.0f, 3.0f);
            poseStack.translate(0.0, 0.25, 0.0);
        }
        poseStack.mulPose(Axis.YP.rotationDegrees(angle));
        poseStack.translate(-0.5, -0.5, -0.5);
    }

    @Override
    public AABB getRenderBoundingBox(T blockEntity) {
        return new AABB(blockEntity.getBlockPos())
            .inflate(RENDER_BOX_REACH)
            .expandTowards(0.0, RENDER_BOX_HEIGHT, 0.0);
    }

    private static boolean isLargeCauldronCore(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Identifier id = state.getBlock().builtInRegistryHolder().key().identifier();
        if (!id.equals(Identifier.fromNamespaceAndPath("anvilcraft", "large_cauldron"))) {
            return false;
        }
        Property<?> halfProp = state.getBlock().getStateDefinition().getProperty("half");
        if (halfProp == null) {
            return false;
        }
        return "mid_center".equals(state.getValue(halfProp).toString());
    }
}
