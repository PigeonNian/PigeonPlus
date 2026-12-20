package dev.anvilcraft.pigeonplus.block.entity;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 主部件保存烟火之星和珍珠归属，客户端只需同步珍珠以渲染箭尖。 */
public class LargeFireworksRocketBlockEntity extends BlockEntity {
    /** 可装填的烟火之星上限。 */
    public static final int MAX_STARS = 16;
    /**
     * 可装填的末影珍珠上限。
     */
    public static final int MAX_PEARLS = 4;

    private static final Codec<List<FireworkExplosion>> EXPLOSIONS_CODEC =
        FireworkExplosion.CODEC.listOf();
    private static final Codec<List<UUID>> PEARL_OWNERS_CODEC = UUIDUtil.STRING_CODEC.listOf();
    private static final String TAG_EXPLOSIONS = "Explosions";
    private static final String TAG_PEARL_OWNERS = "PearlOwners";

    private final List<FireworkExplosion> explosions = new ArrayList<>();

    /**
     * 已装填的末影珍珠各自绑定的玩家。
     */
    private final List<UUID> pearlOwners = new ArrayList<>();

    public LargeFireworksRocketBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LARGE_FIREWORKS_ROCKET.get(), pos, state);
    }

    /** 已装填的烟火之星（不可变副本）。 */
    public List<FireworkExplosion> getExplosions() {
        return List.copyOf(this.explosions);
    }

    public int getStarCount() {
        return this.explosions.size();
    }

    public boolean isFull() {
        return this.explosions.size() >= MAX_STARS;
    }

    /** 装填一个烟火之星，已满则返回 {@code false}。 */
    public boolean addExplosion(FireworkExplosion explosion) {
        if (this.isFull()) {
            return false;
        }
        this.explosions.add(explosion);
        this.setChanged();
        return true;
    }

    /** 已装填的末影珍珠数量。 */
    public int getPearlCount() {
        return this.pearlOwners.size();
    }

    /** 已装填的珍珠各自绑定的玩家（不可变副本）。 */
    public List<UUID> getPearlOwners() {
        return List.copyOf(this.pearlOwners);
    }

    public boolean isPearlFull() {
        return this.pearlOwners.size() >= MAX_PEARLS;
    }

    /**
     * 装填一颗末影珍珠，绑定到投放它的玩家；已满则返回 {@code false}。
     *
     * <p>同一名玩家可以放多颗，但那样只会让他被传送多次（没有额外意义），
     * 这里不做限制——保持行为简单可预期。
     */
    public boolean addPearl(UUID owner) {
        if (this.isPearlFull()) {
            return false;
        }
        this.pearlOwners.add(owner);
        this.setChanged();
        this.syncPearls();
        return true;
    }

    /**
     * 把珍珠数据推给客户端。
     *
     * <p>方块实体的装填状态默认<b>不同步</b>（客户端渲染本来不需要它），
     * 但现在箭尖上的那颗悬浮珍珠要按珍珠数量决定画不画，客户端就必须知道。
     * 少了这一步，客户端读到的永远是 0 颗，珍珠一次也不会显示。
     */
    private void syncPearls() {
        if (this.level == null || this.level.isClientSide()) {
            return;
        }
        this.level.sendBlockUpdated(
            this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.store(TAG_PEARL_OWNERS, PEARL_OWNERS_CODEC, this.pearlOwners);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store(TAG_PEARL_OWNERS, PEARL_OWNERS_CODEC, this.pearlOwners);
        output.store(TAG_EXPLOSIONS, EXPLOSIONS_CODEC, this.explosions);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.pearlOwners.clear();
        input.read(TAG_PEARL_OWNERS, PEARL_OWNERS_CODEC)
            .ifPresent(owners -> this.pearlOwners.addAll(owners.subList(0, Math.min(owners.size(), MAX_PEARLS))));
        this.explosions.clear();
        input.read(TAG_EXPLOSIONS, EXPLOSIONS_CODEC)
            .ifPresent(stars -> this.explosions.addAll(stars.subList(0, Math.min(stars.size(), MAX_STARS))));
    }
}
