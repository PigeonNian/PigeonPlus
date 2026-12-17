package dev.anvilcraft.pigeonplus.client.renderer.block;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.anvilcraft.pigeonplus.block.entity.NozzleExhaustBlockEntity;
import dev.anvilcraft.pigeonplus.client.renderer.NozzleExhaustRenderer;
import dev.anvilcraft.pigeonplus.client.sound.NozzleSoundController;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class NozzleExhaustBlockEntityRenderer implements BlockEntityRenderer<NozzleExhaustBlockEntity> {
    private static final int PIGEONPLUS_MAX_RENDER_Y = 2048;

    public NozzleExhaustBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(
        NozzleExhaustBlockEntity blockEntity,
        float partialTick,
        PoseStack poseStack,
        MultiBufferSource bufferSource,
        int packedLight,
        int packedOverlay
    ) {
        if (blockEntity.getLevel() == null) {
            return;
        }
        LargeCauldronBlockEntity cauldron = NozzleExhaustUtil.getStructuralCauldron(
            blockEntity.getLevel(),
            blockEntity.getBlockPos()
        );
        if (cauldron == null) {
            NozzleSoundController.beginShutdown(blockEntity.getBlockPos());
            return;
        }
        Direction facing = NozzleExhaustUtil.getStructuralFacing(blockEntity.getLevel(), blockEntity.getBlockPos());
        BlockPos outletPos = NozzleExhaustUtil.getStructuralOutletPos(blockEntity.getLevel(), blockEntity.getBlockPos());
        if (facing == null || outletPos == null) {
            NozzleSoundController.beginShutdown(blockEntity.getBlockPos());
            return;
        }
        boolean active = NozzleExhaustUtil.isNozzleActive(blockEntity.getLevel(), blockEntity.getBlockPos())
            && blockEntity.getExhaustPhase() != NozzleExhaustBlockEntity.ExhaustPhase.IDLE;
        if (active) {
            NozzleSoundController.registerActive(blockEntity.getBlockPos());
        } else {
            NozzleSoundController.beginShutdown(blockEntity.getBlockPos());
        }
        var flame = NozzleSoundController.getFlameFrame(blockEntity.getBlockPos());
        if (flame.ignition() <= 0 || flame.shutdown() >= 1) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(
            outletPos.getX() - blockEntity.getBlockPos().getX(),
            outletPos.getY() - blockEntity.getBlockPos().getY(),
            outletPos.getZ() - blockEntity.getBlockPos().getZ()
        );
        NozzleExhaustRenderer.render(
            poseStack,
            bufferSource,
            blockEntity.getLevel().getGameTime() + partialTick,
            blockEntity.getBlockPos(),
            facing,
            switch (blockEntity.getActivePropellant()) {
                case METHANE -> NozzleExhaustRenderer.Propellant.METHANE;
                case HYDROGEN -> NozzleExhaustRenderer.Propellant.HYDROGEN;
                default -> NozzleExhaustRenderer.Propellant.KEROSENE;
            },
            NozzleExhaustUtil.getVisibleJetRenderLength(
                blockEntity.getLevel(),
                outletPos,
                facing,
                NozzleExhaustRenderer.RENDER_LENGTH
            ),
            flame.ignition(),
            flame.shutdown()
        );
        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(NozzleExhaustBlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return Minecraft.getInstance().options.getEffectiveRenderDistance() * 16;
    }

    @Override
    public boolean shouldRender(NozzleExhaustBlockEntity blockEntity, Vec3 cameraPos) {
        return Vec3.atCenterOf(blockEntity.getBlockPos())
            .multiply(1.0, 0.0, 1.0)
            .closerThan(cameraPos.multiply(1.0, 0.0, 1.0), this.getViewDistance());
    }

    @Override
    public AABB getRenderBoundingBox(NozzleExhaustBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        if (blockEntity.getLevel() == null) {
            return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0, PIGEONPLUS_MAX_RENDER_Y, pos.getZ() + 1.0);
        }
        Direction facing = NozzleExhaustUtil.getStructuralFacing(blockEntity.getLevel(), pos);
        BlockPos outletPos = NozzleExhaustUtil.getStructuralOutletPos(blockEntity.getLevel(), pos);
        if (facing == null || outletPos == null) {
            return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0, PIGEONPLUS_MAX_RENDER_Y, pos.getZ() + 1.0);
        }
        return NozzleExhaustUtil.getJetEffectBounds(outletPos, facing, NozzleExhaustRenderer.RENDER_LENGTH).inflate(NozzleExhaustRenderer.IGNITION_RADIUS * 1.5);
    }
}
