package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

public final class StasisTimeFreezeManager {
    public static final int MAX_FREEZE_TICKS = 30 * 20;
    public static final float MAX_STORED_DAMAGE = 10.0f;
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, AnvilCraftPigeonPlus.MOD_ID);
    private static final Supplier<AttachmentType<StasisAnchor>> ANCHOR = ATTACHMENTS.register("stasis_anchor", () ->
        AttachmentType.builder(holder -> StasisAnchor.capture((Entity) holder, BlockPos.ZERO)).sync(StasisAnchor.SYNC).build());

    // 伤害来源和累计动量只在服务端结算，客户端只接收实体的锁定位置。
    private static final Map<UUID, FrozenEntityState> FROZEN_ENTITIES = new HashMap<>();

    private StasisTimeFreezeManager() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
    }

    public static boolean tryFreeze(Entity entity, BlockPos beaconPos, long gameTime) {
        if (!(entity.level() instanceof ServerLevel) || !canFreeze(entity)) {
            return false;
        }
        UUID entityId = entity.getUUID();
        FrozenEntityState current = FROZEN_ENTITIES.get(entityId);
        if (current != null) {
            return current.dimension == entity.level().dimension() && current.anchor.beacon().equals(beaconPos);
        }
        var anchor = StasisAnchor.capture(entity, beaconPos);
        var state = new FrozenEntityState(entity.level().dimension(), anchor, gameTime);
        FROZEN_ENTITIES.put(entityId, state);
        state.restore(entity);
        entity.setData(ANCHOR, anchor);
        entity.syncVelocity = true;
        return true;
    }

    public static boolean canFreeze(Entity entity) {
        return !(entity instanceof Player) && entity.isAlive()
            && (entity instanceof LivingEntity || entity instanceof FallingBlockEntity);
    }

    public static boolean isFrozen(Entity entity) {
        return entity.hasData(ANCHOR);
    }

    public static boolean isFrozenBy(Entity entity, BlockPos beaconPos) {
        StasisAnchor anchor = entity.getExistingDataOrNull(ANCHOR);
        return anchor != null && anchor.beacon().equals(beaconPos);
    }

    public static boolean shouldForceRelease(Entity entity, long gameTime) {
        FrozenEntityState state = FROZEN_ENTITIES.get(entity.getUUID());
        return state != null && gameTime - state.startGameTime >= MAX_FREEZE_TICKS;
    }

    public static boolean shouldForceReleaseByDamage(Entity entity) {
        FrozenEntityState state = FROZEN_ENTITIES.get(entity.getUUID());
        return state != null && state.accumulatedDamage >= MAX_STORED_DAMAGE;
    }

    public static StasisInfo getInfo(Entity entity, long gameTime) {
        return getInfo(entity.getUUID(), gameTime);
    }

    public static StasisInfo getInfo(UUID entityId, long gameTime) {
        FrozenEntityState state = FROZEN_ENTITIES.get(entityId);
        if (state == null) {
            return StasisInfo.EMPTY;
        }
        return state.info(gameTime);
    }

    public static boolean freezeTick(Entity entity) {
        if (entity.level().isClientSide()) {
            StasisAnchor anchor = entity.getExistingDataOrNull(ANCHOR);
            if (anchor == null) {
                return false;
            }
            anchor.holdClient(entity);
            return true;
        }
        FrozenEntityState state = FROZEN_ENTITIES.get(entity.getUUID());
        if (state == null) {
            return false;
        }
        state.accumulateMomentum(entity.getDeltaMovement());
        state.restore(entity);
        return true;
    }

    public static boolean captureDamage(LivingEntity entity, DamageSource source, float damage) {
        FrozenEntityState state = FROZEN_ENTITIES.get(entity.getUUID());
        if (state == null || damage <= 0.0f) {
            return false;
        }
        state.accumulateDamage(source, damage);
        return true;
    }

    public static boolean captureMomentum(Entity entity, Vec3 momentum) {
        FrozenEntityState state = FROZEN_ENTITIES.get(entity.getUUID());
        if (state == null || momentum.lengthSqr() <= 1.0E-8) {
            return false;
        }
        state.accumulateMomentum(momentum);
        return true;
    }

    public static boolean captureKnockback(LivingEntity entity, float strength, double ratioX, double ratioZ) {
        FrozenEntityState state = FROZEN_ENTITIES.get(entity.getUUID());
        if (state == null || strength <= 0.0f) {
            return false;
        }
        Vec3 direction = new Vec3(ratioX, 0.0, ratioZ);
        if (direction.lengthSqr() <= 1.0E-8) {
            return false;
        }
        Vec3 horizontalMomentum = direction.normalize().scale(-strength);
        double verticalMomentum = entity.onGround() ? Math.min(0.4, strength) : 0.0;
        state.accumulateMomentum(horizontalMomentum.add(0.0, verticalMomentum, 0.0));
        return true;
    }

    public static void release(Level level, UUID entityId, boolean applyStoredEffects) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        FrozenEntityState state = FROZEN_ENTITIES.get(entityId);
        if (state != null && state.dimension == level.dimension()) {
            FROZEN_ENTITIES.remove(entityId);
            state.release(serverLevel, entityId, applyStoredEffects);
        }
    }

    public static void releaseAllForBeacon(Level level, BlockPos beaconPos, boolean applyStoredEffects) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        Iterator<Map.Entry<UUID, FrozenEntityState>> iterator = FROZEN_ENTITIES.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, FrozenEntityState> entry = iterator.next();
            if (entry.getValue().dimension != level.dimension() || !entry.getValue().anchor.beacon().equals(beaconPos)) {
                continue;
            }
            UUID entityId = entry.getKey();
            FrozenEntityState state = entry.getValue();
            iterator.remove();
            state.release(serverLevel, entityId, applyStoredEffects);
        }
    }

    private static final class FrozenEntityState {
        private final ResourceKey<Level> dimension;
        private final StasisAnchor anchor;
        private final long startGameTime;
        private Vec3 accumulatedMomentum = Vec3.ZERO;
        private float accumulatedDamage;
        private final List<StoredDamage> storedDamage = new ArrayList<>();

        private FrozenEntityState(ResourceKey<Level> dimension, StasisAnchor anchor, long startGameTime) {
            this.dimension = dimension;
            this.anchor = anchor;
            this.startGameTime = startGameTime;
        }

        private void release(ServerLevel level, UUID entityId, boolean applyStoredEffects) {
            Entity entity = level.getEntity(entityId);
            if (entity == null || entity.getExistingDataOrNull(ANCHOR) != this.anchor) {
                return;
            }
            entity.removeData(ANCHOR);
            if (!entity.isAlive()) {
                return;
            }
            this.restore(entity);
            if (applyStoredEffects) {
                this.apply(level, entity);
            }
            entity.syncVelocity = true;
        }

        private void accumulateDamage(DamageSource source, float damage) {
            this.accumulatedDamage += damage;
            this.storedDamage.add(new StoredDamage(source, damage));
        }

        private void accumulateMomentum(Vec3 momentum) {
            if (momentum.lengthSqr() > 1.0E-8) {
                this.accumulatedMomentum = this.accumulatedMomentum.add(momentum);
            }
        }

        private StasisInfo info(long gameTime) {
            return new StasisInfo(
                this.accumulatedDamage,
                this.accumulatedMomentum.length(),
                this.accumulatedMomentum,
                (int) Math.max(0L, gameTime - this.startGameTime)
            );
        }

        private void restore(Entity entity) {
            this.anchor.hold(entity);
            if (entity instanceof LivingEntity living) {
                living.setInvulnerableTime(0);
            }
        }

        private void apply(ServerLevel level, Entity entity) {
            if (entity instanceof LivingEntity living) {
                for (StoredDamage damage : this.storedDamage) {
                    living.setInvulnerableTime(0);
                    living.hurtServer(level, damage.source(), damage.amount());
                }
            }
            if (this.accumulatedMomentum.lengthSqr() > 1.0E-8) {
                entity.setDeltaMovement(this.accumulatedMomentum);
            }
        }
    }

    private record StoredDamage(DamageSource source, float amount) {
    }

    public record StasisInfo(float damage, double speed, Vec3 momentum, int ticks) {
        public static final StasisInfo EMPTY = new StasisInfo(0.0f, 0.0, Vec3.ZERO, 0);
    }
}
