package dev.anvilcraft.pigeonplus.client.renderer.block;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.anvilcraft.pigeonplus.block.entity.NozzleExhaustBlockEntity;
import dev.anvilcraft.pigeonplus.client.renderer.NozzleExhaustRenderer;
import dev.anvilcraft.pigeonplus.client.sound.NozzleSoundController;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil;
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
        var level = blockEntity.getLevel();
        if (level == null) {
            return;
        }
        BlockPos pos = blockEntity.getBlockPos();
        var jet = NozzleExhaustUtil.findStructuralJet(level, pos);
        if (jet == null) {
            NozzleSoundController.beginShutdown(pos);
            return;
        }
        Direction facing = jet.facing();
        BlockPos outletPos = jet.outletPos();
        boolean active = blockEntity.getExhaustPhase() != NozzleExhaustBlockEntity.ExhaustPhase.IDLE
            && jet.isActive(level, pos);
        if (active) {
            NozzleSoundController.registerActive(pos);
        } else {
            NozzleSoundController.beginShutdown(pos);
        }
        var flame = NozzleSoundController.getFlameFrame(pos);
        if (flame.ignition() <= 0 || flame.shutdown() >= 1) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(
            outletPos.getX() - pos.getX(),
            outletPos.getY() - pos.getY(),
            outletPos.getZ() - pos.getZ()
        );
        NozzleExhaustRenderer.render(
            poseStack,
            bufferSource,
            level.getGameTime() + partialTick,
            pos,
            facing,
            switch (blockEntity.getActivePropellant()) {
                case METHANE -> NozzleExhaustRenderer.Propellant.METHANE;
                case HYDROGEN -> NozzleExhaustRenderer.Propellant.HYDROGEN;
                default -> NozzleExhaustRenderer.Propellant.KEROSENE;
            },
            NozzleExhaustUtil.getVisibleJetRenderLength(
                level,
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
        var level = blockEntity.getLevel();
        var jet = level == null ? null : NozzleExhaustUtil.findStructuralJet(level, pos);
        if (jet == null) {
            return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1d, PIGEONPLUS_MAX_RENDER_Y, pos.getZ() + 1d);
        }
        return NozzleExhaustUtil.getJetEffectBounds(jet.outletPos(), jet.facing(), NozzleExhaustRenderer.RENDER_LENGTH)
            .inflate(NozzleExhaustRenderer.IGNITION_RADIUS * 1.5);
    }
}
