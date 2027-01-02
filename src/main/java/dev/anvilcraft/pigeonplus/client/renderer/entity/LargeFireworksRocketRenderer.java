package dev.anvilcraft.pigeonplus.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.anvilcraft.pigeonplus.block.LargeFireworksRocketBlock;
import dev.anvilcraft.pigeonplus.block.state.LargeFireworksRocketPart;
import dev.anvilcraft.pigeonplus.entity.LargeFireworksRocketEntity;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.dubhe.anvilcraft.client.renderer.blockentity.state.LitBlockRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

import java.util.Objects;

/** 在每段的实际世界位置采光，底段使用点燃后的独立模型。 */
public class LargeFireworksRocketRenderer extends EntityRenderer<LargeFireworksRocketEntity, LargeFireworksRocketRenderer.State> {
    public static final StandaloneModelKey<BlockStateModel> LIT_BOTTOM = new StandaloneModelKey<>(() -> "lit_large_fireworks_rocket_bottom");
    private static final LargeFireworksRocketPart[] SEGMENTS = {
        LargeFireworksRocketPart.Y1_C, LargeFireworksRocketPart.Y4_C, LargeFireworksRocketPart.Y7_C
    };
    private final ItemModelResolver resolver;
    private final ModelBlockRenderer renderer = new ModelBlockRenderer(true, false, Minecraft.getInstance().getBlockColors());

    public static final class State extends EntityRenderState {
        private final LitBlockRenderState body = new LitBlockRenderState();
        private final ItemStackRenderState pearl = new ItemStackRenderState();
        private int pearlLight;
        private float yaw;
        private boolean detonating;
    }

    public LargeFireworksRocketRenderer(EntityRendererProvider.Context context) {
        super(context);
        resolver = context.getItemModelResolver();
        shadowRadius = 0;
        shadowStrength = 0;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(LargeFireworksRocketEntity entity) {
        return super.getBoundingBoxForCulling(entity).expandTowards(0, 1, 0);
    }

    @Override
    public void extractRenderState(LargeFireworksRocketEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.body.clearQuads();
        state.pearl.clear();
        state.detonating = entity.isDetonating();
        if (state.detonating || !(entity.level() instanceof ClientLevel level)) {
            return;
        }
        state.yaw = yawFor(entity.getFacing());
        var models = Minecraft.getInstance().getModelManager();
        var base = AddonBlocks.LARGE_FIREWORKS_ROCKET.get().defaultBlockState().setValue(LargeFireworksRocketBlock.FACING, entity.getFacing());
        for (int i = 0; i < SEGMENTS.length; i++) {
            int height = 1 + 3 * i;
            var block = base.setValue(LargeFireworksRocketBlock.PART, SEGMENTS[i]);
            var pos = entity.blockPosition().above(height);
            var model = i == 0 ? Objects.requireNonNull(models.getStandaloneModel(LIT_BOTTOM)) : models.getBlockStateModelSet().get(block);
            renderer.tesselateBlock(state.body::addQuad, 0, height, 0, level, pos, block, model, block.getSeed(pos));
        }
        if (entity.getPearls() > 0) {
            var pos = BlockPos.containing(entity.getX(), entity.getY() + LargeFireworksRocketEntity.PEARL_RENDER_HEIGHT, entity.getZ());
            state.pearlLight = LevelRenderer.getLightCoords(entity.level(), pos);
            resolver.updateForNonLiving(state.pearl, new ItemStack(Items.ENDER_PEARL), ItemDisplayContext.GROUND, entity);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.detonating) {
            return;
        }
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(state.yaw));
        pose.translate(-0.5, 0, -0.5);
        state.body.submitGeometry(pose, collector);
        pose.popPose();
        if (!state.pearl.isEmpty()) {
            pose.pushPose();
            pose.translate(0, LargeFireworksRocketEntity.PEARL_RENDER_HEIGHT, 0);
            float scale = LargeFireworksRocketEntity.PEARL_RENDER_SCALE;
            pose.scale(scale, scale, scale);
            state.pearl.submit(pose, collector, state.pearlLight, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        super.submit(state, pose, collector, camera);
    }

    private static float yawFor(Direction facing) {
        return switch (facing) {
            case EAST -> 270.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };
    }
}
