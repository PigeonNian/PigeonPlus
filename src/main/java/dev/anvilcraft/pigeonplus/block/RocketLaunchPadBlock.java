package dev.anvilcraft.pigeonplus.block;

import com.mojang.serialization.MapCodec;
import dev.anvilcraft.pigeonplus.block.entity.ModBlockEntities;
import dev.anvilcraft.pigeonplus.block.entity.RocketLaunchPadBlockEntity;
import dev.dubhe.anvilcraft.init.item.ModItemTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** 保留在地面的试飞基座，负责发射前检查、倒计时与返航定位。 */
public final class RocketLaunchPadBlock extends BaseEntityBlock {
    private static final MapCodec<RocketLaunchPadBlock> CODEC = simpleCodec(RocketLaunchPadBlock::new);

    public RocketLaunchPadBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RocketLaunchPadBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
        Level level, BlockState state, BlockEntityType<T> type
    ) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.ROCKET_LAUNCH_PAD.get(),
            RocketLaunchPadBlockEntity::tick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
        Player player, InteractionHand hand, BlockHitResult hit) {
        boolean ignite = stack.is(Items.FLINT_AND_STEEL);
        if (!ignite && !stack.is(ModItemTags.ANVIL_HAMMER)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel server && server.getBlockEntity(pos) instanceof RocketLaunchPadBlockEntity pad) {
            if (ignite && player.mayBuild()) {
                if (pad.start(server, player)) {
                    stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                }
            } else {
                pad.inspect(server, player);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server && server.getBlockEntity(pos) instanceof RocketLaunchPadBlockEntity pad) {
            if (player.isShiftKeyDown() && player.mayBuild()) {
                pad.adjust(player);
            } else {
                pad.inspect(server, player);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
