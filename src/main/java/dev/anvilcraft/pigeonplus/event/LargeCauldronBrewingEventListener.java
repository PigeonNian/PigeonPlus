package dev.anvilcraft.pigeonplus.event;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.fluid.PotionBrewingHelper;
import dev.dubhe.anvilcraft.api.event.AnvilEvent;
import dev.dubhe.anvilcraft.api.fluid.LargeCauldronFluidHandler;
import dev.dubhe.anvilcraft.api.itemhandler.LargeCauldronInputHandler;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = AnvilCraftPigeonPlus.MOD_ID)
public class LargeCauldronBrewingEventListener {
    // 一次酿造 8B，对应大型炼药锅的 8 个储罐各 1 桶。
    private static final int BREW_AMOUNT = 8000;

    private static @Nullable Level lastLevel;
    private static @Nullable BlockPos lastPos;
    private static long lastTick = Long.MIN_VALUE;

    @SubscribeEvent
    public static void onAnvilLand(AnvilEvent.OnLand event) {
        tryBrew(event.getLevel(), event.getPos());
    }

    @SubscribeEvent
    public static void onGiantAnvilLand(AnvilEvent.GiantOnLand event) {
        tryBrew(event.getLevel(), event.getPos());
    }

    private static void tryBrew(ServerLevel level, BlockPos anvilPos) {
        LargeCauldronBlockEntity main = findCauldron(level, anvilPos);
        if (main == null) {
            return;
        }
        // 按结构主部件去重：3x3 的锅会对每个顶块各触发一次 OnLand（共 9 次），
        // 按事件位置去重拦不住，会让一次砸落酿造 9 次。
        if (isDuplicate(level, main.getBlockPos())) {
            return;
        }
        LargeCauldronFluidHandler fluids = main.getFluids();
        // 必须用 getInputHandler()：getInput() 在非处理状态下返回 EMPTY_HANDLER，恒为空。
        LargeCauldronInputHandler input = main.getInputHandler();
        if (BrewingBlender.hasBulkBrewingBlenderArrayBelow(
            level, main.getBlockPos(), level.getBlockState(main.getBlockPos()))) {
            if (brewAny(level, fluids, input)) {
                level.playSound(null, main.getBlockPos(), SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1, 1);
                // 热量来自燃烧加热器时扣一份燃烧时间；电加热不烧燃料。
                BrewingBlender.consumeBulkBrewingFuel(
                    level, main.getBlockPos(), level.getBlockState(main.getBlockPos()));
                return;
            }
        }
        // 锅内可能同时存在多种药水，逐个尝试，取第一个有可用配方的。
        // 只看第一种会让「迅捷排在粗制之前」时永远酿不动粗制。
        if (PotionBrewingHelper.tryMakeSoaked(fluids, input, main.getOutputHandler())) {
            level.playSound(null, main.getBlockPos(), SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    private static boolean brewAny(
        ServerLevel level,
        LargeCauldronFluidHandler fluids,
        LargeCauldronInputHandler input
    ) {
        FluidStack weaknessBase = FluidStack.EMPTY;
        PotionBrewingHelper.Selection weakness = null;
        for (FluidStack stored : fluids.copyFluids()) {
            if (stored.isEmpty()) {
                continue;
            }
            PotionContents contents = PotionBrewingHelper.resolveContents(stored);
            if (contents == null) {
                continue;
            }
            PotionBrewingHelper.Selection selection = PotionBrewingHelper.select(level, contents, input);
            if (selection == null) {
                continue;
            }
            // 排在前面的水层不能抢走后续液层转化所需的发酵蜘蛛眼。
            if (selection.result().is(Potions.WEAKNESS)) {
                if (weakness == null) {
                    weaknessBase = stored;
                    weakness = selection;
                }
                continue;
            }
            if (PotionBrewingHelper.brew(fluids, input, stored, selection, Math.min(stored.getAmount(), BREW_AMOUNT))) {
                return true;
            }
        }
        return weakness != null && PotionBrewingHelper.brew(
            fluids, input, weaknessBase, weakness, Math.min(weaknessBase.getAmount(), BREW_AMOUNT)
        );
    }

    private static boolean isDuplicate(Level level, BlockPos pos) {
        long tick = level.getGameTime();
        if (level == lastLevel && pos.equals(lastPos) && tick == lastTick) {
            return true;
        }
        lastLevel = level;
        lastPos = pos;
        lastTick = tick;
        return false;
    }

    private static @Nullable LargeCauldronBlockEntity findCauldron(Level level, BlockPos anvilPos) {
        for (BlockPos pos : BlockPos.betweenClosed(
            anvilPos.offset(-1, -1, -1), anvilPos.offset(1, -1, 1))) {
            BlockState state = level.getBlockState(pos);
            if (!state.is(ModBlocks.LARGE_CAULDRON)) {
                continue;
            }
            LargeCauldronBlockEntity main = LargeCauldronBlockEntity.getMain(level, pos, state);
            if (main != null && main.isMainPart()) {
                return main;
            }
        }
        return null;
    }
}
