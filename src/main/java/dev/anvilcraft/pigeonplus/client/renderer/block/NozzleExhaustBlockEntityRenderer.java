package dev.anvilcraft.pigeonplus.client.renderer.block;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.anvilcraft.pigeonplus.block.NozzleBlock;
import dev.anvilcraft.pigeonplus.block.entity.NozzleExhaustBlockEntity;
import dev.anvilcraft.pigeonplus.client.renderer.NozzleExhaustRenderer;
import dev.anvilcraft.pigeonplus.client.sound.NozzleSoundController;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil;
import dev.anvilcraft.pigeonplus.util.NozzleOcclusion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.WeakHashMap;

public class NozzleExhaustBlockEntityRenderer
    implements BlockEntityRenderer<NozzleExhaustBlockEntity, NozzleExhaustBlockEntityRenderer.State> {
    private static final int OUTLET_OFFSET = NozzleExhaustUtil.JET_OUTLET_OFFSET_Y - NozzleExhaustUtil.NOZZLE_MAIN_OFFSET_Y;

    private final WeakHashMap<NozzleExhaustBlockEntity, NozzleOcclusion> occlusions = new WeakHashMap<>();

    public NozzleExhaustBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static final class State extends BlockEntityRenderState {
        private NozzleExhaustRenderer.@Nullable Jet jet;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(NozzleExhaustBlockEntity blockEntity, State state, float partialTick, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTick, cameraPosition, breaking);
        state.jet = null;
        var level = blockEntity.getLevel();
        if (level == null) {
            return;
        }
        BlockPos pos = blockEntity.getBlockPos();
        boolean idle = blockEntity.getExhaustPhase() == NozzleExhaustBlockEntity.ExhaustPhase.IDLE;
        if (idle && NozzleSoundController.getFlameFrame(pos).shutdown() >= 1) {
            occlusions.remove(blockEntity);
            return;
        }
        var jet = NozzleExhaustUtil.findStructuralJet(level, pos);
        if (jet == null) {
            NozzleSoundController.beginShutdown(pos);
            return;
        }
        Direction facing = jet.facing();
        BlockPos outletPos = jet.outletPos();
        if (!idle && jet.isActive(level, pos)) {
            NozzleSoundController.registerActive(pos);
        } else {
            NozzleSoundController.beginShutdown(pos);
        }
        var flame = NozzleSoundController.getFlameFrame(pos);
        if (flame.ignition() <= 0 || flame.shutdown() >= 1) {
            return;
        }
        float radius = Math.round(flame.ignition() * 255) < 255
            ? NozzleExhaustRenderer.IGNITION_RADIUS : NozzleExhaustRenderer.RUNNING_RADIUS;
        if (!visible(bounds(pos, facing, NozzleExhaustRenderer.RENDER_LENGTH, radius))) {
            return;
        }
        NozzleOcclusion occlusion = occlusions.get(blockEntity);
        if (occlusion == null || !occlusion.matches(facing, radius)) {
            occlusion = new NozzleOcclusion(facing, radius);
            occlusions.put(blockEntity, occlusion);
        }
        occlusion.update(level, outletPos);
        float length = occlusion.length();
        if (length < NozzleExhaustRenderer.RENDER_LENGTH && !visible(bounds(pos, facing, length, radius))) {
            return;
        }
        state.jet = new NozzleExhaustRenderer.Jet(level.getGameTime() + partialTick, pos, outletPos, facing,
            switch (blockEntity.getActivePropellant()) {
                case METHANE -> NozzleExhaustRenderer.Propellant.METHANE;
                case HYDROGEN -> NozzleExhaustRenderer.Propellant.HYDROGEN;
                default -> NozzleExhaustRenderer.Propellant.KEROSENE;
            }, flame.ignition(), flame.shutdown(), length, occlusion.mask(), occlusion.xShift(), occlusion.zShift());
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        // 月球阴影也会提交方块实体，但其坐标原点不同，不能混入主画面。
        if (RenderSystem.isRenderingLevel && state.jet != null) {
            NozzleExhaustRenderer.render(pose, state.jet, camera);
        }
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return Minecraft.getInstance().options.getEffectiveRenderDistance() * 16;
    }

    @Override
    public boolean shouldRender(NozzleExhaustBlockEntity blockEntity, Vec3 cameraPos) {
        return withinFogRange(getRenderBoundingBox(blockEntity), cameraPos, getViewDistance(), Double.POSITIVE_INFINITY);
    }

    @Override
    public AABB getRenderBoundingBox(NozzleExhaustBlockEntity blockEntity) {
        Direction facing = blockEntity.getBlockState().getValue(NozzleBlock.FACING);
        return bounds(blockEntity.getBlockPos(), facing, NozzleExhaustRenderer.RENDER_LENGTH, NozzleExhaustRenderer.IGNITION_RADIUS);
    }

    private static boolean visible(AABB box) {
        var camera = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        var fog = camera.fogData;
        return camera.cullFrustum.isVisible(box) && withinFogRange(box, camera.pos, fog.renderDistanceEnd, fog.environmentalEnd);
    }

    static AABB bounds(BlockPos pos, Direction facing, double length, float radius) {
        double diameter = 2 * radius * NozzleExhaustUtil.JET_SCALE;
        Vec3 center = Vec3.atCenterOf(pos).relative(facing, OUTLET_OFFSET + NozzleExhaustRenderer.ORIGIN_OFFSET + length / 2);
        return AABB.ofSize(center,
            facing.getStepX() == 0 ? diameter : length,
            facing.getStepY() == 0 ? diameter : length,
            facing.getStepZ() == 0 ? diameter : length);
    }

    static boolean withinFogRange(AABB box, Vec3 camera, double cylindricalEnd, double sphericalEnd) {
        double dx = Math.clamp(camera.x, box.minX, box.maxX) - camera.x;
        double dy = Math.clamp(camera.y, box.minY, box.maxY) - camera.y;
        double dz = Math.clamp(camera.z, box.minZ, box.maxZ) - camera.z;
        double horizontal = dx * dx + dz * dz;
        return Math.abs(dy) < cylindricalEnd && horizontal < cylindricalEnd * cylindricalEnd
            && horizontal + dy * dy < sphericalEnd * sphericalEnd;
    }
}
