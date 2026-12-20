package dev.anvilcraft.pigeonplus.block.entity;

import dev.anvilcraft.pigeonplus.block.StasisBeaconBlock;
import dev.anvilcraft.pigeonplus.util.StasisTimeFreezeManager;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class StasisBeaconBlockEntity extends BlockEntity {
    private static final int MAX_LEVELS = 4;
    private static final int BLOCKS_CHECK_PER_TICK = 10;

    private int levels;
    private int beamHeight;
    private int checkingBeamHeight;
    private int lastCheckY;
    private @Nullable UUID frozenEntityId;
    private int frozenEntityClientId = -1;
    private @Nullable UUID forceReleasedEntityId;
    private float frozenAccumulatedDamage;
    private double frozenAccumulatedSpeed;
    private long frozenSince;

    public StasisBeaconBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STASIS_BEACON.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, StasisBeaconBlockEntity blockEntity) {
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        int maxY = level.getMaxY();

        if (blockEntity.lastCheckY < y) {
            blockEntity.lastCheckY = y;
            blockEntity.checkingBeamHeight = maxY;
        }

        BlockPos checkPos = new BlockPos(x, blockEntity.lastCheckY + 1, z);
        for (int i = 0; i < BLOCKS_CHECK_PER_TICK && checkPos.getY() <= maxY; i++) {
            BlockState checkState = level.getBlockState(checkPos);
            if (checkState.getBeaconColorMultiplier(level, checkPos, pos) == null
                && checkState.getLightDampening() >= 15
                && !checkState.is(Blocks.BEDROCK)) {
                blockEntity.checkingBeamHeight = checkPos.getY();
                blockEntity.lastCheckY = maxY;
                break;
            }
            checkPos = checkPos.above();
            blockEntity.lastCheckY++;
        }

        if (level.getGameTime() % 80L == 0L) {
            int lastLevels = blockEntity.levels;
            blockEntity.levels = updateBase(level, x, y, z);
            if (!level.isClientSide()) {
                boolean shouldLit = blockEntity.levels > 0 && !level.hasNeighborSignal(pos);
                boolean isLit = state.hasProperty(StasisBeaconBlock.LIT) && state.getValue(StasisBeaconBlock.LIT);
                if (shouldLit && !isLit) {
                    setBeaconStatus(level, pos, state, blockEntity, true);
                } else if (lastLevels > 0 && !shouldLit) {
                    blockEntity.levels = 0;
                    setBeaconStatus(level, pos, state, blockEntity, false);
                }
            }
            if (blockEntity.levels > 0) {
                playSound(level, pos, SoundEvents.BEACON_AMBIENT);
            }
        }

        if (blockEntity.lastCheckY >= maxY) {
            blockEntity.lastCheckY = level.getMinY() - 1;
            blockEntity.beamHeight = blockEntity.checkingBeamHeight;
        }

        if (!level.isClientSide()) {
            blockEntity.tickStasis((ServerLevel) level, pos);
        }
    }

    public static void setBeaconStatus(
        Level level,
        BlockPos pos,
        BlockState state,
        StasisBeaconBlockEntity blockEntity,
        boolean status
    ) {
        level.setBlockAndUpdate(pos, state.setValue(StasisBeaconBlock.LIT, status));
        if (status) {
            playSound(level, pos, SoundEvents.BEACON_ACTIVATE);
            List<ServerPlayer> players = level.getEntitiesOfClass(
                ServerPlayer.class,
                new AABB(pos).inflate(0.0, -4.0, 0.0).inflate(10.0, 5.0, 10.0)
            );
            for (ServerPlayer player : players) {
                CriteriaTriggers.CONSTRUCT_BEACON.trigger(player, blockEntity.levels);
            }
        } else {
            playSound(level, pos, SoundEvents.BEACON_DEACTIVATE);
        }
    }

    private static int updateBase(Level level, int x, int y, int z) {
        int beaconLevel = 0;
        for (int layer = 1; layer <= MAX_LEVELS; beaconLevel = layer++) {
            int layerY = y - layer;
            if (layerY < level.getMinY()) {
                break;
            }

            boolean valid = true;
            for (int layerX = x - layer; layerX <= x + layer && valid; layerX++) {
                for (int layerZ = z - layer; layerZ <= z + layer; layerZ++) {
                    if (!level.getBlockState(new BlockPos(layerX, layerY, layerZ)).is(ModBlocks.FROST_METAL_BLOCK.get())) {
                        valid = false;
                        break;
                    }
                }
            }
            if (!valid) {
                break;
            }
        }
        return beaconLevel;
    }

    private void tickStasis(ServerLevel level, BlockPos pos) {
        if (level.hasNeighborSignal(pos)) {
            this.releaseFrozenEntity(level, true);
            this.forceReleasedEntityId = null;
            if (this.getBlockState().getValue(StasisBeaconBlock.LIT)) {
                setBeaconStatus(level, pos, this.getBlockState(), this, false);
            }
            return;
        }
        boolean beamActive = this.levels > 0 && this.beamHeight > pos.getY() + 1;
        if (!beamActive) {
            this.releaseFrozenEntity(level, true);
            this.forceReleasedEntityId = null;
            return;
        }

        AABB beamBounds = this.getBeamBounds(pos);
        if (this.frozenEntityId != null) {
            Entity entity = level.getEntity(this.frozenEntityId);
            if (entity == null || !entity.isAlive()) {
                StasisTimeFreezeManager.release(level, this.frozenEntityId, false);
                this.clearFrozenEntity();
                return;
            }
            if (!beamBounds.intersects(entity.getBoundingBox())
                || !StasisTimeFreezeManager.isFrozenBy(entity, pos)) {
                this.releaseFrozenEntity(level, true);
                return;
            }
            if (StasisTimeFreezeManager.shouldForceRelease(entity, level.getGameTime())
                || StasisTimeFreezeManager.shouldForceReleaseByDamage(entity)) {
                this.forceReleasedEntityId = this.frozenEntityId;
                this.releaseFrozenEntity(level, true);
            } else {
                var info = StasisTimeFreezeManager.getInfo(entity, level.getGameTime());
                if (this.frozenAccumulatedDamage != info.damage() || this.frozenAccumulatedSpeed != info.speed()) {
                    this.frozenAccumulatedDamage = info.damage();
                    this.frozenAccumulatedSpeed = info.speed();
                    level.updateNeighbourForOutputSignal(this.worldPosition, this.getBlockState().getBlock());
                    this.syncToClient();
                }
            }
            return;
        }

        this.clearForceReleasedEntityIfReady(level, beamBounds);
        List<Entity> candidates = level.getEntitiesOfClass(
            Entity.class,
            beamBounds,
            entity -> StasisTimeFreezeManager.canFreeze(entity)
                && !entity.getUUID().equals(this.forceReleasedEntityId)
                && !StasisTimeFreezeManager.isFrozen(entity)
        );
        candidates.stream()
            .min(Comparator.comparingDouble(entity -> entity.distanceToSqr(pos.getX() + 0.5, entity.getY(), pos.getZ() + 0.5)))
            .ifPresent(entity -> {
                if (StasisTimeFreezeManager.tryFreeze(entity, pos, level.getGameTime())) {
                    this.setFrozenEntity(entity);
                }
            });
    }

    private void clearForceReleasedEntityIfReady(ServerLevel level, AABB beamBounds) {
        if (this.forceReleasedEntityId == null) {
            return;
        }
        Entity entity = level.getEntity(this.forceReleasedEntityId);
        if (entity == null || !entity.isAlive() || !beamBounds.intersects(entity.getBoundingBox())) {
            this.forceReleasedEntityId = null;
        }
    }

    private AABB getBeamBounds(BlockPos pos) {
        return new AABB(pos).expandTowards(0.0, this.beamHeight - pos.getY(), 0.0);
    }

    private void releaseFrozenEntity(ServerLevel level, boolean applyStoredEffects) {
        if (this.frozenEntityId == null) {
            return;
        }
        StasisTimeFreezeManager.release(level, this.frozenEntityId, applyStoredEffects);
        this.clearFrozenEntity();
    }

    private void setFrozenEntity(Entity entity) {
        this.frozenEntityId = entity.getUUID();
        this.frozenEntityClientId = entity.getId();
        this.frozenSince = entity.level().getGameTime();
        this.syncToClient();
    }

    private void clearFrozenEntity() {
        this.frozenEntityId = null;
        this.frozenEntityClientId = -1;
        this.frozenSince = 0;
        this.frozenAccumulatedDamage = 0;
        this.frozenAccumulatedSpeed = 0;
        if (this.level != null && !this.level.isClientSide()) {
            this.level.updateNeighbourForOutputSignal(this.worldPosition, this.getBlockState().getBlock());
        }
        this.syncToClient();
    }

    private void syncToClient() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            BlockState state = this.getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void setRemoved() {
        if (this.level instanceof ServerLevel serverLevel) {
            this.releaseFrozenEntity(serverLevel, true);
        }
        if (this.level != null) {
            playSound(this.level, this.worldPosition, SoundEvents.BEACON_DEACTIVATE);
        }
        super.setRemoved();
    }

    public static void playSound(Level level, BlockPos pos, SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        CompoundTag tag = this.saveWithoutMetadata(registries);
        this.writeUpdateTag(tag);
        return tag;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.frozenEntityClientId = input.getIntOr("FrozenEntityClientId", -1);
        this.frozenAccumulatedDamage = input.getFloatOr("FrozenAccumulatedDamage", 0);
        this.frozenAccumulatedSpeed = input.getDoubleOr("FrozenAccumulatedSpeed", 0);
        this.frozenSince = input.getLongOr("FrozenSince", 0);
        this.frozenEntityId = input.read("FrozenEntityId", UUIDUtil.CODEC).orElse(null);
    }

    private void writeUpdateTag(CompoundTag tag) {
        tag.putInt("FrozenEntityClientId", this.frozenEntityClientId);
        tag.putFloat("FrozenAccumulatedDamage", this.frozenAccumulatedDamage);
        tag.putDouble("FrozenAccumulatedSpeed", this.frozenAccumulatedSpeed);
        // 客户端可以从世界时间推算时长，锁定期间无需逐刻发送方块更新。
        tag.putLong("FrozenSince", this.frozenSince);
        if (this.frozenEntityId != null) {
            tag.store("FrozenEntityId", UUIDUtil.CODEC, this.frozenEntityId);
        }
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        this.lastCheckY = level.getMinY() - 1;
        this.beamHeight = level.getMaxY();
    }

    public int getLevels() {
        return this.levels;
    }

    public int getBeamHeight() {
        return this.beamHeight;
    }

    public int getFrozenEntityClientId() {
        return this.frozenEntityClientId;
    }

    public float getFrozenAccumulatedDamage() {
        return this.frozenAccumulatedDamage;
    }

    public double getFrozenAccumulatedSpeed() {
        return this.frozenAccumulatedSpeed;
    }

    public int getComparatorOutput() {
        return speedToComparatorSignal(this.frozenAccumulatedSpeed);
    }

    private static int speedToComparatorSignal(double speed) {
        if (speed < 32.0) {
            return (int) Math.floor(speed * 9.0 / 32.0);
        }
        if (speed < 128.0) {
            return 9 + (int) Math.floor((speed - 32.0) * 4.0 / 96.0);
        }
        if (speed < 256.0) {
            return 13 + (int) Math.floor((speed - 128.0) * 2.0 / 128.0);
        }
        return 15;
    }

    public int getFrozenTicks() {
        if (this.level == null || this.frozenEntityId == null) {
            return 0;
        }
        return (int) Math.clamp(this.level.getGameTime() - this.frozenSince, 0, StasisTimeFreezeManager.MAX_FREEZE_TICKS);
    }
}
