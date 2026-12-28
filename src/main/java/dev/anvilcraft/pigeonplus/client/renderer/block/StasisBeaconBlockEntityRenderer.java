package dev.anvilcraft.pigeonplus.client.renderer.block;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.anvilcraft.pigeonplus.block.StasisBeaconBlock;
import dev.anvilcraft.pigeonplus.block.entity.StasisBeaconBlockEntity;
import dev.anvilcraft.pigeonplus.util.StasisTimeFreezeManager;
import dev.dubhe.anvilcraft.client.init.ModRenderTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class StasisBeaconBlockEntityRenderer
    implements BlockEntityRenderer<StasisBeaconBlockEntity, StasisBeaconBlockEntityRenderer.State> {
    private static final float BEAM_BASE_Y = 0.5f;
    private static final float BEAM_INNER_HALF = 0.08f;
    private static final int BEAM_GLOW_LAYERS = 4;
    private static final float BEAM_GLOW_HALF_STEP = 0.06f;
    private static final float BEAM_R = 0.1f;
    private static final float BEAM_G = 0.75f;
    private static final float BEAM_B = 1f;
    private static final BlockState CHAIN_STATE = Blocks.IRON_CHAIN.defaultBlockState();
    private static final float CHAIN_SEGMENT_SCALE = 0.36f;
    private static final float CHAIN_SEGMENT_SPACING = 0.36f;
    private static final int CHAIN_ALPHA = 145;
    private static final int CHAIN_END_ALPHA = 2;
    private static final float CHAIN_FADE_START = 0.35f;
    private static final int CHAIN_R = 70;
    private static final int CHAIN_G = 225;
    private static final int CHAIN_B = 255;
    private static final Vec3[] CHAIN_DIRECTIONS = {
        new Vec3(1, 0.12, 0),
        new Vec3(-1, 0.18, 0.25),
        new Vec3(0.25, 0.95, 0.1),
        new Vec3(-0.2, 0.85, -0.45),
        new Vec3(0.1, -0.35, 1),
        new Vec3(-0.35, -0.22, -1)
    };
    private static final float[] CHAIN_LENGTHS = {4.1f, 3.7f, 3.5f, 4f, 3.2f, 3.4f};
    private static final List<ChainRenderData> DEFERRED_CHAINS = new ArrayList<>();
    private static volatile Set<Integer> activeTargets = Set.of();

    public static final class State extends BlockEntityRenderState {
        private float beamHeight;
        private @Nullable ChainRenderData chains;
    }

    private record ChainRenderData(int targetId, Vec3 center, float width, List<BakedQuad> quads) {
    }

    public StasisBeaconBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(
        StasisBeaconBlockEntity beacon,
        State state,
        float partialTick,
        Vec3 cameraPosition,
        ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderer.super.extractRenderState(beacon, state, partialTick, cameraPosition, breakProgress);
        state.beamHeight = 0;
        state.chains = null;
        if (!(beacon.getLevel() instanceof ClientLevel level) || !beacon.getBlockState().getValue(StasisBeaconBlock.LIT)) {
            return;
        }
        state.beamHeight = beacon.getBeamHeight() - state.blockPos.getY() - BEAM_BASE_Y;
        int targetId = beacon.getFrozenEntityClientId();
        if (targetId < 0) {
            return;
        }
        Entity target = level.getEntity(targetId);
        if (target == null || !StasisTimeFreezeManager.isFrozenBy(target, state.blockPos)) {
            return;
        }
        var model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(CHAIN_STATE);
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(level, state.blockPos, CHAIN_STATE, RandomSource.create(0), parts);
        List<BakedQuad> quads = new ArrayList<>();
        for (var part : parts) {
            quads.addAll(part.getQuads(null));
            for (Direction side : Direction.values()) {
                quads.addAll(part.getQuads(side));
            }
        }
        Vec3 center = target.getPosition(partialTick).add(0, target.getBbHeight() * 0.55, 0);
        state.chains = new ChainRenderData(targetId, center, Math.max(target.getBbWidth(), 0.65f), quads);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        float height = state.beamHeight;
        if (height > 0.5f) {
            collector.submitCustomGeometry(pose, ModRenderTypes.CORRUPTED_BEACON_BEAM_CORE,
                (last, vertices) -> emitBeamPyramid(vertices, last, 0.5f, BEAM_BASE_Y, 0.5f,
                    BEAM_INNER_HALF, BEAM_BASE_Y + height, 1f, 1f));
            collector.submitCustomGeometry(pose, ModRenderTypes.CORRUPTED_BEACON_BEAM,
                (last, vertices) -> renderBeamGlow(vertices, last, 0.5f, BEAM_BASE_Y, 0.5f, height));
        }
        // 月球阴影也会提交方块实体，但其坐标原点不同，不能混入主画面。
        if (RenderSystem.isRenderingLevel && state.chains != null) {
            DEFERRED_CHAINS.add(state.chains);
        }
    }

    public static boolean hasStasisEffect(Entity entity) {
        // 仅用于渲染的实体可能尚未分配 ID，直接读取会抛出异常。
        return entity.isAddedToLevel() && activeTargets.contains(entity.getId()) && StasisTimeFreezeManager.isFrozen(entity);
    }

    // 实体轮廓在下一帧提取时读取，锁链则在当前帧的世界深度就绪后绘制。
    public static @Nullable SubmitNodeStorage submitDeferredChains(Vec3 camera) {
        if (DEFERRED_CHAINS.isEmpty()) {
            activeTargets = Set.of();
            return null;
        }
        var collector = new SubmitNodeStorage();
        var targets = new HashSet<Integer>();
        PoseStack pose = new PoseStack();
        for (ChainRenderData data : DEFERRED_CHAINS) {
            targets.add(data.targetId);
            Vec3 origin = data.center.subtract(camera);
            for (int i = 0; i < CHAIN_DIRECTIONS.length; i++) {
                Vec3 direction = CHAIN_DIRECTIONS[i].normalize();
                float length = CHAIN_LENGTHS[i] + data.width * 0.35f;
                pose.pushPose();
                pose.translate(origin);
                pose.rotate(new Quaternionf().rotationTo(0, 1, 0, (float) direction.x, (float) direction.y, (float) direction.z));
                collector.submitCustomGeometry(pose, RenderTypes.translucentMovingBlock(),
                    (last, vertices) -> renderSegments(last, vertices, data.quads, length));
                pose.popPose();
            }
        }
        activeTargets = Set.copyOf(targets);
        DEFERRED_CHAINS.clear();
        return collector;
    }

    private static void renderSegments(PoseStack.Pose origin, VertexConsumer vertices, List<BakedQuad> quads, float length) {
        QuadInstance instance = new QuadInstance();
        instance.setLightCoords(LightCoordsUtil.FULL_BRIGHT);
        instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        for (float distance = 0.2f; distance < length; distance += CHAIN_SEGMENT_SPACING) {
            int alpha = chainAlpha(distance / length);
            instance.setColor((alpha << 24) | (CHAIN_R << 16) | (CHAIN_G << 8) | CHAIN_B);
            var segment = origin.copy();
            segment.translate(0, distance, 0);
            segment.scale(CHAIN_SEGMENT_SCALE, CHAIN_SEGMENT_SCALE, CHAIN_SEGMENT_SCALE);
            segment.translate(-0.5f, -0.5f, -0.5f);
            for (var quad : quads) {
                vertices.putBakedQuad(segment, quad, instance);
            }
        }
    }

    private static int chainAlpha(float progress) {
        if (progress <= CHAIN_FADE_START) {
            return CHAIN_ALPHA;
        }
        float fade = (progress - CHAIN_FADE_START) / (1.0f - CHAIN_FADE_START);
        return (int) (CHAIN_ALPHA + (CHAIN_END_ALPHA - CHAIN_ALPHA) * Math.min(fade, 1.0f));
    }

    private static void renderBeamGlow(
        VertexConsumer vertexConsumer,
        PoseStack.Pose pose,
        float centerX,
        float baseY,
        float centerZ,
        float length
    ) {
        float apexY = baseY + length;
        for (int layer = BEAM_GLOW_LAYERS; layer >= 1; layer--) {
            float half = BEAM_INNER_HALF + BEAM_GLOW_HALF_STEP * layer;
            float falloff = 1.0f / (layer + 1);
            falloff *= falloff;
            float alpha = 0.45f * falloff;
            float tipFade = 0.3f * falloff;
            emitBeamPyramid(vertexConsumer, pose, centerX, baseY, centerZ, half, apexY, alpha, tipFade);
        }
        emitBeamPyramid(vertexConsumer, pose, centerX, baseY, centerZ, BEAM_INNER_HALF, apexY, 0.82f, 0.25f);
    }

    private static void emitBeamPyramid(
        VertexConsumer vertexConsumer,
        PoseStack.Pose pose,
        float centerX,
        float baseY,
        float centerZ,
        float halfWidth,
        float apexY,
        float alpha,
        float tipFade
    ) {
        float x0 = centerX - halfWidth;
        float x1 = centerX + halfWidth;
        float z0 = centerZ - halfWidth;
        float z1 = centerZ + halfWidth;
        float[][] corners = {
            {x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}
        };
        float tipAlpha = alpha * tipFade;
        for (int i = 0; i < 4; i++) {
            float[] c0 = corners[i];
            float[] c1 = corners[(i + 1) % 4];
            vertexConsumer.addVertex(pose, c0[0], baseY, c0[1]).setColor(BEAM_R, BEAM_G, BEAM_B, alpha);
            vertexConsumer.addVertex(pose, c1[0], baseY, c1[1]).setColor(BEAM_R, BEAM_G, BEAM_B, alpha);
            vertexConsumer.addVertex(pose, centerX, apexY, centerZ).setColor(BEAM_R, BEAM_G, BEAM_B, tipAlpha);
        }
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public boolean shouldRender(StasisBeaconBlockEntity blockEntity, Vec3 cameraPos) {
        return Vec3.atCenterOf(blockEntity.getBlockPos())
            .multiply(1.0, 0.0, 1.0)
            .closerThan(cameraPos.multiply(1.0, 0.0, 1.0), this.getViewDistance());
    }

    @Override
    public AABB getRenderBoundingBox(StasisBeaconBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        int topY = Math.max(blockEntity.getBeamHeight(), pos.getY() + 1);
        return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0, topY, pos.getZ() + 1.0);
    }
}
