package dev.anvilcraft.pigeonplus.event;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.fluid.PotionBottleTypes;
import dev.anvilcraft.pigeonplus.fluid.PotionFluidUtil;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.dubhe.anvilcraft.api.fluid.LargeCauldronFluidHandler;
import dev.dubhe.anvilcraft.block.LargeCauldronBlock;
import dev.dubhe.anvilcraft.block.container.LargeFluidTankBlock;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.block.entity.LargeFluidTankBlockEntity;
import dev.dubhe.anvilcraft.block.entity.StorageFluidPortBlockEntity;
import dev.dubhe.anvilcraft.block.entity.TankFluidLayer;
import dev.dubhe.anvilcraft.block.logistics.storage.StorageFluidPortBlock;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

import static dev.anvilcraft.pigeonplus.fluid.PotionBottleFluidHandler.FLUID_PER_BOTTLE;

@EventBusSubscriber(modid = AnvilCraftPigeonPlus.MOD_ID)
public class PotionBottleFillEventListener {
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        ItemStack held = event.getItemStack();
        if (PotionBottleTypes.isPotion(held)) {
            // 创造储罐需要先读取实瓶的流体能力来设置无限供应标记。
            if (!level.getBlockState(pos).is(ModBlocks.CREATIVE_FLUID_TANK)) {
                var handler = level.getCapability(Capabilities.Fluid.BLOCK, pos, event.getFace());
                if (handler != null) {
                    depositPotion(event, player, level, pos, handler, held);
                }
            }
            return;
        }
        BlockHitResult hit = event.getHitVec();
        ItemStack filled = withdrawPotion(level, pos, hit.getDirection(), hit, held);
        if (filled == null) {
            return;
        }
        if (!level.isClientSide()) {
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, 1);
        }
        player.setItemInHand(event.getHand(), ItemUtils.createFilledResult(held, player, filled));
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    static @Nullable ItemStack withdrawPotion(
        Level level, BlockPos pos, Direction side, @Nullable BlockHitResult hit, ItemStack bottle
    ) {
        Item filledItem = PotionBottleTypes.filledFor(bottle);
        if (filledItem == null) {
            return null;
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof LargeCauldronBlock) {
            LargeCauldronBlockEntity main = LargeCauldronBlockEntity.getMain(level, pos, state);
            if (main == null) {
                return null;
            }
            ResourceHandler<FluidResource> view;
            if (hit == null) {
                view = main.getAutomationFluidHandler(side);
            } else {
                // 与大锅手动交互使用相同的内底高度和可用液柱高度。
                double minY = main.getBlockPos().getY() - 0.5;
                double fraction = Math.clamp((hit.getLocation().y - minY) / 2.25, 0, 1);
                int accessible = Math.max(1, (int) Math.ceil(fraction * LargeCauldronFluidHandler.totalCapacity()));
                view = main.getFluids().sideAccess(accessible);
            }
            return fillFromSlot(view, 0, filledItem, level.isClientSide());
        }
        if (state.getBlock() instanceof LargeFluidTankBlock tank) {
            BlockPos mainPos = tank.getMainPartPos(pos, state);
            if (!(level.getBlockEntity(mainPos) instanceof LargeFluidTankBlockEntity main)) {
                return null;
            }
            // 发射器没有准星，按目标方块接触面的中心高度取液。
            double hitY = hit == null ? pos.getY() + (1 + side.getStepY()) * 0.5 : hit.getLocation().y;
            var layers = TankFluidLayer.of(main.getStoredFluids(), main.isEnhanced());
            FluidStack selected = TankFluidLayer.atHeight(layers, hitY - mainPos.getY());
            if (selected.isEmpty()) {
                return null;
            }
            // 渲染排序与存储槽顺序不同，同一药水流体还需区分药水组件。
            var handler = main.getFluidHandler();
            for (int index = 0; index < handler.size(); index++) {
                if (handler.getResource(index).matches(selected)) {
                    return fillFromSlot(handler, index, filledItem, level.isClientSide());
                }
            }
            return null;
        }
        var handler = level.getCapability(Capabilities.Fluid.BLOCK, pos, side);
        if (handler != null) {
            for (int index = 0; index < handler.size(); index++) {
                if (!handler.getResource(index).isEmpty()) {
                    return fillFromSlot(handler, index, filledItem, level.isClientSide());
                }
            }
        }
        return null;
    }

    private static @Nullable ItemStack fillFromSlot(
        ResourceHandler<FluidResource> handler, int index, Item filledItem, boolean simulate
    ) {
        FluidResource resource = handler.getResource(index);
        if (resource.isEmpty()) {
            return null;
        }
        PotionContents contents = PotionFluidUtil.getContents(resource.toStack(FLUID_PER_BOTTLE));
        if (contents == null) {
            return null;
        }
        try (Transaction transaction = Transaction.openRoot()) {
            if (handler.extract(index, resource, FLUID_PER_BOTTLE, transaction) != FLUID_PER_BOTTLE) {
                return null;
            }
            if (!simulate) {
                transaction.commit();
            }
        }
        ItemStack filled = new ItemStack(filledItem);
        filled.set(DataComponents.POTION_CONTENTS, contents);
        return filled;
    }

    private static void depositPotion(
        PlayerInteractEvent.RightClickBlock event,
        Player player,
        Level level,
        BlockPos pos,
        ResourceHandler<FluidResource> handler,
        ItemStack potion
    ) {
        PotionContents contents = potion.get(DataComponents.POTION_CONTENTS);
        if (contents == null) {
            return;
        }
        FluidStack toFill =
            PotionFluidUtil.withContents(new FluidStack(AddonFluids.POTION.get(), FLUID_PER_BOTTLE), contents);
        try (Transaction transaction = Transaction.openRoot()) {
            if (handler.insert(FluidResource.of(toFill), FLUID_PER_BOTTLE, transaction) != FLUID_PER_BOTTLE) {
                return;
            }
            if (!level.isClientSide()) {
                transaction.commit();
            }
        }
        if (!level.isClientSide()) {
            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            markFilledPort(level, pos);
        }
        player.setItemInHand(
            event.getHand(),
            ItemUtils.createFilledResult(potion, player, PotionBottleTypes.emptyFor(potion))
        );
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private static void markFilledPort(Level level, BlockPos pos) {
        if (!(level.getBlockState(pos).getBlock() instanceof StorageFluidPortBlock)
            || !(level.getBlockEntity(pos) instanceof StorageFluidPortBlockEntity port)) {
            return;
        }
        FluidStack stored = port.getFluid();
        if (!stored.isEmpty()) {
            port.markFluid(stored);
        }
    }
}
