package dev.anvilcraft.pigeonplus.block;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AirBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = AnvilCraftPigeonPlus.MOD_ID)
public final class NozzleLightBlock extends AirBlock {
    private static final BooleanProperty CAVE = BooleanProperty.create("cave");
    private static final int UPDATE_LIGHT = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Map<ServerLevel, Long2LongOpenHashMap> ACTIVE = new WeakHashMap<>();

    public NozzleLightBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CAVE, false));
    }

    @Override
    public boolean isAir(BlockState state) {
        return true;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CAVE);
    }

    public static boolean isOpenSpace(BlockState state) {
        return state.isAir() || state.getBlock() instanceof NozzleLightBlock;
    }

    public void illuminate(ServerLevel level, BlockPos outlet, Direction facing, int length) {
        var active = ACTIVE.computeIfAbsent(level, key -> new Long2LongOpenHashMap());
        long now = level.getGameTime();
        var pos = outlet.mutable();
        for (int i = 0; i < length && level.isLoaded(pos); i++, pos.move(facing)) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.AIR) || state.is(Blocks.CAVE_AIR)) {
                BlockState light = defaultBlockState().setValue(CAVE, state.is(Blocks.CAVE_AIR));
                level.setBlock(pos.immutable(), light, UPDATE_LIGHT);
            } else if (!state.is(this)) {
                if (NozzleExhaustUtil.blocksJet(level, pos, state)) {
                    break;
                }
                continue;
            }
            active.put(pos.asLong(), now);
        }
    }

    // 所有喷管更新完毕后再撤光，交叉位置只要还有一台喷管工作就会保留。
    @SubscribeEvent
    public static void afterLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        var active = ACTIVE.get(level);
        if (active == null) {
            return;
        }
        long now = level.getGameTime();
        var entries = active.long2LongEntrySet().fastIterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            if (entry.getLongValue() != now) {
                BlockPos pos = BlockPos.of(entry.getLongKey());
                entries.remove();
                if (level.isLoaded(pos)) {
                    clear(level, pos);
                }
            }
        }
        if (active.isEmpty()) {
            ACTIVE.remove(level);
        }
    }

    public static void clear(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof NozzleLightBlock) {
            Block air = state.getValue(CAVE) ? Blocks.CAVE_AIR : Blocks.AIR;
            level.setBlock(pos, air.defaultBlockState(), UPDATE_LIGHT);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        if (level instanceof ServerLevel server) {
            ACTIVE.computeIfAbsent(server, key -> new Long2LongOpenHashMap()).put(pos.asLong(), level.getGameTime());
        }
    }

    // 区块载入时只读区块自身，等当刻所有喷管续期后再清除存档中残留的光源。
    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        event.getChunk().findBlocks(state -> state.getBlock() instanceof NozzleLightBlock, (pos, state) ->
            ACTIVE.computeIfAbsent(level, key -> new Long2LongOpenHashMap()).putIfAbsent(pos.asLong(), Long.MIN_VALUE)
        );
    }
}
