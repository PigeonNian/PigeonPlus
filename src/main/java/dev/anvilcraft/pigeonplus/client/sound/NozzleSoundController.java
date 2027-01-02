package dev.anvilcraft.pigeonplus.client.sound;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.block.entity.NozzleExhaustBlockEntity;
import dev.anvilcraft.pigeonplus.client.AnvilCraftPigeonPlusClient;
import dev.anvilcraft.pigeonplus.client.particle.NozzleStartupParticleUtil;
import dev.anvilcraft.pigeonplus.client.support.NozzleScreenShakeManager;
import dev.anvilcraft.pigeonplus.entity.LiquidRocketEntity;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.anvilcraft.pigeonplus.util.NozzleCoordinates;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil;
import dev.dubhe.anvilcraft.init.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/** 地面喷管按方块位置管理声道，移动喷管按火箭实例管理，避免跨格时重新点火。 */
@EventBusSubscriber(modid = AnvilCraftPigeonPlus.MOD_ID, value = Dist.CLIENT)
public final class NozzleSoundController {
    private static final Map<LiquidRocketEntity, Playback> ROCKET_SOUNDS = new IdentityHashMap<>();
    private static final Map<BlockPos, SoundState> SOUND_STATES = new HashMap<>();
    private static final Map<BlockPos, ShutdownState> SHUTDOWN_STATES = new HashMap<>();
    private static final Set<BlockPos> ACTIVE_HINTS = new HashSet<>();
    private static final long TICK_NANOS = 50_000_000L;
    private static final int DISCOVERY_INTERVAL_TICKS = 10;
    private static final int DISCOVERY_RADIUS = 96;

    public static final int FLAME_DELAY_TICKS = NozzleExhaustBlockEntity.VISUAL_PARTICLE_DELAY_TICKS;
    public static final int FLAME_GROWTH_TICKS = NozzleExhaustBlockEntity.FLAME_GROWTH_TICKS;
    public static final int FLAME_SHUTDOWN_TICKS = 12;
    private static final int STARTUP_FLAME_BURST_TICKS = FLAME_DELAY_TICKS;
    private static final int LAST_STARTUP_GAS_TICK = NozzleStartupParticleUtil.STARTUP_RING_TICKS - 1;
    private static final int STARTUP_FLAME_BURST_PARTICLES = 3;
    private static @Nullable ClientLevel observedLevel;

    private static final class SoundState {
        private final long startNanos;
        private final Playback audio;
        private int lastStartupRingAge;
        private boolean startupFlameBurstSpawned;

        private SoundState(Minecraft minecraft, Vec3 outlet, long now, boolean firing) {
            this.startNanos = firing ? now - (FLAME_DELAY_TICKS + FLAME_GROWTH_TICKS) * TICK_NANOS : now;
            this.lastStartupRingAge = firing ? LAST_STARTUP_GAS_TICK : 0;
            this.startupFlameBurstSpawned = firing;
            this.audio = new Playback(minecraft, outlet, firing, FLAME_DELAY_TICKS);
        }
    }

    private static final class Playback {
        private static final int CROSSFADE_TICKS = 12;
        private final int ignitionDelay;
        private @Nullable NozzleSoundInstance ignition;
        private NozzleSoundInstance loop;
        private int audioTicks;
        private boolean fading;

        private Playback(Minecraft minecraft, Vec3 outlet, boolean firing, int ignitionDelay) {
            this.ignitionDelay = ignitionDelay;
            float progress = firing ? 1 : this.crossfade();
            if (!firing) {
                this.ignition = new NozzleSoundInstance(outlet, true);
                this.ignition.mix(progress);
                if (!this.ignition.isMuted()) {
                    minecraft.getSoundManager().play(this.ignition);
                }
            }
            this.loop = new NozzleSoundInstance(outlet, false);
            this.loop.mix(progress);
            if (this.loop.isMuted()) {
                this.loop.forceStop();
            } else {
                minecraft.getSoundManager().play(this.loop);
            }
        }

        private void tick(Minecraft minecraft, Vec3 outlet) {
            this.audioTicks++;
            this.loop.moveTo(outlet);
            var sounds = minecraft.getSoundManager();
            // 消音只停止声道，点火和喷焰的计时继续推进。
            if (this.loop.isStopped() || (this.audioTicks % 20 == 0 && !sounds.isActive(this.loop))) {
                this.loop.forceStop();
                if (!this.loop.isMuted()) {
                    this.loop = new NozzleSoundInstance(outlet, false);
                    if (this.ignition != null) {
                        this.loop.mix(this.crossfade());
                    }
                    sounds.play(this.loop);
                }
            }
            if (this.ignition != null) {
                this.ignition.moveTo(outlet);
                float progress = this.crossfade();
                this.loop.mix(progress);
                this.ignition.mix(progress);
                if (progress >= 1) {
                    this.ignition.forceStop();
                    this.ignition = null;
                }
            }
        }

        private float crossfade() {
            return Math.clamp((this.audioTicks - this.ignitionDelay) / (float) CROSSFADE_TICKS, 0f, 1f);
        }

        private void stop() {
            this.loop.forceStop();
            if (this.ignition != null) {
                this.ignition.forceStop();
            }
        }

        private void fadeOut() {
            this.fading = true;
            this.loop.fadeOut();
            if (this.ignition != null) {
                this.ignition.fadeOut();
            }
        }
    }

    private record ShutdownState(long startNanos, float startProgress) {
        private float elapsed(long now) {
            return Math.clamp((now - startNanos) / (float) (TICK_NANOS * FLAME_SHUTDOWN_TICKS), 0f, 1f);
        }
    }

    public record FlameFrame(float ignition, float shutdown) {
        private static final FlameFrame OFF = new FlameFrame(0, 1);
        private static final FlameFrame RUNNING = new FlameFrame(1, 0);
    }

    private NozzleSoundController() {
    }

    private static float shakeRange() {
        return AnvilCraftPigeonPlusClient.CLIENT_CONFIG.nozzleShakeRange;
    }

    public static void registerActive(BlockPos pos) {
        ACTIVE_HINTS.add(pos.immutable());
    }

    @SubscribeEvent
    public static void onRocketTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LiquidRocketEntity rocket) || !(rocket.level() instanceof ClientLevel level)
            || rocket.isRemoved()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != level) {
            return;
        }
        refreshObservedLevel(level);
        Playback audio = ROCKET_SOUNDS.get(rocket);
        if (rocket.waiting() || rocket.throttle() <= 0) {
            if (audio == null) {
                return;
            }
            if (!audio.fading) {
                audio.fadeOut();
            } else if (!minecraft.getSoundManager().isActive(audio.loop)
                && (audio.ignition == null || !minecraft.getSoundManager().isActive(audio.ignition))) {
                ROCKET_SOUNDS.remove(rocket);
            }
            return;
        }
        if (audio != null && !audio.fading) {
            audio.tick(minecraft, rocket.outletCenter());
            return;
        }
        if (audio != null) {
            audio.stop();
        }
        // 中途开始跟踪或返航时直接续播，避免把进入跟踪范围误当作起飞。
        int age = rocket.flightTicks();
        boolean firing = age >= FLAME_GROWTH_TICKS || rocket.descending();
        ROCKET_SOUNDS.put(rocket, new Playback(minecraft, rocket.outletCenter(), firing, -age));
    }

    @SubscribeEvent
    public static void onRocketLeave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof LiquidRocketEntity rocket && event.getLevel() instanceof ClientLevel) {
            Playback audio = ROCKET_SOUNDS.remove(rocket);
            if (audio != null) {
                BlockPos outlet = rocket.blockPosition().above(LiquidRocketEntity.OUTLET_Y);
                if (rocket.descending() && event.getLevel() == Minecraft.getInstance().level
                    && event.getLevel().isLoaded(outlet)
                    && event.getLevel().getBlockState(outlet).is(AddonBlocks.ROCKET_LAUNCH_PAD.get())) {
                    if (!audio.fading) {
                        audio.fadeOut();
                    }
                } else {
                    audio.stop();
                }
            }
        }
    }

    public static void clientTick() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            cleanup();
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        refreshObservedLevel(level);
        DistantNozzleSound.clientTick(minecraft, level);

        Set<BlockPos> activePositions = new HashSet<>(ACTIVE_HINTS);
        ACTIVE_HINTS.clear();
        if (minecraft.player != null && level.getGameTime() % DISCOVERY_INTERVAL_TICKS == 0) {
            discoverLoadedExhausts(level, minecraft.player.blockPosition(), activePositions);
        }

        for (BlockPos pos : activePositions) {
            tick(pos);
        }
        for (BlockPos pos : new ArrayList<>(SOUND_STATES.keySet())) {
            if (!activePositions.contains(pos)) {
                tick(pos);
            }
        }
        cleanup();
    }

    public static void tick(BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.isPaused() || minecraft.level == null) {
            return;
        }
        long now = System.nanoTime();
        refreshObservedLevel((ClientLevel) minecraft.level);
        if (!(minecraft.level.getBlockEntity(pos) instanceof NozzleExhaustBlockEntity blockEntity)
            || blockEntity.getExhaustPhase() == NozzleExhaustBlockEntity.ExhaustPhase.IDLE) {
            beginShutdown(pos);
            return;
        }
        var jet = NozzleExhaustUtil.findStructuralJet(minecraft.level, pos);
        if (jet == null || !jet.isActive(minecraft.level, pos)) {
            beginShutdown(pos);
            return;
        }
        SHUTDOWN_STATES.remove(pos);
        Direction facing = jet.facing();
        BlockPos outletPos = jet.outletPos();
        Vec3 outlet = Vec3.atCenterOf(outletPos);
        NozzleScreenShakeManager.getInstance().sustain(outlet, shakeRange());

        SoundState state = SOUND_STATES.get(pos);
        if (state == null) {
            boolean firing = blockEntity.isExhaustFiring();
            SOUND_STATES.put(pos, new SoundState(minecraft, outlet, now, firing));
            if (!firing) {
                spawnStartupGasPulses(minecraft.level, outletPos, facing, 0);
            }
            return;
        }

        state.audio.tick(minecraft, outlet);
        int startupRingAge = elapsedTicks(now, state.startNanos);
        int lastStartupRingAge = state.lastStartupRingAge;
        int targetStartupRingAge = Math.min(startupRingAge, LAST_STARTUP_GAS_TICK);
        for (int age = lastStartupRingAge + 1; age <= targetStartupRingAge; age++) {
            spawnStartupGasPulses((ClientLevel) minecraft.level, outletPos, facing, age);
        }
        state.lastStartupRingAge = Math.max(lastStartupRingAge, targetStartupRingAge);
        if (!state.startupFlameBurstSpawned && startupRingAge >= STARTUP_FLAME_BURST_TICKS) {
            spawnNozzleBurst(outletPos, facing, STARTUP_FLAME_BURST_PARTICLES, 1, 0.8, 1.15);
            state.startupFlameBurstSpawned = true;
        }
    }

    private static void discoverLoadedExhausts(ClientLevel level, BlockPos center, Set<BlockPos> activePositions) {
        int chunkRadius = (DISCOVERY_RADIUS + 15) >> 4;
        int centerChunkX = center.getX() >> 4;
        int centerChunkZ = center.getZ() >> 4;
        double maxDistanceSqr = DISCOVERY_RADIUS * DISCOVERY_RADIUS;
        for (int chunkX = centerChunkX - chunkRadius; chunkX <= centerChunkX + chunkRadius; chunkX++) {
            for (int chunkZ = centerChunkZ - chunkRadius; chunkZ <= centerChunkZ + chunkRadius; chunkZ++) {
                if (!level.hasChunk(chunkX, chunkZ)) {
                    continue;
                }
                if (!(level.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) {
                    continue;
                }
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (!(blockEntity instanceof NozzleExhaustBlockEntity nozzleExhaust)) {
                        continue;
                    }
                    BlockPos pos = nozzleExhaust.getBlockPos();
                    if (pos.distSqr(center) > maxDistanceSqr
                        || nozzleExhaust.getExhaustPhase() == NozzleExhaustBlockEntity.ExhaustPhase.IDLE
                        || !NozzleExhaustUtil.isNozzleActive(level, pos)) {
                        continue;
                    }
                    activePositions.add(pos.immutable());
                }
            }
        }
    }

    private static void refreshObservedLevel(@Nullable ClientLevel level) {
        if (observedLevel == level) {
            return;
        }
        ROCKET_SOUNDS.values().forEach(Playback::stop);
        ROCKET_SOUNDS.clear();
        SOUND_STATES.values().forEach(state -> state.audio.stop());
        SOUND_STATES.clear();
        SHUTDOWN_STATES.clear();
        observedLevel = level;
    }

    public static void cleanup() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            DistantNozzleSound.clear();
            ACTIVE_HINTS.clear();
            refreshObservedLevel(null);
            return;
        }

        long now = System.nanoTime();
        SHUTDOWN_STATES.values().removeIf(state -> state.elapsed(now) >= 1);
    }

    public static void stop(BlockPos pos) {
        SoundState state = SOUND_STATES.remove(pos);
        if (state == null) {
            SHUTDOWN_STATES.remove(pos);
            return;
        }
        state.audio.stop();
        SHUTDOWN_STATES.remove(pos);
    }

    public static void beginShutdown(BlockPos pos) {
        if (SHUTDOWN_STATES.containsKey(pos)) {
            return;
        }
        SoundState state = SOUND_STATES.remove(pos);
        if (state == null) {
            return;
        }
        state.audio.fadeOut();
        long now = System.nanoTime();
        float progress = calculateStartupProgress(now, state.startNanos);
        if (progress > 0) {
            SHUTDOWN_STATES.put(pos, new ShutdownState(now, progress));
        }
    }

    public static FlameFrame getFlameFrame(BlockPos pos) {
        long now = System.nanoTime();
        SoundState state = SOUND_STATES.get(pos);
        if (state != null) {
            float ignition = calculateStartupProgress(now, state.startNanos);
            return ignition >= 1 ? FlameFrame.RUNNING : new FlameFrame(ignition, 0);
        }
        ShutdownState shutdown = SHUTDOWN_STATES.get(pos);
        return shutdown == null ? FlameFrame.OFF : new FlameFrame(shutdown.startProgress(), shutdown.elapsed(now));
    }

    private static float calculateStartupProgress(long now, long start) {
        float age = (now - start) / (float) TICK_NANOS;
        return Math.clamp((age - FLAME_DELAY_TICKS) / FLAME_GROWTH_TICKS, 0f, 1f);
    }

    private static void spawnNozzleBurst(
        BlockPos outletPos,
        Direction facing,
        int count,
        double radiusScale,
        double spreadScale,
        double speedScale
    ) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.level instanceof ClientLevel level)) {
            return;
        }
        RandomSource random = level.getRandom();
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = random.nextDouble() * 0.55 * radiusScale;
            double sideX = 0.5 + Math.cos(angle) * radius;
            double sideZ = 0.5 + Math.sin(angle) * radius;
            double axis = -0.75 + random.nextDouble() * 0.30;
            double axialSpeed = (1.10 + random.nextDouble() * 0.55) * speedScale;
            double spread = (0.08 + random.nextDouble() * 0.10) * spreadScale;
            Vec3 pos = NozzleCoordinates.point(outletPos, facing, sideX, axis, sideZ);
            Vec3 velocity = NozzleCoordinates.vector(
                facing,
                Math.cos(angle) * spread + (random.nextDouble() - 0.5) * 0.035,
                axialSpeed,
                Math.sin(angle) * spread + (random.nextDouble() - 0.5) * 0.035
            );
            level.addParticle(
                ModParticles.PLASMA_JETS.get(),
                true,
                false,
                pos.x,
                pos.y,
                pos.z,
                velocity.x,
                velocity.y,
                velocity.z
            );
        }
    }

    private static void spawnStartupGasPulses(ClientLevel level, BlockPos outletPos, Direction facing, int age) {
        if (age >= 0 && age < NozzleStartupParticleUtil.STARTUP_RING_TICKS) {
            NozzleStartupParticleUtil.spawnStartupRing(level, outletPos, facing, age, true);
        }
    }

    private static int elapsedTicks(long nowNanos, long startNanos) {
        return (int) Math.max(0L, (nowNanos - startNanos) / TICK_NANOS);
    }
}
