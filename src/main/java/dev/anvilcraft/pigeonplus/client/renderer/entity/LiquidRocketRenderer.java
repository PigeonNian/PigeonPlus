package dev.anvilcraft.pigeonplus.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.anvilcraft.pigeonplus.client.renderer.NozzleExhaustRenderer;
import dev.anvilcraft.pigeonplus.client.renderer.block.NozzleExhaustBlockEntityRenderer;
import dev.anvilcraft.pigeonplus.entity.LiquidRocketEntity;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil;
import dev.anvilcraft.pigeonplus.util.NozzleOcclusion;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.WeakHashMap;

/** 箭体和喷焰共用实体的插值变换，遮挡深度仍按世界方块计算。 */
public final class LiquidRocketRenderer extends EntityRenderer<LiquidRocketEntity> {
    private final BlockRenderDispatcher blockRenderer;
    private final WeakHashMap<LiquidRocketEntity, NozzleOcclusion> occlusions = new WeakHashMap<>();

    public LiquidRocketRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
        this.shadowRadius = 0;
        this.shadowStrength = 0;
    }

    @Override
    public ResourceLocation getTextureLocation(LiquidRocketEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    @Override
    public void render(
        LiquidRocketEntity entity,
        float entityYaw,
        float partialTick,
        PoseStack poseStack,
        MultiBufferSource buffer,
        int packedLight
    ) {
        for (var piece : entity.clientPieces()) {
            BlockState state = piece.state();
            poseStack.pushPose();
            poseStack.translate(piece.offset().getX() - 0.5, piece.offset().getY() - 1, piece.offset().getZ() - 0.5);
            this.blockRenderer.renderSingleBlock(state, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            poseStack.popPose();
        }
        this.renderExhaust(entity, partialTick, poseStack);
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private void renderExhaust(LiquidRocketEntity entity, float partialTick, PoseStack poseStack) {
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
        AABB bounds = new AABB(entity.getX() - width, origin - NozzleExhaustUtil.rocketLength(power), entity.getZ() - width,
            entity.getX() + width, origin, entity.getZ() + width);
        if (!NozzleExhaustBlockEntityRenderer.visible(bounds)) {
            return;
        }
        NozzleOcclusion occlusion = this.occlusions.get(entity);
        if (occlusion == null || !occlusion.matches(Direction.DOWN, radius)) {
            occlusion = new NozzleOcclusion(Direction.DOWN, radius);
            this.occlusions.put(entity, occlusion);
        }
        occlusion.update(entity.level(), outlet);
        // 姿态栈已包含箭体的浮点位移，只需转换到喷口格的最小角。
        poseStack.pushPose();
        poseStack.translate(-0.5, LiquidRocketEntity.OUTLET_Y, -0.5);
        NozzleExhaustRenderer.renderRocket(poseStack, age + (entity.getId() & 255), entity.propellant(),
            ignition, power, occlusion, (float) (y - outlet.getY()));
        poseStack.popPose();
    }
}
