package dev.anvilcraft.pigeonplus.client.renderer.block;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.anvilcraft.pigeonplus.block.AnvilPumpBlock;
import dev.anvilcraft.pigeonplus.block.entity.AnvilPumpBlockEntity;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

public class AnvilPumpBlockEntityRenderer extends MovingPartsRenderer<AnvilPumpBlockEntity> {
    public static final StandaloneModelKey<BlockStateModel> PISTON = new StandaloneModelKey<>(() -> "anvil_pump_pistion");
    private static final float MAX_PISTON_DROP = 8.0F / 16.0F;

    public AnvilPumpBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    void collect(
        AnvilPumpBlockEntity blockEntity,
        float partialTick,
        PoseStack poseStack,
        Parts parts
    ) {
        poseStack.pushPose();
        if (AnvilPumpBlockEntityRenderer.applyTransform(blockEntity, partialTick, poseStack)) {
            parts.add(PISTON, poseStack);
        }
        poseStack.popPose();
    }

    private static boolean applyTransform(
        AnvilPumpBlockEntity blockEntity,
        float partialTick,
        PoseStack poseStack
    ) {
        BlockState state = blockEntity.getBlockState();
        if (!(state.getBlock() instanceof AnvilPumpBlock) || !state.hasProperty(AnvilPumpBlock.FACING)) {
            return false;
        }
        Direction facing = state.getValue(AnvilPumpBlock.FACING);
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-AnvilPumpBlock.getYRotation(facing)));
        poseStack.translate(-0.5, -0.5, -0.5);
        poseStack.translate(0.0F, -MAX_PISTON_DROP * blockEntity.getPistonPress(partialTick), 0.0F);
        return true;
    }
}
