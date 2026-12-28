package dev.anvilcraft.pigeonplus.client.particle;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.anvilcraft.lib.v2.rendering.foundation.FeatureRendering;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.dubhe.anvilcraft.integration.iris.IrisState;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.QuadParticleGroup;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.ParticleRenderPipelineVariant;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.neoforged.neoforge.client.event.RegisterParticleGroupsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jspecify.annotations.Nullable;

/** 喷管粒子随场景透明物体排序，开启光影时单独绘制以避开降水着色。 */
public final class NozzleParticleGroup extends QuadParticleGroup {
    static final ParticleRenderType TYPE = new ParticleRenderType(AnvilCraftPigeonPlus.MOD_ID + ":nozzle", "NP");
    static final SingleQuadParticle.Layer LAYER = new SingleQuadParticle.Layer(true, TextureAtlas.LOCATION_PARTICLES,
        stage -> RenderPipelines.particle(new RenderPipelines.ParticleParameters(ParticleRenderPipelineVariant.WEATHER, stage)));

    private NozzleParticleGroup(ParticleEngine engine) {
        super(engine, TYPE);
    }

    public static void register(RegisterParticleGroupsEvent event) {
        event.register(TYPE, NozzleParticleGroup::new);
    }

    @Override
    public ParticleGroupRenderState extractRenderState(Frustum frustum, Camera camera, float partialTick) {
        var particles = super.extractRenderState(frustum, camera, partialTick);
        if (particles instanceof QuadParticleRenderState quads && !quads.isEmpty()) {
            return new Frame(quads);
        }
        return particles;
    }

    public static boolean hasVisibleParticles(ParticlesRenderState state) {
        for (var group : state.particles) {
            if (group instanceof Frame) {
                return true;
            }
        }
        return false;
    }

    static final class Frame implements ParticleGroupRenderState {
        private final QuadParticleRenderState particles;
        private @Nullable SubmitNodeStorage deferred;

        Frame(QuadParticleRenderState particles) {
            this.particles = particles;
        }

        @Override
        public void submit(SubmitNodeCollector collector, CameraRenderState camera) {
            if (IrisState.isRenderingShadows()) {
                return;
            }
            // 光影包会把天气管线当作降水，只有这条路径需要单独合成粒子。
            if (IrisState.isShaderEnabled()) {
                deferred = new SubmitNodeStorage();
                particles.submit(deferred, camera);
            } else {
                particles.submit(collector, camera);
            }
        }

        @Override
        public void clear() {
            particles.clear();
            deferred = null;
        }

        @Nullable SubmitNodeStorage takeDeferred() {
            var batch = deferred;
            deferred = null;
            return batch;
        }
    }

    public static void drawBeforeFlames(RenderLevelStageEvent.AfterLevel event) {
        for (var group : event.getLevelRenderState().particlesRenderState.particles) {
            if (!(group instanceof Frame frame) || IrisState.isRenderingShadows()) {
                continue;
            }
            var batch = frame.takeDeferred();
            if (batch == null) {
                continue;
            }
            var renderer = Minecraft.getInstance().gameRenderer;
            var view = RenderSystem.getModelViewStack();
            view.pushMatrix().mul(event.getModelViewMatrix());
            try {
                FeatureRendering.draw(renderer.featureRenderDispatcher(), batch, renderer.mainRenderTarget());
            } finally {
                view.popMatrix();
            }
        }
    }
}
