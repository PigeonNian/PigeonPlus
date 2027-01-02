package dev.anvilcraft.pigeonplus.event;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.util.GasEscapeUtil;
import dev.dubhe.anvilcraft.block.entity.fluid.DrainBlockEntity;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = AnvilCraftPigeonPlus.MOD_ID)
public class BiogasDrainSpawningManager {
    public static final double BLOCKING_RANGE = 15;

    // 坐标集合不引用世界，世界卸载后可随弱键一起回收。
    private static final Map<Level, Set<BlockPos>> DRAINS = Collections.synchronizedMap(new WeakHashMap<>());

    private BiogasDrainSpawningManager() {
    }

    public static void addBiogasDrain(Level level, BlockPos pos) {
        DRAINS.computeIfAbsent(level, key -> Collections.synchronizedSet(new ObjectOpenHashSet<>())).add(pos.immutable());
    }

    public static AABB blockingArea(BlockPos pos) {
        return AABB.ofSize(Vec3.atCenterOf(pos), BLOCKING_RANGE, BLOCKING_RANGE, BLOCKING_RANGE);
    }

    @SubscribeEvent
    private static void blockMonsterSpawn(MobSpawnEvent.PositionCheck event) {
        EntitySpawnReason spawnType = event.getSpawnType();
        if (!spawnType.equals(EntitySpawnReason.NATURAL)
            && !spawnType.equals(EntitySpawnReason.CHUNK_GENERATION)
            && !spawnType.equals(EntitySpawnReason.PATROL)) {
            return;
        }
        Mob mob = event.getEntity();
        if (!(mob instanceof Enemy)) {
            return;
        }
        Level level = mob.level();
        Set<BlockPos> drains = DRAINS.get(level);
        if (drains == null) {
            return;
        }
        synchronized (drains) {
            Iterator<BlockPos> iterator = drains.iterator();
            while (iterator.hasNext()) {
                BlockPos drainPos = iterator.next();
                if (!level.isLoaded(drainPos)) {
                    continue;
                }
                if (!(level.getBlockEntity(drainPos) instanceof DrainBlockEntity drain)
                    || !GasEscapeUtil.hasStoredBiogas(drain.getFluidHandler())) {
                    iterator.remove();
                    continue;
                }
                if (blockingArea(drainPos).contains(mob.position())) {
                    event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
                    return;
                }
            }
        }
    }
}
