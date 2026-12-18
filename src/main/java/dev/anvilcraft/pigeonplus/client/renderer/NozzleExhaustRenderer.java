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
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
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

public final class NozzleExhaustRenderer {
    private static final float SCALE = 1.5F;
    public static final int RENDER_LENGTH = (int) Math.ceil(NozzleExhaustUtil.JET_VISUAL_HEIGHT * SCALE);
    public static final float IGNITION_RADIUS = 3.6F;
    private static final float LIGHT_RADIUS = 6;
    public static final float LIGHT_RANGE = LIGHT_RADIUS * SCALE;
    // 顶点编号的低三位分别表示三个轴上的端点。
    private static final int[][] FACES = {
        {0, 4, 6, 2}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 2, 3, 1}, {4, 5, 7, 6}
    };
    private static final boolean IRIS_LOADED = ModList.get().isLoaded("iris");
    private static @Nullable VolumeShader shader;

    private NozzleExhaustRenderer() {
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
        matrices.pushMatrix();
        try {
            matrices.mul(view);
            RenderSystem.applyModelViewMatrix();
            // 体积盒的背面可能在墙后，实际遮挡由片元着色器按场景深度计算。
            RenderSystem.disableDepthTest();
            // 先合并所有喷管的表面光，再绘制火焰，避免光照覆盖靠近相机的火焰。
            volume.lighting = true;
            volume.lights.endBatch(VolumeType.LIGHT);
            volume.lighting = false;
            volume.deferred.endBatch(VolumeType.INSTANCE);
        } finally {
            volume.pending = false;
            volume.lighting = false;
            RenderSystem.setShader(() -> previousShader);
            if (depthTest) {
                RenderSystem.enableDepthTest();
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
        PoseStack poseStack, float time, BlockPos pos, Direction facing,
        Propellant propellant, float visibleLength, float ignition, float shutdown
    ) {
        float length = Math.min(visibleLength / SCALE, NozzleExhaustUtil.JET_VISUAL_HEIGHT);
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
        poseStack.translate(0, -1.5, 0);
        poseStack.scale(SCALE, SCALE, SCALE);
        PoseStack.Pose pose = poseStack.last();
        Vector3f eye = new Matrix4f(pose.pose()).invert().getTranslation(new Vector3f());
        float clock = time + (pos.hashCode() & 255);
        int progress = Math.round(ignition * 255) | (Math.round(shutdown * 127) << 8);
        float radius = (progress & 255) < 255 ? IGNITION_RADIUS : 1.5F;
        emitBox(volume.lights.getBuffer(VolumeType.LIGHT), pose, eye, propellant, clock, progress, length, LIGHT_RADIUS, LIGHT_RADIUS);
        emitBox(volume.deferred.getBuffer(VolumeType.INSTANCE), pose, eye, propellant, clock, progress, length, radius, 0);
        volume.pending = true;
        poseStack.popPose();
    }

    private static void emitBox(
        VertexConsumer buffer, PoseStack.Pose pose, Vector3f eye, Propellant propellant,
        float clock, int progress, float length, float radius, float padding
    ) {
        // 同批喷管各自携带参数，避免后一台喷管覆盖前一台的燃料和点火进度。
        int eyeX = fixed(eye.x);
        int eyeY = fixed(eye.y);
        int eyeZ = fixed(eye.z);
        for (int face = 0; face < FACES.length; face++) {
            int axis = face / 2;
            // 只画射线离开光照范围的面，视点进入范围内时也只计算一次。
            float min = axis == 1 ? -padding : -radius;
            float max = axis == 1 ? length + padding : radius;
            if ((face & 1) == 0 ? eye.get(axis) <= min : eye.get(axis) >= max) {
                continue;
            }
            for (int corner : FACES[face]) {
                int x = corner & 1;
                int y = (corner >> 1) & 1;
                int z = (corner >> 2) & 1;
                float height = y == 0 ? -padding : length + padding;
                buffer.addVertex(pose, (2 * x - 1) * radius, height, (2 * z - 1) * radius)
                    .setColor(x * 255, y * 255, z * 255, propellant.id)
                    .setUv(clock, length)
                    .setUv1(eyeX, eyeY)
                    .setUv2(eyeZ, progress)
                    // 利用法线分量保留视点坐标量化后的余数。
                    .setNormal(eye.x * 128 - 2 * eyeX, eye.y * 128 - 2 * eyeY, eye.z * 128 - 2 * eyeZ);
            }
        }
    }

    private static int fixed(float value) {
        return Mth.clamp(Math.round(value * 64), -32768, 32767);
    }

    public enum Propellant {
        METHANE(0), KEROSENE(1), HYDROGEN(2);

        private final int id;

        Propellant(int id) {
            this.id = id;
        }
    }

    private static final class VolumeShader extends ShaderInstance {
        private final ByteBufferBuilder storage = new ByteBufferBuilder(4096);
        private final MultiBufferSource.BufferSource deferred = MultiBufferSource.immediate(storage);
        private final ByteBufferBuilder lightStorage = new ByteBufferBuilder(4096);
        private final MultiBufferSource.BufferSource lights = MultiBufferSource.immediate(lightStorage);
        private boolean pending;
        private boolean lighting;
        private final int depthTexture = GlStateManager._genTexture();
        private final int colorTexture = GlStateManager._genTexture();
        private int width;
        private int height;

        private VolumeShader(RegisterShadersEvent event, ResourceLocation id) throws IOException {
            super(event.getResourceProvider(), id, DefaultVertexFormat.NEW_ENTITY);
            safeGetUniform("LightRadius").set(LIGHT_RADIUS);
        }

        @Override
        public void apply() {
            safeGetUniform("SurfacePass").set(lighting ? 1 : 0);
            if (lighting) {
                copySceneTextures();
            }
            setSampler("SceneDepth", depthTexture);
            setSampler("SceneColor", colorTexture);
            super.apply();
        }

        // 两次绘制共用同一份颜色与深度，避免重复复制全屏纹理。
        private void copySceneTextures() {
            var target = Minecraft.getInstance().getMainRenderTarget();
            boolean resize = width != target.width || height != target.height;
            int previous = GL30.glGetInteger(GL30.GL_TEXTURE_BINDING_2D);
            int read = GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            try {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, target.frameBufferId);
                width = target.width;
                height = target.height;
                copyScene(depthTexture, GL30.GL_DEPTH_COMPONENT24, GL30.GL_NEAREST, resize);
                copyScene(colorTexture, GL30.GL_RGBA8, GL30.GL_LINEAR, resize);
            } finally {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
                GlStateManager._bindTexture(previous);
            }
        }

        private void copyScene(int texture, int format, int filter, boolean resize) {
            GlStateManager._bindTexture(texture);
            if (resize) {
                GL30.glTexParameteri(GL30.GL_TEXTURE_2D, GL30.GL_TEXTURE_MIN_FILTER, filter);
                GL30.glTexParameteri(GL30.GL_TEXTURE_2D, GL30.GL_TEXTURE_MAG_FILTER, filter);
                GL30.glCopyTexImage2D(GL30.GL_TEXTURE_2D, 0, format, 0, 0, width, height, 0);
            } else {
                GL30.glCopyTexSubImage2D(GL30.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
            }
        }

        @Override
        public void close() {
            storage.close();
            lightStorage.close();
            GlStateManager._deleteTexture(depthTexture);
            GlStateManager._deleteTexture(colorTexture);
            super.close();
        }
    }

    private abstract static class VolumeType extends RenderType {
        private static final TransparencyStateShard SCREEN = new TransparencyStateShard("nozzle_light", () -> {
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE
            );
        }, () -> {
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();
        });
        private static final RenderType LIGHT = pass("nozzle_light", SCREEN, false);
        private static final RenderType INSTANCE = pass("nozzle_volume", TRANSLUCENT_TRANSPARENCY, true);

        private static RenderType pass(String name, TransparencyStateShard blend, boolean sort) {
            return create(name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, sort,
                CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> shader))
                    .setTransparencyState(blend)
                    .setWriteMaskState(COLOR_WRITE)
                    .setDepthTestState(NO_DEPTH_TEST)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));
        }

        private VolumeType() {
            super("nozzle_volume", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536,
                false, true, () -> {}, () -> {});
        }
    }
}
