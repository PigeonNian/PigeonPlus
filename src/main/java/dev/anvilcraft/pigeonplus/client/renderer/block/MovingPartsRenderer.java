package dev.anvilcraft.pigeonplus.client.renderer.block;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.dubhe.anvilcraft.client.selection.ModelSelectionRenderer;
import dev.dubhe.anvilcraft.client.support.FeatureRendererSupport;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** 活动部件共用拾取和绘制的模型姿态，提交时只访问已提取的模型。 */
public abstract class MovingPartsRenderer<T extends BlockEntity>
    implements BlockEntityRenderer<T, MovingPartsRenderer.State>, ModelSelectionRenderer<T> {
    public static final class State extends BlockEntityRenderState {
        private final List<Part> parts = new ArrayList<>(2);
    }

    private record Part(BlockModelRenderState model, Matrix4f transform) {
    }

    /** 同一组模型及局部变换分别用于构建拾取几何和绘制快照。 */
    @FunctionalInterface
    interface Parts {
        void add(StandaloneModelKey<BlockStateModel> key, PoseStack pose);
    }

    abstract void collect(T entity, float partialTick, PoseStack pose, Parts parts);

    @Override
    public void collectSelectionModels(T entity, float partialTick, PoseStack pose, ModelConsumer consumer) {
        collect(entity, partialTick, pose, consumer::accept);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T entity, State state, float partialTick, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, camera, breaking);
        state.parts.clear();
        collect(entity, partialTick, new PoseStack(), (key, pose) -> state.parts.add(
            new Part(FeatureRendererSupport.initialize(key, entity), new Matrix4f(pose.last().pose()))));
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (Part part : state.parts) {
            pose.pushPose();
            pose.mulPose(part.transform());
            part.model().submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
