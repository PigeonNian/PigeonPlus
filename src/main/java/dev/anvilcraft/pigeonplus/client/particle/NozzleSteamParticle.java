package dev.anvilcraft.pigeonplus.client.particle;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

public final class NozzleSteamParticle extends TextureSheetParticle {
    // 喷焰在粒子之后按场景深度裁剪，蒸汽和扬尘只混合颜色，仍由实体墙遮挡。
    static final ParticleRenderType TRANSLUCENT_MIST = (tesselator, textures) -> {
        var buffer = ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT.begin(tesselator, textures);
        RenderSystem.depthMask(false);
        return buffer;
    };

    private final float spin;
    private final float density;

    private NozzleSteamParticle(
        ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites
    ) {
        super(level, x, y, z);
        pickSprite(sprites);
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
    public ParticleRenderType getRenderType() {
        return TRANSLUCENT_MIST;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public NozzleSteamParticle createParticle(
            SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz
        ) {
            return new NozzleSteamParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}
