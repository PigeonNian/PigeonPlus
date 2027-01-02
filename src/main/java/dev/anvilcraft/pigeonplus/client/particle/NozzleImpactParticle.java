package dev.anvilcraft.pigeonplus.client.particle;

import dev.anvilcraft.pigeonplus.init.AddonParticles;
import dev.anvilcraft.pigeonplus.util.NozzleCoordinates;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil;
import dev.anvilcraft.pigeonplus.util.NozzleOcclusion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 喷流撞击表面后形成贴面薄尘，外缘的慢速尘团随气流翻卷。 */
public final class NozzleImpactParticle extends SingleQuadParticle {
    private final Vec3 radial;
    private final Vec3 normal;
    private final float speed;
    private final float lift;
    private final float spin;
    private final float density;

    /** 原版普通粒子只在相机周围 32 格内生成，判断整段喷流以保留靠近相机的尾端。 */
    public static boolean inRange(BlockPos outlet, Direction facing, int length) {
        AABB path = new AABB(outlet).expandTowards(facing.getUnitVec3().scale(length - 1));
        return path.inflate(2).distanceToSqr(Minecraft.getInstance().gameRenderer.mainCamera().position()) <= 32 * 32;
    }

    public static void tickRocket(Level level, Vec3 outletCenter, float power, float ignition) {
        BlockPos outlet = BlockPos.containing(outletCenter.x, outletCenter.y - 0.5, outletCenter.z);
        float length = NozzleExhaustUtil.rocketLength(power) * ignition;
        int reach = Mth.ceil(length);
        if (reach <= 1 || !inRange(outlet, Direction.DOWN, reach)) {
            return;
        }
        BlockPos obstacle = NozzleExhaustUtil.getJetRenderObstructionPos(level, outlet, Direction.DOWN, reach - 1);
        if (obstacle != null) {
            Vec3 origin = outletCenter.relative(Direction.DOWN, NozzleOcclusion.ORIGIN_OFFSET);
            spawn(level, origin, obstacle, Direction.DOWN, length, power);
        }
    }

    public static void spawn(Level level, Vec3 origin, BlockPos obstacle, Direction facing, float length, float power) {
        var state = level.getBlockState(obstacle);
        Vec3 contact = NozzleCoordinates.impactPoint(obstacle, facing, state.getCollisionShape(level, obstacle));
        double distance = contact.distanceTo(origin);
        if (distance >= length) {
            return;
        }
        double strength = power * Math.sqrt(1 - distance / NozzleExhaustUtil.JET_RENDER_LENGTH) * Math.min(1, (length - distance) / 3);
        var random = level.getRandom();
        int count = (int) (9 * strength + random.nextDouble());
        if (count == 0) {
            return;
        }
        MapColor material = state.getMapColor(level, obstacle);
        int color = material == MapColor.NONE ? MapColor.STONE.col : material.col;
        var dust = ColorParticleOption.create(AddonParticles.NOZZLE_IMPACT.get(), 0xFF000000 | color);
        double phase = random.nextDouble() * Math.TAU;
        // 按扇区分布，稀疏的尘团也能围住撞击点。
        for (int i = 0; i < count; i++) {
            double angle = phase + (i + random.nextDouble() * 0.65) * Math.TAU / count;
            Vec3 flow = NozzleCoordinates.vector(facing, Math.cos(angle) * 0.4, 1, Math.sin(angle) * 0.4).scale(strength);
            level.addParticle(dust, contact.x, contact.y, contact.z, flow.x, flow.y, flow.z);
        }
    }

    private NozzleImpactParticle(ClientLevel level, double x, double y, double z, Vec3 flow, SpriteSet sprites, ColorParticleOption color) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        Direction facing = Direction.getApproximateNearest(flow);
        this.normal = facing.getOpposite().getUnitVec3();
        float strength = (float) -flow.dot(this.normal);
        this.radial = flow.add(this.normal.scale(strength)).normalize();
        setSize(0.08f, 0.08f);
        // 让薄尘从碰撞体外开始运动，避免顶棚和墙面截住第一步。
        setPos(x + normal.x * 0.12, y + normal.y * 0.12, z + normal.z * 0.12);
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;

        boolean rolls = this.random.nextFloat() < 0.45f;
        this.lifetime = rolls ? 26 + this.random.nextInt(13) : 9 + this.random.nextInt(6);
        this.speed = (0.36f + 0.74f * strength) * (0.75f + this.random.nextFloat() * 0.5f);
        this.lift = rolls ? (0.12f + this.random.nextFloat() * 0.18f) * strength : 0;
        this.quadSize = (rolls ? 1.65f : 0.86f) * (0.55f + strength * 0.55f) * (0.8f + this.random.nextFloat() * 0.45f);
        this.density = (0.34f + 0.42f * strength) * (0.75f + this.random.nextFloat() * 0.25f);
        this.roll = this.oRoll = this.random.nextFloat() * Mth.TWO_PI;
        this.spin = (this.random.nextFloat() - 0.5f) * 0.24f;
        this.alpha = 0;
        float tint = rolls ? 0.36f : 0.16f;
        setColor(Mth.lerp(tint, 0.94f, color.getRed()), Mth.lerp(tint, 0.92f, color.getGreen()),
            Mth.lerp(tint, 0.88f, color.getBlue()));
    }

    @Override
    public void tick() {
        float t = (float) this.age / this.lifetime;
        // 尘团离开冲击中心后失去径向动量，卷到外缘时随回流向喷流方向收拢。
        float curl = Mth.sin(Mth.PI * Math.clamp((t - 0.2f) / 0.8f, 0, 1));
        float rise = 0.015f + this.lift * curl * curl;
        float outward = this.speed * (1 - t) * (1 - t) - this.lift * t * curl;
        setParticleSpeed(radial.x * outward + normal.x * rise,
            radial.y * outward + normal.y * rise, radial.z * outward + normal.z * rise);
        this.oRoll = this.roll;
        this.roll += this.spin * (0.25f + curl);
        super.tick();
        this.alpha = this.density * Math.min(1, this.age / 3f) * (1 - t * t);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float t = Math.min(1, (this.age + partialTick) / this.lifetime);
        return this.quadSize * (0.17f + 0.83f * t * (2 - t));
    }

    @Override
    public ParticleRenderType getGroup() {
        return NozzleParticleGroup.TYPE;
    }

    @Override
    protected Layer getLayer() {
        return NozzleParticleGroup.LAYER;
    }

    /** 粒子速度参数描述撞击前的来流，粒子沿碰撞面向四周扩散。 */
    public record Provider(SpriteSet sprites) implements ParticleProvider<ColorParticleOption> {
        @Override
        public NozzleImpactParticle createParticle(
            ColorParticleOption color, ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
            RandomSource random
        ) {
            return new NozzleImpactParticle(level, x, y, z, new Vec3(dx, dy, dz), sprites, color);
        }
    }
}
