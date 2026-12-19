package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.init.AddonSounds;
import dev.anvilcraft.pigeonplus.network.NozzleRumblePacket;
import dev.dubhe.anvilcraft.AnvilCraft;
import dev.dubhe.anvilcraft.block.entity.ActiveSilencerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** 同一发射台的喷管共用远场轰鸣，服务端只向每位听者发送最清晰的几处声源。 */
@EventBusSubscriber(modid = AnvilCraftPigeonPlus.MOD_ID)
public final class NozzleSoundField {
    public static final int INTERVAL = 48;
    public static final int GROUP_RADIUS = 16;
    public static final int MAX_SOURCES = 3;
    private static final int SOUND_SPEED = 343;
    private static final Map<ServerLevel, List<Pulse>> PENDING = new WeakHashMap<>();

    private NozzleSoundField() {
    }

    public static void emit(ServerLevel level, BlockPos outlet, boolean launch) {
        PENDING.computeIfAbsent(level, key -> new ArrayList<>()).add(new Pulse(outlet.immutable(), launch));
    }

    @SubscribeEvent
    public static void afterLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<Pulse> pulses = PENDING.remove(level);
        if (pulses == null || level.players().isEmpty()) {
            return;
        }
        pulses.removeIf(pulse -> isMuted(level, pulse));
        if (pulses.isEmpty()) {
            return;
        }
        for (var player : level.players()) {
            for (Pulse pulse : select(pulses, player.getEyePosition())) {
                PacketDistributor.sendToPlayer(player, new NozzleRumblePacket(pulse.outlet(), pulse.launch()));
            }
        }
    }

    // 远处听者可能没加载声源区块。本体仅在客户端登记消音器，服务端按声段检查已加载的方块实体。
    static boolean isMuted(ServerLevel level, Pulse pulse) {
        BlockPos outlet = pulse.outlet();
        Vec3 source = Vec3.atCenterOf(outlet);
        var event = pulse.launch() ? AddonSounds.ENGINE_DISTANT_LAUNCH : AddonSounds.ENGINE_DISTANT;
        int radius = AnvilCraft.CONFIG.world.activeSilencerRange / 2;
        for (int x = (outlet.getX() - radius) >> 4; x <= (outlet.getX() + radius) >> 4; x++) {
            for (int z = (outlet.getZ() - radius) >> 4; z <= (outlet.getZ() + radius) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                for (var entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof ActiveSilencerBlockEntity silencer && !silencer.isRemoved()
                        && silencer.shouldMute(event.get().getLocation(), source)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    static List<Pulse> select(List<Pulse> pulses, Vec3 listener) {
        List<Candidate> candidates = new ArrayList<>();
        for (Pulse pulse : pulses) {
            double distance = listener.distanceTo(Vec3.atCenterOf(pulse.outlet()));
            if (distance >= AddonSounds.ENGINE_DISTANT_RANGE) {
                continue;
            }
            // 播放时由游戏执行线性衰减，此处只估算到达听者时的相对响度。
            double loudness = gain(distance) * (1 - distance / AddonSounds.ENGINE_DISTANT_RANGE);
            candidates.add(new Candidate(pulse, pulse.launch() ? loudness * 1.5 : loudness));
        }
        candidates.sort(Comparator.comparingDouble(Candidate::priority).reversed());
        List<Pulse> selected = new ArrayList<>(MAX_SOURCES);
        for (Candidate candidate : candidates) {
            Pulse pulse = candidate.pulse();
            if (selected.stream().anyMatch(other -> other.outlet().distSqr(pulse.outlet()) <= GROUP_RADIUS * GROUP_RADIUS)) {
                continue;
            }
            selected.add(pulse);
            if (selected.size() == MAX_SOURCES) {
                break;
            }
        }
        return selected;
    }

    public static int delay(double distance) {
        return (int) Math.round(distance * 20 / SOUND_SPEED);
    }

    public static float gain(double distance) {
        if (distance >= AddonSounds.ENGINE_DISTANT_RANGE) {
            return 0;
        }
        float t = Math.clamp(2 * (float) distance / AddonSounds.ENGINE_FIRE_RANGE - 1, 0f, 1f);
        return 0.6f * t * t * (3 - 2 * t);
    }

    record Pulse(BlockPos outlet, boolean launch) {
    }

    private record Candidate(Pulse pulse, double priority) {
    }
}
