package dev.anvilcraft.pigeonplus.client.renderer;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.CompactVectorArray;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil;
import dev.anvilcraft.pigeonplus.util.NozzleOcclusion;
import dev.dubhe.anvilcraft.integration.iris.IrisState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

/** 改进透明度下按喷焰深度参与分层合成，其余模式在世界渲染结束后绘制。 */
@EventBusSubscriber(modid = AnvilCraftPigeonPlus.MOD_ID, value = Dist.CLIENT)
public final class NozzleExhaustRenderer {
    private static final float SCALE = NozzleExhaustUtil.JET_SCALE;
    public static final int RENDER_LENGTH = NozzleExhaustUtil.JET_RENDER_LENGTH;
    public static final float IGNITION_RADIUS = 3.6F;
    public static final float RUNNING_RADIUS = NozzleOcclusion.RUNNING_RADIUS;
    public static final double ORIGIN_OFFSET = NozzleOcclusion.ORIGIN_OFFSET;
    // 顶点编号的低三位分别表示三个轴上的端点。
    private static final int[][] FACES = {
        {0, 4, 6, 2}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 2, 3, 1}, {4, 5, 7, 6}
    };
    // Iris 按布局识别并扩展实体顶点。将 UV0 放在颜色前，保留喷焰自定义的索引与视点编码。
    private static final VertexFormat VOLUME_FORMAT = VertexFormat.builder(0)
        .addAttribute("Position", GpuFormat.RGB32_FLOAT)
        .addAttribute("UV0", GpuFormat.RG32_FLOAT)
        .addAttribute("Color", GpuFormat.RGBA8_UNORM)
        .addAttribute("UV1", GpuFormat.RG16_SINT)
        .addAttribute("UV2", GpuFormat.RG16_SINT)
        .addAttribute("Normal", GpuFormat.RGBA8_SNORM)
        .build();
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
        .withLocation(AnvilCraftPigeonPlus.of("pipeline/nozzle_volume"))
        .withVertexShader(AnvilCraftPigeonPlus.of("core/nozzle_volume"))
        .withFragmentShader(AnvilCraftPigeonPlus.of("core/nozzle_volume"))
        .withVertexBinding(0, VOLUME_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withBindGroupLayout(BindGroupLayout.builder()
            .withUniform("NozzleFrame", UniformType.UNIFORM_BUFFER)
            .withUniform("SceneDepth", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("SceneColor", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("JetDepth", UniformType.COMBINED_IMAGE_SAMPLER)
            .build())
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withDepthStencilState(Optional.empty())
        .withCull(false)
        .build();
    private static final RenderPipeline VOLUME_LAYER = PIPELINE.toBuilder()
        .withLocation(AnvilCraftPigeonPlus.of("pipeline/nozzle_volume_layer"))
        .withShaderDefine("VOLUME_DEPTH")
        .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, true))
        .build();
    private static final RenderPipeline VOLUME_BOUNDS = RenderPipeline.builder(RenderPipelines.OIT_DEPTH_BOUNDS_SNIPPET)
        .withLocation(AnvilCraftPigeonPlus.of("pipeline/nozzle_depth_bounds"))
        .withVertexShader("core/screentriangle")
        .withFragmentShader(AnvilCraftPigeonPlus.of("core/nozzle_depth_bounds"))
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withBindGroupLayout(BindGroupLayouts.IN_SAMPLER_IN_DEPTH_SAMPLER)
        .withBindGroupLayout(BindGroupLayout.builder()
            .withUniform("OpaqueDepth", UniformType.COMBINED_IMAGE_SAMPLER)
            .build())
        .build();
    private static final NozzleExhaustRenderer FRAME = new NozzleExhaustRenderer();
    private final List<VolumeBatch> batches = new ArrayList<>();
    private final Vector3f eyeOffset = new Vector3f();
    private final Vector3f localEye = new Vector3f();
    private final Matrix4f viewProjection = new Matrix4f();
    private final Matrix4f inverse = new Matrix4f();
    private final NozzleSceneRegion region = new NozzleSceneRegion();
    private @Nullable TextureTarget scene;
    private NozzleSceneRegion.@Nullable Rect layerArea;
    private @Nullable TextureTarget opaqueDepth;
    private int batchIndex;
    private float depthScale;
    private float depthOffset;
    private boolean pending;

    private NozzleExhaustRenderer() {
    }

    public record Jet(float time, BlockPos pos, BlockPos outlet, Direction facing, NozzleExhaustUtil.JetPropellant propellant,
                      float ignition, float shutdown, float length, float[] mask, int xShift, int zShift) {
    }

    public record RocketJet(float time, NozzleExhaustUtil.JetPropellant propellant, float ignition, float power,
                            float length, float[] mask, int xShift, int zShift, float heightOffset) {
    }

    @SubscribeEvent
    public static void register(RegisterRenderPipelinesEvent event) {
        event.registerStaticPipeline(PIPELINE, RenderPassLayouts.COLOR_ONLY);
        event.registerStaticPipeline(VOLUME_LAYER, RenderPassLayouts.COLOR_DEPTH);
        event.registerStaticPipeline(VOLUME_BOUNDS, OitStage.DEPTH_BOUNDS.subpass());
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        FRAME.release();
    }

    @SubscribeEvent
    public static void shutdown(GameShuttingDownEvent event) {
        FRAME.release();
    }

    private void release() {
        batches.forEach(VolumeBatch::close);
        batches.clear();
        layerArea = null;
        releaseTargets();
        batchIndex = 0;
        pending = false;
    }

    private void releaseTargets() {
        if (scene != null) {
            scene.destroyBuffers();
            scene = null;
        }
        if (opaqueDepth != null) {
            opaqueDepth.destroyBuffers();
            opaqueDepth = null;
        }
    }

    public static void beginFrame(Matrix4f projection) {
        FRAME.viewProjection.set(projection);
        FRAME.layerArea = null;
    }

    public static boolean drawBeforeGlass() {
        return FRAME.pending && !IrisState.isShaderEnabled() && !IrisState.isRenderingShadows();
    }

    public static void drawClassicVolume() {
        FRAME.draw(Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState.fogData, false);
    }

    public static void prepareTransparency() {
        if (!FRAME.pending || IrisState.isRenderingShadows()) {
            return;
        }
        var renderer = Minecraft.getInstance().gameRenderer;
        FRAME.draw(renderer.gameRenderState().levelRenderState.cameraRenderState.fogData, true);
        var area = FRAME.layerArea;
        if (area == null) {
            return;
        }
        var main = renderer.mainRenderTarget();
        // 透明通道正在使用主深度附件，采样时必须使用通道开始前的副本。
        if (FRAME.opaqueDepth == null) {
            FRAME.opaqueDepth = new TextureTarget("Nozzle opaque depth", main.width, main.height, null, GpuFormat.D32_FLOAT);
        }
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
            Objects.requireNonNull(main.getDepthTexture()), Objects.requireNonNull(FRAME.opaqueDepth.getDepthTexture()),
            0, area.x(), area.y(), area.x(), area.y(), area.width(), area.height());
    }

    // 原版云层合成使用预乘颜色和逐像素深度，三个透明阶段可以共用一次体积采样结果。
    @SubscribeEvent
    public static void compositeVolume(RenderLevelStageEvent.OitTranslucent event) {
        var layer = FRAME.scene;
        var area = FRAME.layerArea;
        if (area == null || layer == null || IrisState.isRenderingShadows()) {
            return;
        }
        var pass = event.getRenderPass();
        var nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        var stage = event.getOitStage();
        var pipeline = stage == OitStage.DEPTH_BOUNDS ? VOLUME_BOUNDS : RenderPipelines.blitClouds(stage);
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
        if (stage == OitStage.DEPTH_BOUNDS) {
            var opaque = Objects.requireNonNull(FRAME.opaqueDepth);
            pass.setUniform("OpaqueDepth", Objects.requireNonNull(opaque.getDepthTextureView()), nearest);
        }
        pass.setUniform("InSampler", Objects.requireNonNull(layer.getColorTextureView()), nearest);
        pass.setUniform("InDepthSampler", Objects.requireNonNull(layer.getDepthTextureView()), nearest);
        pass.enableScissor(area.x(), area.y(), area.width(), area.height());
        try {
            pass.draw(3, 1, 0, 0);
        } finally {
            pass.disableScissor();
        }
    }

    public static void finishFrame(RenderLevelStageEvent.AfterLevel event) {
        if (FRAME.pending && !IrisState.isRenderingShadows()) {
            FRAME.draw(event.getLevelRenderState().cameraRenderState.fogData, false);
        }
    }

    private void draw(FogData fog, boolean improved) {
        try {
            drawBatches(fog, improved);
        } finally {
            for (int i = 0; i <= batchIndex; i++) {
                batches.get(i).reset();
            }
            pending = false;
            batchIndex = 0;
        }
    }

    private void drawBatches(FogData fog, boolean improved) {
        RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        var area = region.pixels(target.width, target.height);
        if (area.width() <= 0 || area.height() <= 0) {
            return;
        }
        if (scene == null || scene.width != target.width || scene.height != target.height
            || improved != (scene.getDepthTexture() != null)) {
            releaseTargets();
            scene = new TextureTarget("Nozzle scene", target.width, target.height, GpuFormat.RGBA8_UNORM,
                improved ? GpuFormat.D32_FLOAT : null);
        }
        var depth = Objects.requireNonNull(target.getDepthTextureView());
        var device = RenderSystem.getDevice();
        if (!improved) {
            device.createCommandEncoder().copyTextureToTexture(Objects.requireNonNull(target.getColorTexture()),
                Objects.requireNonNull(scene.getColorTexture()), 0, area.x(), area.y(), area.x(), area.y(), area.width(), area.height());
        }
        var background = Objects.requireNonNull((improved ? target : scene).getColorTextureView());
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.calloc(96);
            viewProjection.get(0, data);
            data.putFloat(64, fog.renderDistanceStart).putFloat(68, fog.renderDistanceEnd);
            data.putFloat(72, fog.environmentalStart).putFloat(76, fog.environmentalEnd);
            data.putFloat(80, depthScale).putFloat(84, depthOffset);
            try (GpuBuffer frame = device.createBuffer(() -> "Nozzle frame", GpuBuffer.USAGE_UNIFORM, data)) {
                for (int i = 0; i <= batchIndex; i++) {
                    batches.get(i).draw(improved ? scene : target, background, depth, frame, improved, i == 0);
                }
                layerArea = improved ? area : null;
            }
        }
    }

    private VolumeBatch batchFor(int pixels) {
        if (batchIndex < batches.size() && batches.get(batchIndex).maskSize + pixels > VolumeBatch.CAPACITY) {
            batchIndex++;
        }
        if (batchIndex == batches.size()) {
            batches.add(new VolumeBatch());
        }
        return batches.get(batchIndex);
    }

    public static void render(PoseStack poseStack, Jet jet, CameraRenderState camera) {
        BlockPos pos = jet.pos();
        int progress = Math.round(jet.ignition() * 255) | (Math.round(jet.shutdown() * 127) << 8);
        poseStack.pushPose();
        poseStack.translate(jet.outlet().getX() - pos.getX() + 0.5, jet.outlet().getY() - pos.getY() + 0.5,
            jet.outlet().getZ() - pos.getZ() + 0.5);
        drawJet(poseStack, jet.time() + (pos.hashCode() & 255), jet.facing(), jet.propellant(),
            progress, jet.length(), jet.mask(), jet.xShift(), jet.zShift(), 0f, RENDER_LENGTH, camera);
        poseStack.popPose();
    }

    public static void renderRocket(PoseStack poseStack, RocketJet jet, CameraRenderState camera) {
        // 固定喷管使用高七位记录关机进度。移动喷管用符号位区分，复用这七位传递油门响应。
        int response = Math.round(jet.power() * 127);
        if (response <= 0) {
            return;
        }
        int progress = 0x8000 | (response << 8) | Math.round(jet.ignition() * 255);
        drawJet(poseStack, jet.time(), Direction.DOWN, jet.propellant(), progress, jet.length(), jet.mask(),
            jet.xShift(), jet.zShift(), jet.heightOffset(), NozzleExhaustUtil.rocketLength(response / 127f), camera);
    }

    private static void drawJet(
        PoseStack poseStack, float clock, Direction facing, NozzleExhaustUtil.JetPropellant propellant,
        int progress, float occlusionLength, float[] mask, int xShift, int zShift,
        float heightOffset, float maxLength, CameraRenderState camera
    ) {
        float length = Math.min(occlusionLength + heightOffset, maxLength) / SCALE;
        if (length < 0.001F || IrisState.isRenderingShadows()) {
            return;
        }
        NozzleExhaustRenderer volume = FRAME;
        poseStack.pushPose();
        poseStack.rotate(facing.getRotation());
        poseStack.translate(0, ORIGIN_OFFSET, 0);
        poseStack.scale(SCALE, SCALE, SCALE);
        PoseStack.Pose pose = poseStack.last();
        if (!volume.pending) {
            volume.region.reset();
            volume.viewProjection.mul(camera.viewRotationMatrix);
            // 逆矩阵第三列给出实际投影中心，第四行将反向深度转换为齐次坐标 w。
            Matrix4f inverse = volume.viewProjection.invert(volume.inverse);
            float scale = 1 / inverse.m23();
            volume.eyeOffset.set(inverse.m20(), inverse.m21(), inverse.m22()).mul(scale);
            boolean zeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
            volume.depthScale = inverse.m23() * (zeroToOne ? 1 : 2);
            volume.depthOffset = inverse.m33() - (zeroToOne ? 0 : inverse.m23());
            volume.pending = true;
        }
        Vector3f eye = volume.inverse.set(pose.pose()).invert().transformPosition(volume.eyeOffset, volume.localEye);
        float radius = (progress & 255) < 255 ? IGNITION_RADIUS : RUNNING_RADIUS;
        volume.region.include(volume.viewProjection, pose.pose(), radius, length);
        // 近裁剪面可能切进入口面，靠近喷流时改用出口面覆盖整条视线。
        boolean useExit = Math.abs(eye.x) <= radius + 1 && Math.abs(eye.z) <= radius + 1
            && eye.y >= -1 && eye.y <= length + 1;
        VolumeBatch batch = volume.batchFor(mask.length);
        VertexConsumer buffer = batch.vertices();
        // 低三位留给角点，接着的 14 位可寻址整个 2048×2048 批次。两个方向各占三位。
        int maskData = (batch.appendMask(mask, heightOffset) << 3) | (xShift << 17) | (zShift << 20);
        int fuel = switch (propellant) {
            case METHANE -> 0;
            case KEROSENE -> 1;
            case HYDROGEN -> 2;
        };
        int material = ((int) Math.sqrt(mask.length) / 16 << 2) | fuel;
        int eyeX = fixed(eye.x);
        int eyeY = fixed(eye.y);
        int eyeZ = fixed(eye.z);
        for (int face = 0; face < FACES.length; face++) {
            int axis = face / 2;
            float min = axis == 1 ? 0 : -radius;
            float max = axis == 1 ? length : radius;
            float side = (face & 1) == 0 ? min - eye.get(axis) : eye.get(axis) - max;
            if (useExit ? side >= 0 : side <= 0) {
                continue;
            }
            for (int corner : FACES[face]) {
                int x = corner & 1;
                int y = (corner >> 1) & 1;
                int z = (corner >> 2) & 1;
                int packed = maskData | corner;
                buffer.addVertex(pose, (2 * x - 1) * radius, y * length, (2 * z - 1) * radius)
                    .setColor(packed & 255, (packed >> 8) & 255, packed >> 16, material)
                    .setUv(clock, useExit ? -length : length)
                    .setUv1(eyeX, eyeY)
                    .setUv2(eyeZ, progress)
                    // 利用法线分量保留视点坐标量化后的余数。
                    .setNormal(eye.x * 128 - 2 * eyeX, eye.y * 128 - 2 * eyeY, eye.z * 128 - 2 * eyeZ);
            }
        }
        poseStack.popPose();
    }

    private static int fixed(float value) {
        return Math.clamp(Math.round(value * 64), -32768, 32767);
    }

    private static final class VolumeBatch implements AutoCloseable {
        // 每张遮挡图最多使用 2048 行，以便同一批次在不同显卡上使用相同的寻址范围。
        private static final int MASK_WIDTH = 2048;
        private static final int CAPACITY = MASK_WIDTH * MASK_WIDTH;
        private final ByteBufferBuilder storage = new ByteBufferBuilder(4096);
        private final ByteBufferBuilder indices = new ByteBufferBuilder(1024);
        private @Nullable BufferBuilder builder;
        private @Nullable GpuTextureView maskView;
        private float[] masks = new float[MASK_WIDTH];
        private int maskSize;
        private int maskHeight;
        private boolean dirty;

        private VertexConsumer vertices() {
            if (builder == null) {
                builder = new BufferBuilder(storage, PrimitiveTopology.QUADS, VOLUME_FORMAT);
            }
            return builder;
        }

        private void reset() {
            maskSize = 0;
            builder = null;
            storage.clear();
            indices.clear();
        }

        private int appendMask(float[] mask, float heightOffset) {
            int offset = maskSize;
            maskSize += mask.length;
            if (maskSize > masks.length) {
                int size = Math.max(masks.length * 2, Math.ceilDiv(maskSize, MASK_WIDTH) * MASK_WIDTH);
                masks = Arrays.copyOf(masks, Math.min(CAPACITY, size));
            }
            if (heightOffset != 0 && mask.length > 0) {
                // 遮挡缓存相对于整数出口格，向上移动会增加喷口到每个碰撞面的距离。
                for (int i = 0; i < mask.length; i++) {
                    masks[offset + i] = mask[i] + heightOffset;
                }
                dirty = true;
            } else if (!Arrays.equals(masks, offset, maskSize, mask, 0, mask.length)) {
                System.arraycopy(mask, 0, masks, offset, mask.length);
                dirty = true;
            }
            return offset / 256;
        }

        private GpuTextureView uploadMasks() {
            int rows = Math.max(1, Math.ceilDiv(maskSize, MASK_WIDTH));
            var device = RenderSystem.getDevice();
            if (maskView == null || maskHeight < rows) {
                closeMask();
                maskHeight = masks.length / MASK_WIDTH;
                maskView = device.createTextureView(device.createTexture("Nozzle occlusion",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.R32_FLOAT, MASK_WIDTH, maskHeight, 1, 1));
                dirty = true;
            }
            if (dirty) {
                ByteBuffer upload = MemoryUtil.memAlloc(rows * MASK_WIDTH * Float.BYTES);
                try {
                    upload.asFloatBuffer().put(masks, 0, rows * MASK_WIDTH);
                    device.createCommandEncoder().writeToTexture(maskView.texture(), upload, 0, 0, 0, 0, MASK_WIDTH, rows);
                    dirty = false;
                } finally {
                    MemoryUtil.memFree(upload);
                }
            }
            return maskView;
        }

        private void draw(RenderTarget target, GpuTextureView background, GpuTextureView depth, GpuBuffer frame,
                          boolean improved, boolean first) {
            var device = RenderSystem.getDevice();
            var masks = uploadMasks();
            var nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
            var linear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            try (MeshData mesh = Objects.requireNonNull(builder).buildOrThrow()) {
                var draw = mesh.drawState();
                var centers = new CompactVectorArray(draw.vertexCount() / 4);
                MeshData.decodeQuadCentroids(mesh.vertexBuffer(), draw.vertexCount(), VOLUME_FORMAT, centers, 0);
                var sort = new MeshData.SortState(centers, draw.indexType());
                try (var sorted = Objects.requireNonNull(sort.buildSortedIndexBuffer(indices, VertexSorting.DISTANCE_TO_ORIGIN));
                     var vertices = device.createBuffer(() -> "Nozzle vertices", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
                     var order = device.createBuffer(() -> "Nozzle indices", GpuBuffer.USAGE_INDEX, sorted.byteBuffer());
                     var pass = improved
                         ? device.createCommandEncoder().createRenderPass(() -> "Nozzle layer", RenderPassLayouts.COLOR_DEPTH,
                             Objects.requireNonNull(target.getColorTextureView()), first ? Optional.of(LevelRenderer.ZERO_CLEAR_COLOR) : Optional.empty(),
                             Objects.requireNonNull(target.getDepthTextureView()), first ? OptionalDouble.of(0) : OptionalDouble.empty())
                         : device.createCommandEncoder().createRenderPass(() -> "Nozzle volume", RenderPassLayouts.COLOR_ONLY,
                             Objects.requireNonNull(target.getColorTextureView()), Optional.empty())) {
                    pass.setPipeline(RenderSystem.getCompiledPipeline(improved ? VOLUME_LAYER : PIPELINE, pass.activeSubpass()));
                    pass.setUniform("NozzleFrame", frame);
                    pass.setUniform("SceneDepth", depth, nearest);
                    pass.setUniform("SceneColor", background, linear);
                    pass.setUniform("JetDepth", masks, nearest);
                    pass.setVertexBuffer(0, vertices.slice());
                    pass.setIndexBuffer(order, draw.indexType());
                    pass.drawIndexed(draw.indexCount(), 1, 0, 0, 0);
                }
            }
        }

        private void closeMask() {
            if (maskView != null) {
                var texture = maskView.texture();
                maskView.close();
                texture.close();
                maskView = null;
            }
        }

        @Override
        public void close() {
            storage.close();
            indices.close();
            closeMask();
        }
    }
}
