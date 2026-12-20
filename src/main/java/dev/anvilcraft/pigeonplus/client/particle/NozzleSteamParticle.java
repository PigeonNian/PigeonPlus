package dev.anvilcraft.pigeonplus.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.ParticleRenderPipelineVariant;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

public final class NozzleSteamParticle extends SingleQuadParticle {
    // 透明天气粒子保留地形深度测试且不写深度，蒸汽和扬尘不会截断随后合成的喷焰。
    static final Layer MIST = new Layer(true, TextureAtlas.LOCATION_PARTICLES, stage -> RenderPipelines.particle(
        new RenderPipelines.ParticleParameters(ParticleRenderPipelineVariant.WEATHER, stage)));

    private final float spin;
    private final float density;

    private NozzleSteamParticle(
        ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites
    ) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        setParticleSpeed(dx, dy, dz);
        this.lifetime = 30 + this.random.nextInt(16);
        this.quadSize = 1.25f + this.random.nextFloat() * 0.85f;
        this.density = 0.50f + this.random.nextFloat() * 0.26f;
        this.roll = this.oRoll = this.random.nextFloat() * Mth.TWO_PI;
        this.spin = (this.random.nextFloat() - 0.5f) * 0.15f;
        this.friction = 0.93f;
        this.alpha = 0;
        setColor(0.93f, 0.97f, 1);
    }

    @Override
    public void tick() {
        // 喷流先把蒸汽推向下游，水平速度衰减后浮力使雾团向上翻卷。
        float ageFraction = (float) this.age / this.lifetime;
        this.gravity = -0.14f - 0.32f * ageFraction * ageFraction;
        this.oRoll = this.roll;
        this.roll += this.spin * (1 - ageFraction);
        super.tick();
        this.alpha = this.density * Math.min(1, this.age / 4f) * (1 - ageFraction * ageFraction);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float t = Math.min(1, (this.age + partialTick) / this.lifetime);
        return this.quadSize * (0.13f + 0.87f * (2 - t) * t);
    }

    @Override
    protected Layer getLayer() {
        return NozzleSteamParticle.MIST;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public NozzleSteamParticle createParticle(
            SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
            RandomSource random
        ) {
            return new NozzleSteamParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}
