package dev.anvilcraft.pigeonplus.event;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.fluid.PotionBrewingHelper;
import dev.dubhe.anvilcraft.api.event.AnvilEvent;
import dev.dubhe.anvilcraft.block.entity.FishTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = AnvilCraftPigeonPlus.MOD_ID)
public class FishTankBrewingEventListener {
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
        FishTankBlockEntity tank = findTank(level, anvilPos);
        if (tank == null) {
            return;
        }
        BlockPos tankPos = tank.getBlockPos();
        // 按鱼缸位置去重：巨型铁砧会对下方每个方块各触发一次，按事件位置去重拦不住。
        if (isDuplicate(level, tankPos)) {
            return;
        }
        var fluids = tank.getFluidHandler();
        FluidStack stored = fluids.getStack();
        var input = tank.getInput();
        PotionContents contents = PotionBrewingHelper.resolveContents(stored);
        if (contents != null && BrewingBlender.hasBrewingBlenderBelow(level, tankPos)) {
            PotionBrewingHelper.Selection selection =
                PotionBrewingHelper.select(level, contents, input);
            if (selection != null && PotionBrewingHelper.brew(fluids, input, stored, selection, stored.getAmount())) {
                level.playSound(null, tankPos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1, 1);
                return;
            }
        }
        if (PotionBrewingHelper.tryMakeSoaked(fluids, input, tank.getOutputHandler())) {
            level.playSound(null, tankPos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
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

    private static @Nullable FishTankBlockEntity findTank(Level level, BlockPos anvilPos) {
        if (level.getBlockEntity(anvilPos.below()) instanceof FishTankBlockEntity direct) {
            return direct;
        }
        // 巨型铁砧是 3x3，getPos 未必落在鱼缸正上方，退化为扫下方一层 3x3。
        for (BlockPos pos : BlockPos.betweenClosed(
            anvilPos.offset(-1, -1, -1), anvilPos.offset(1, -1, 1))) {
            if (level.getBlockEntity(pos) instanceof FishTankBlockEntity tank) {
                return tank;
            }
        }
        return null;
    }
}
