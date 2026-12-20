package dev.anvilcraft.pigeonplus.client.renderer;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil;
import dev.anvilcraft.pigeonplus.util.NozzleOcclusion;
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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
    private static final boolean IRIS_LOADED = ModList.get().isLoaded("iris");
    private static @Nullable VolumeShader shader;

    private NozzleExhaustRenderer() {
    }

    /** 喷流最远显示到玩家的有效视距，环境雾可以进一步缩短可见范围。 */
    public static float fogEnd() {
        return Math.min(Minecraft.getInstance().options.getEffectiveRenderDistance() * 16, RenderSystem.getShaderFogEnd());
    }

    public static void finishFrame(Matrix4f view) {
        VolumeShader volume = shader;
        if (volume == null || !volume.pending) {
            return;
        }
        // 等世界和光影合成完成后再采样场景，此时需要恢复相机旋转。
        var matrices = RenderSystem.getModelViewStack();
        ShaderInstance previousShader = RenderSystem.getShader();
        boolean depthTest = GL30.glIsEnabled(GL30.GL_DEPTH_TEST);
        int depthFunction = GL30.glGetInteger(GL30.GL_DEPTH_FUNC);
        matrices.pushMatrix();
        try {
            matrices.mul(view);
            RenderSystem.applyModelViewMatrix();
            int lastBatch = volume.batchIndex;
            for (int i = 0; i <= lastBatch; i++) {
                volume.batchIndex = i;
                volume.batches.get(i).deferred.endBatch(VolumeType.INSTANCE);
            }
        } finally {
            volume.pending = false;
            volume.batchIndex = 0;
            for (VolumeBatch batch : volume.batches) {
                batch.maskSize = 0;
            }
            RenderSystem.setShader(() -> previousShader);
            RenderSystem.depthFunc(depthFunction);
            if (depthTest) {
                RenderSystem.enableDepthTest();
            } else {
                RenderSystem.disableDepthTest();
            }
            matrices.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }

    public static void registerShader(RegisterShadersEvent event) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(AnvilCraftPigeonPlus.MOD_ID, "nozzle_volume");
        try {
            var volume = new VolumeShader(event, id);
            event.registerShader(volume, loaded -> shader = volume);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static void render(
        PoseStack poseStack, float time, Direction facing, NozzleExhaustUtil.JetPropellant propellant,
        float ignition, float shutdown, NozzleOcclusion occlusion
    ) {
        int progress = Math.round(ignition * 255) | (Math.round(shutdown * 127) << 8);
        draw(poseStack, time, facing, propellant, progress, occlusion, 0, RENDER_LENGTH);
    }

    public static void renderRocket(
        PoseStack poseStack, float time, NozzleExhaustUtil.JetPropellant propellant, float ignition,
        float power, NozzleOcclusion occlusion, float heightOffset
    ) {
        // 固定喷管使用高七位记录关机进度。移动喷管用符号位区分，复用这七位传递油门响应。
        int response = Math.round(power * 127);
        if (response <= 0) {
            return;
        }
        int progress = 0x8000 | (response << 8) | Math.round(ignition * 255);
        draw(poseStack, time, Direction.DOWN, propellant, progress, occlusion, heightOffset,
            NozzleExhaustUtil.rocketLength(response / 127f));
    }

    private static void draw(
        PoseStack poseStack, float clock, Direction facing, NozzleExhaustUtil.JetPropellant propellant,
        int progress, NozzleOcclusion occlusion, float heightOffset, float maxLength
    ) {
        float length = Math.min(occlusion.length() + heightOffset, maxLength) / SCALE;
        float[] mask = occlusion.mask();
        VolumeShader volume = shader;
        if (volume == null || length < 0.001F) {
            return;
        }
        if (IRIS_LOADED && IrisApi.getInstance().isRenderingShadowPass()) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.mulPose(facing.getRotation());
        poseStack.translate(0, ORIGIN_OFFSET, 0);
        poseStack.scale(SCALE, SCALE, SCALE);
        PoseStack.Pose pose = poseStack.last();
        if (!volume.pending) {
            volume.region.reset();
            volume.viewProjection.set(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix());
            // 行走晃动会平移投影中心。逆矩阵的第三列给出该中心的齐次坐标。
            Matrix4f inverse = volume.viewProjection.invert(volume.inverse);
            float scale = 1 / inverse.m23();
            volume.eyeOffset.set(inverse.m20(), inverse.m21(), inverse.m22()).mul(scale);
            volume.safeGetUniform("DepthToW").set(scale, inverse.m33() * scale);
        }
        Vector3f eye = volume.inverse.set(pose.pose()).invert().transformPosition(volume.eyeOffset, volume.localEye);
        float radius = (progress & 255) < 255 ? IGNITION_RADIUS : RUNNING_RADIUS;
        volume.region.include(volume.viewProjection, pose.pose(), radius, length);
        // 近裁剪面可能切进入口面，靠近喷流时改用出口面覆盖整条视线。
        boolean useExit = Math.abs(eye.x) <= radius + 1 && Math.abs(eye.z) <= radius + 1
            && eye.y >= -1 && eye.y <= length + 1;
        VolumeBatch batch = volume.batchFor(mask.length);
        VertexConsumer buffer = batch.deferred.getBuffer(VolumeType.INSTANCE);
        if (!volume.pending) {
            // 世界绘制结束时原版会关闭雾效，延迟合成需要保留地形阶段的参数。
            float end = fogEnd();
            float start = RenderSystem.getShaderFogStart();
            if (start >= end) {
                start = end - Mth.clamp(end / 10, 4, 64);
            }
            volume.safeGetUniform("TerrainFog").set(start, end, RenderSystem.getShaderFogShape().getIndex());
            volume.pending = true;
        }
        // 低三位留给角点，接着的 14 位可寻址整个 2048×2048 批次。两个方向各占三位。
        int maskData = (batch.appendMask(mask, heightOffset) << 3) | (occlusion.xShift() << 17) | (occlusion.zShift() << 20);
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
        return Mth.clamp(Math.round(value * 64), -32768, 32767);
    }

    private static final class VolumeBatch implements AutoCloseable {
        // 每张遮挡图最多使用 2048 行，以便同一批次在不同显卡上使用相同的寻址范围。
        private static final int MASK_WIDTH = 2048;
        private static final int CAPACITY = MASK_WIDTH * MASK_WIDTH;
        private final ByteBufferBuilder storage = new ByteBufferBuilder(4096);
        private final MultiBufferSource.BufferSource deferred = MultiBufferSource.immediate(storage);
        private final int maskTexture = GlStateManager._genTexture();
        private float[] masks = new float[MASK_WIDTH];
        private int maskSize;
        private int maskHeight;
        private boolean dirty;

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

        private void uploadMasks() {
            if (!dirty && maskHeight > 0) {
                return;
            }
            int rows = Math.ceilDiv(maskSize, MASK_WIDTH);
            GlStateManager._bindTexture(maskTexture);
            if (maskHeight == 0 || rows > maskHeight) {
                maskHeight = masks.length / MASK_WIDTH;
                GL30.glTexParameteri(GL30.GL_TEXTURE_2D, GL30.GL_TEXTURE_MIN_FILTER, GL30.GL_NEAREST);
                GL30.glTexParameteri(GL30.GL_TEXTURE_2D, GL30.GL_TEXTURE_MAG_FILTER, GL30.GL_NEAREST);
                GL30.glTexImage2D(GL30.GL_TEXTURE_2D, 0, GL30.GL_R32F, MASK_WIDTH, maskHeight, 0, GL30.GL_RED, GL30.GL_FLOAT, masks);
            } else {
                GL30.glTexSubImage2D(GL30.GL_TEXTURE_2D, 0, 0, 0, MASK_WIDTH, rows, GL30.GL_RED, GL30.GL_FLOAT, masks);
            }
            dirty = false;
        }

        @Override
        public void close() {
            storage.close();
            GlStateManager._deleteTexture(maskTexture);
        }
    }

    private static final class VolumeShader extends ShaderInstance {
        private final List<VolumeBatch> batches = new ArrayList<>();
        private final Vector3f eyeOffset = new Vector3f();
        private final Vector3f localEye = new Vector3f();
        private final Matrix4f viewProjection = new Matrix4f();
        private final Matrix4f inverse = new Matrix4f();
        private final NozzleSceneRegion region = new NozzleSceneRegion();
        private int batchIndex;
        private boolean pending;
        private final int depthTexture = GlStateManager._genTexture();
        private final int colorTexture = GlStateManager._genTexture();
        private int width;
        private int height;

        private VolumeShader(RegisterShadersEvent event, ResourceLocation id) throws IOException {
            super(event.getResourceProvider(), id, DefaultVertexFormat.NEW_ENTITY);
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

        @Override
        public void apply() {
            VolumeBatch batch = batches.get(batchIndex);
            int previous = GL30.glGetInteger(GL30.GL_TEXTURE_BINDING_2D);
            try {
                if (batchIndex == 0) {
                    copySceneTextures();
                }
                batch.uploadMasks();
            } finally {
                GlStateManager._bindTexture(previous);
            }
            setSampler("SceneDepth", depthTexture);
            setSampler("SceneColor", colorTexture);
            setSampler("JetDepth", batch.maskTexture);
            super.apply();
        }

        // 同帧的喷焰共用场景深度和颜色，供遮挡裁剪与热折射采样。
        private void copySceneTextures() {
            var target = Minecraft.getInstance().getMainRenderTarget();
            boolean resize = width != target.width || height != target.height;
            int read = GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            try {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, target.frameBufferId);
                width = target.width;
                height = target.height;
                NozzleSceneRegion.Rect area = region.pixels(width, height);
                copyScene(depthTexture, GL30.GL_DEPTH_COMPONENT24, GL30.GL_NEAREST, resize, area);
                copyScene(colorTexture, GL30.GL_RGBA8, GL30.GL_LINEAR, resize, area);
            } finally {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            }
        }

        private void copyScene(int texture, int format, int filter, boolean resize, NozzleSceneRegion.Rect area) {
            GlStateManager._bindTexture(texture);
            if (resize) {
                GL30.glTexParameteri(GL30.GL_TEXTURE_2D, GL30.GL_TEXTURE_MIN_FILTER, filter);
                GL30.glTexParameteri(GL30.GL_TEXTURE_2D, GL30.GL_TEXTURE_MAG_FILTER, filter);
                GL30.glCopyTexImage2D(GL30.GL_TEXTURE_2D, 0, format, 0, 0, width, height, 0);
            } else {
                GL30.glCopyTexSubImage2D(GL30.GL_TEXTURE_2D, 0, area.x(), area.y(),
                    area.x(), area.y(), area.width(), area.height());
            }
        }

        @Override
        public void close() {
            batches.forEach(VolumeBatch::close);
            GlStateManager._deleteTexture(depthTexture);
            GlStateManager._deleteTexture(colorTexture);
            super.close();
        }
    }

    private abstract static class VolumeType extends RenderType {
        private static final RenderType INSTANCE = create("nozzle_volume", DefaultVertexFormat.NEW_ENTITY,
            VertexFormat.Mode.QUADS, 1536, false, true, CompositeState.builder()
                .setShaderState(new ShaderStateShard(() -> shader))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setWriteMaskState(COLOR_WRITE)
                .setDepthTestState(LEQUAL_DEPTH_TEST)
                .setCullState(NO_CULL)
                .createCompositeState(false));

        private VolumeType() {
            super("nozzle_volume", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536,
                false, true, () -> {}, () -> {});
        }
    }
}
