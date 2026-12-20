package dev.anvilcraft.pigeonplus.client.renderer;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.CompactVectorArray;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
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
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.fog.FogData;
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

/** 世界合成结束后按场景深度裁剪体积喷焰，所有喷管共用同一份背景颜色。 */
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
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
        .withLocation(AnvilCraftPigeonPlus.of("pipeline/nozzle_volume"))
        .withVertexShader(AnvilCraftPigeonPlus.of("core/nozzle_volume"))
        .withFragmentShader(AnvilCraftPigeonPlus.of("core/nozzle_volume"))
        .withVertexBinding(0, DefaultVertexFormat.ENTITY)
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
    private static final NozzleExhaustRenderer FRAME = new NozzleExhaustRenderer();
    private final List<VolumeBatch> batches = new ArrayList<>();
    private final Vector3f eyeOffset = new Vector3f();
    private final Vector3f localEye = new Vector3f();
    private final Matrix4f viewProjection = new Matrix4f();
    private final Matrix4f inverse = new Matrix4f();
    private final NozzleSceneRegion region = new NozzleSceneRegion();
    private @Nullable TextureTarget scene;
    private int batchIndex;
    private float depthScale;
    private float depthOffset;
    private boolean pending;

    private NozzleExhaustRenderer() {
    }

    public record Jet(float time, BlockPos pos, BlockPos outlet, Direction facing, Propellant propellant,
                      float ignition, float shutdown, float length, float[] mask, int xShift, int zShift) {
    }

    @SubscribeEvent
    public static void register(RegisterRenderPipelinesEvent event) {
        event.registerStaticPipeline(PIPELINE, RenderPassLayouts.COLOR_ONLY);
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
        if (scene != null) {
            scene.destroyBuffers();
            scene = null;
        }
        batchIndex = 0;
        pending = false;
    }

    public static void beginFrame(Matrix4f projection) {
        FRAME.viewProjection.set(projection);
    }

    public static void finishFrame(RenderLevelStageEvent.AfterLevel event) {
        if (!FRAME.pending || IrisState.isRenderingShadows()) {
            return;
        }
        try {
            FRAME.draw(event.getLevelRenderState().cameraRenderState.fogData);
        } finally {
            for (int i = 0; i <= FRAME.batchIndex; i++) {
                FRAME.batches.get(i).reset();
            }
            FRAME.pending = false;
            FRAME.batchIndex = 0;
        }
    }

    private void draw(FogData fog) {
        RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        var area = region.pixels(target.width, target.height);
        if (area.width() <= 0 || area.height() <= 0) {
            return;
        }
        if (scene == null || scene.width != target.width || scene.height != target.height) {
            if (scene != null) {
                scene.destroyBuffers();
            }
            scene = new TextureTarget("Nozzle refraction", target.width, target.height, GpuFormat.RGBA8_UNORM, null);
        }
        var device = RenderSystem.getDevice();
        // 仅写颜色附件，深度纹理可以直接采样，不会与正在写入的附件冲突。
        device.createCommandEncoder().copyTextureToTexture(Objects.requireNonNull(target.getColorTexture()),
            Objects.requireNonNull(scene.getColorTexture()), 0, area.x(), area.y(), area.x(), area.y(), area.width(), area.height());
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.calloc(96);
            viewProjection.get(0, data);
            data.putFloat(64, fog.renderDistanceStart).putFloat(68, fog.renderDistanceEnd);
            data.putFloat(72, fog.environmentalStart).putFloat(76, fog.environmentalEnd);
            data.putFloat(80, depthScale).putFloat(84, depthOffset);
            try (GpuBuffer frame = device.createBuffer(() -> "Nozzle frame", GpuBuffer.USAGE_UNIFORM, data)) {
                for (int i = 0; i <= batchIndex; i++) {
                    batches.get(i).draw(target, Objects.requireNonNull(scene.getColorTextureView()), frame);
                }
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
        float length = Math.min(jet.length() / SCALE, NozzleExhaustUtil.JET_VISUAL_HEIGHT);
        if (length < 0.001F || IrisState.isRenderingShadows()) {
            return;
        }
        NozzleExhaustRenderer volume = FRAME;
        float[] mask = jet.mask();
        BlockPos pos = jet.pos();
        poseStack.pushPose();
        poseStack.translate(jet.outlet().getX() - pos.getX() + 0.5, jet.outlet().getY() - pos.getY() + 0.5,
            jet.outlet().getZ() - pos.getZ() + 0.5);
        poseStack.rotate(jet.facing().getRotation());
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
        float clock = jet.time() + (pos.hashCode() & 255);
        int progress = Math.round(jet.ignition() * 255) | (Math.round(jet.shutdown() * 127) << 8);
        float radius = (progress & 255) < 255 ? IGNITION_RADIUS : RUNNING_RADIUS;
        volume.region.include(volume.viewProjection, pose.pose(), radius, length);
        // 近裁剪面可能切进入口面，靠近喷流时改用出口面覆盖整条视线。
        boolean useExit = Math.abs(eye.x) <= radius + 1 && Math.abs(eye.z) <= radius + 1
            && eye.y >= -1 && eye.y <= length + 1;
        VolumeBatch batch = volume.batchFor(mask.length);
        VertexConsumer buffer = batch.vertices();
        // 低三位留给角点，接着的 14 位可寻址整个 2048×2048 批次。两个方向各占三位。
        int maskData = (batch.appendMask(mask) << 3) | (jet.xShift() << 17) | (jet.zShift() << 20);
        int material = ((int) Math.sqrt(mask.length) / 16 << 2) | jet.propellant().id;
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

    public enum Propellant {
        METHANE(0), KEROSENE(1), HYDROGEN(2);

        private final int id;

        Propellant(int id) {
            this.id = id;
        }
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
                builder = new BufferBuilder(storage, PrimitiveTopology.QUADS, DefaultVertexFormat.ENTITY);
            }
            return builder;
        }

        private void reset() {
            maskSize = 0;
            builder = null;
            storage.clear();
            indices.clear();
        }

        private int appendMask(float[] mask) {
            int offset = maskSize;
            maskSize += mask.length;
            if (maskSize > masks.length) {
                int size = Math.max(masks.length * 2, Math.ceilDiv(maskSize, MASK_WIDTH) * MASK_WIDTH);
                masks = Arrays.copyOf(masks, Math.min(CAPACITY, size));
            }
            if (!Arrays.equals(masks, offset, maskSize, mask, 0, mask.length)) {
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

        private void draw(RenderTarget target, GpuTextureView background, GpuBuffer frame) {
            var device = RenderSystem.getDevice();
            var masks = uploadMasks();
            var nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
            var linear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            try (MeshData mesh = Objects.requireNonNull(builder).buildOrThrow()) {
                var draw = mesh.drawState();
                var centers = new CompactVectorArray(draw.vertexCount() / 4);
                MeshData.decodeQuadCentroids(mesh.vertexBuffer(), draw.vertexCount(), DefaultVertexFormat.ENTITY, centers, 0);
                var sort = new MeshData.SortState(centers, draw.indexType());
                try (var sorted = Objects.requireNonNull(sort.buildSortedIndexBuffer(indices, VertexSorting.DISTANCE_TO_ORIGIN));
                     var vertices = device.createBuffer(() -> "Nozzle vertices", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
                     var order = device.createBuffer(() -> "Nozzle indices", GpuBuffer.USAGE_INDEX, sorted.byteBuffer());
                     var pass = device.createCommandEncoder().createRenderPass(() -> "Nozzle volume", RenderPassLayouts.COLOR_ONLY,
                         Objects.requireNonNull(target.getColorTextureView()), Optional.empty())) {
                    pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, pass.activeSubpass()));
                    pass.setUniform("NozzleFrame", frame);
                    pass.setUniform("SceneDepth", Objects.requireNonNull(target.getDepthTextureView()), nearest);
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
