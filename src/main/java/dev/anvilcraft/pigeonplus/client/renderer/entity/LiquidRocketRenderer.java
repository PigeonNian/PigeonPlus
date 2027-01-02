package dev.anvilcraft.pigeonplus.client.renderer.entity;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.anvilcraft.pigeonplus.client.renderer.NozzleExhaustRenderer;
import dev.anvilcraft.pigeonplus.client.renderer.block.NozzleExhaustBlockEntityRenderer;
import dev.anvilcraft.pigeonplus.entity.LiquidRocketEntity;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil;
import dev.anvilcraft.pigeonplus.util.NozzleOcclusion;
import dev.dubhe.anvilcraft.client.renderer.blockentity.state.LitBlockRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.WeakHashMap;

/** 箭体和喷焰共用实体的插值变换，遮挡深度仍按世界方块计算。 */
public final class LiquidRocketRenderer extends EntityRenderer<LiquidRocketEntity, LiquidRocketRenderer.State> {
    private final ModelBlockRenderer blockRenderer = new ModelBlockRenderer(true, false, Minecraft.getInstance().getBlockColors());
    private final WeakHashMap<LiquidRocketEntity, NozzleOcclusion> occlusions = new WeakHashMap<>();

    public static final class State extends EntityRenderState {
        private final LitBlockRenderState body = new LitBlockRenderState();
        private NozzleExhaustRenderer.@Nullable RocketJet jet;
    }

    public LiquidRocketRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0;
        this.shadowStrength = 0;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(LiquidRocketEntity entity, float partialTicks) {
        return entity.cullingBounds();
    }

    @Override
    public void extractRenderState(LiquidRocketEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.body.clearQuads();
        state.jet = null;
        if (!(entity.level() instanceof ClientLevel level)) {
            return;
        }
        var models = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        BlockPos originPos = entity.blockPosition();
        for (var piece : entity.clientPieces()) {
            BlockState blockState = piece.state();
            int ox = piece.offset().getX();
            int oy = piece.offset().getY() - 1;
            int oz = piece.offset().getZ();
            BlockPos samplePos = originPos.offset(ox, oy, oz);
            var model = models.get(blockState);
            this.blockRenderer.tesselateBlock(
                state.body::addQuad, ox, oy, oz, level, samplePos, blockState, model, blockState.getSeed(samplePos));
        }

        float power = entity.exhaustPower(partialTick);
        if (power <= 0 || entity.waiting()) {
            return;
        }
        float age = entity.flightTicks() + partialTick;
        float ignition = entity.ignition(partialTick);
        float radius = Math.round(ignition * 255) < 255
            ? NozzleExhaustRenderer.IGNITION_RADIUS : NozzleExhaustRenderer.RUNNING_RADIUS;
        double y = Mth.lerp(partialTick, entity.yOld, entity.getY()) + LiquidRocketEntity.OUTLET_Y;
        BlockPos outlet = BlockPos.containing(entity.getX(), y, entity.getZ());
        double origin = y + 0.5 - NozzleOcclusion.ORIGIN_OFFSET;
        double width = radius * NozzleExhaustUtil.JET_SCALE;
        AABB bounds = new AABB(
            entity.getX() - width,
            origin - NozzleExhaustUtil.rocketLength(power),
            entity.getZ() - width,
            entity.getX() + width,
            origin,
            entity.getZ() + width
        );
        if (!NozzleExhaustBlockEntityRenderer.visible(bounds)) {
            return;
        }
        NozzleOcclusion occlusion = this.occlusions.get(entity);
        if (occlusion == null || !occlusion.matches(Direction.DOWN, radius)) {
            occlusion = new NozzleOcclusion(Direction.DOWN, radius);
            this.occlusions.put(entity, occlusion);
        }
        occlusion.update(level, outlet);
        state.jet = new NozzleExhaustRenderer.RocketJet(
            age + (entity.getId() & 255),
            entity.propellant(),
            ignition,
            power,
            occlusion.length(),
            occlusion.mask(),
            occlusion.xShift(),
            occlusion.zShift(),
            (float) (y - outlet.getY())
        );
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(-0.5, 0.0, -0.5);
        state.body.submitGeometry(poseStack, collector);
        poseStack.popPose();
        if (RenderSystem.isRenderingLevel && state.jet != null) {
            poseStack.pushPose();
            poseStack.translate(0.0, LiquidRocketEntity.OUTLET_Y + 0.5, 0.0);
            NozzleExhaustRenderer.renderRocket(poseStack, state.jet, camera);
            poseStack.popPose();
        }
        super.submit(state, poseStack, collector, camera);
    }
}
