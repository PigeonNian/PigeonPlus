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
    // Each corner encodes x, y and z in bits 0, 1 and 2 respectively.
    private static final int[][] FACES = {
        {0, 4, 6, 2}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 2, 3, 1}, {4, 5, 7, 6}
    };
    private static final boolean IRIS_LOADED = ModList.get().isLoaded("iris");
    private static @Nullable VolumeShader shader;
    private static boolean depthDirty = true;

    private NozzleExhaustRenderer() {
    }

    public static void finishFrame(Matrix4f view) {
        VolumeShader volume = shader;
        if (volume == null || !volume.pending) {
            depthDirty = true;
            return;
        }
        // Iris 合成结束后，世界视图矩阵已出栈。仅为这批喷焰恢复相机旋转。
        var matrices = RenderSystem.getModelViewStack();
        ShaderInstance previousShader = RenderSystem.getShader();
        boolean depthTest = GL30.glIsEnabled(GL30.GL_DEPTH_TEST);
        matrices.pushMatrix();
        try {
            matrices.mul(view);
            RenderSystem.applyModelViewMatrix();
            // 体积盒的背面可能在墙后，实际遮挡由片元着色器按场景深度计算。
            RenderSystem.disableDepthTest();
            volume.deferred.endBatch(VolumeType.INSTANCE);
        } finally {
            volume.pending = false;
            RenderSystem.setShader(() -> previousShader);
            depthDirty = true;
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
        PoseStack poseStack, MultiBufferSource buffers, float time, BlockPos pos, Direction facing,
        Propellant propellant, float visibleLength, float ignition, float shutdown
    ) {
        float length = Math.min(visibleLength / SCALE, NozzleExhaustUtil.JET_VISUAL_HEIGHT);
        VolumeShader volume = shader;
        if (volume == null || length < 0.001F) {
            return;
        }
        if (IRIS_LOADED && IrisApi.getInstance().isShaderPackInUse()) {
            if (IrisApi.getInstance().isRenderingShadowPass()) {
                return;
            }
            // 光影合成会覆盖常规方块实体阶段的自定义颜色输出。
            buffers = volume.deferred;
            volume.pending = true;
        }
        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.mulPose(facing.getRotation());
        poseStack.translate(0, -1.5, 0);
        poseStack.scale(SCALE, SCALE, SCALE);
        PoseStack.Pose pose = poseStack.last();
        Vector3f eye = new Matrix4f(pose.pose()).invert().getTranslation(new Vector3f());
        VertexConsumer buffer = buffers.getBuffer(VolumeType.INSTANCE);
        float clock = time + (pos.hashCode() & 255);
        // 同批喷管各自携带参数，避免后一台喷管覆盖前一台的燃料和点火进度。
        int eyeX = fixed(eye.x);
        int eyeY = fixed(eye.y);
        int eyeZ = fixed(eye.z);
        int progress = Math.round(ignition * 255) | (Math.round(shutdown * 127) << 8);
        float radius = (progress & 255) < 255 ? IGNITION_RADIUS : 1.5F;
        for (int face = 0; face < FACES.length; face++) {
            int axis = face / 2;
            float min = axis == 1 ? 0 : -radius;
            float max = axis == 1 ? length : radius;
            // Rasterize the exit face for each ray, including when the eye is inside.
            // Entry faces can vanish behind the near plane before the eye crosses them.
            if ((face & 1) == 0 ? eye.get(axis) <= min : eye.get(axis) >= max) {
                continue;
            }
            for (int corner : FACES[face]) {
                int x = corner & 1;
                int y = (corner >> 1) & 1;
                int z = (corner >> 2) & 1;
                buffer.addVertex(pose, (2 * x - 1) * radius, y * length, (2 * z - 1) * radius)
                    .setColor(x * 255, y * 255, z * 255, propellant.id)
                    .setUv(clock, length)
                    .setUv1(eyeX, eyeY)
                    .setUv2(eyeZ, progress)
                    // Store the signed rounding residual in the unused normalized normal attribute.
                    .setNormal(eye.x * 128 - 2 * eyeX, eye.y * 128 - 2 * eyeY, eye.z * 128 - 2 * eyeZ);
            }
        }
        poseStack.popPose();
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
        private boolean pending;
        private final int depthTexture = GlStateManager._genTexture();
        private final int colorTexture = GlStateManager._genTexture();
        private int width;
        private int height;

        private VolumeShader(RegisterShadersEvent event, ResourceLocation id) throws IOException {
            super(event.getResourceProvider(), id, DefaultVertexFormat.NEW_ENTITY);
        }

        @Override
        public void apply() {
            // 同帧喷管共享绘制前的场景，避免读取正在写入的附件或重复折射其他喷管。
            var target = Minecraft.getInstance().getMainRenderTarget();
            boolean resize = width != target.width || height != target.height;
            if (depthDirty || resize) {
                int previous = GL30.glGetInteger(GL30.GL_TEXTURE_BINDING_2D);
                int read = GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
                try {
                    GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, target.frameBufferId);
                    width = target.width;
                    height = target.height;
                    copyScene(depthTexture, GL30.GL_DEPTH_COMPONENT24, GL30.GL_NEAREST, resize);
                    copyScene(colorTexture, GL30.GL_RGBA8, GL30.GL_LINEAR, resize);
                    depthDirty = false;
                } finally {
                    GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
                    GlStateManager._bindTexture(previous);
                }
            }
            setSampler("SceneDepth", depthTexture);
            setSampler("SceneColor", colorTexture);
            super.apply();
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
                .setDepthTestState(NO_DEPTH_TEST)
                .setCullState(NO_CULL)
                .createCompositeState(false));

        private VolumeType() {
            super("nozzle_volume", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536,
                false, true, () -> {}, () -> {});
        }
    }
}
