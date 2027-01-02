package dev.anvilcraft.pigeonplus.event;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;

/** 优先从相邻储罐装药水，失败时继续执行玻璃瓶的其他发射行为。 */
public final class PotionBottleDispenseBehavior implements DispenseItemBehavior {
    private final DispenseItemBehavior fallback;

    public PotionBottleDispenseBehavior(DispenseItemBehavior fallback) {
        this.fallback = fallback;
    }

    @Override
    public ItemStack dispense(BlockSource source, ItemStack stack) {
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos pos = source.pos().relative(facing);
        ItemStack potion = PotionBottleFillEventListener.withdrawPotion(
            source.level(), pos, facing.getOpposite(), null, stack);
        if (potion == null) {
            return this.fallback.dispense(source, stack);
        }
        source.level().levelEvent(1000, source.pos(), 0);
        source.level().levelEvent(2000, source.pos(), facing.get3DDataValue());
        source.level().playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
        stack.shrink(1);
        if (stack.isEmpty()) {
            return potion;
        }
        ItemStack leftover = source.blockEntity().insertItem(potion);
        if (!leftover.isEmpty()) {
            DefaultDispenseItemBehavior.spawnItem(
                source.level(), leftover, 6, facing, DispenserBlock.getDispensePosition(source));
        }
        return stack;
    }
}
