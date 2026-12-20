package dev.anvilcraft.pigeonplus.client.renderer.block;

import dev.anvilcraft.pigeonplus.block.NozzleBlock;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.client.renderer.blockentity.LargeCauldronRenderHooks;
import dev.dubhe.anvilcraft.client.support.FeatureRendererSupport;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.jspecify.annotations.Nullable;

/** 喷管连接方向决定大型炼药锅显示的附加部件。 */
public final class NozzleCauldronAttachment implements LargeCauldronRenderHooks.Handler {
    public static final StandaloneModelKey<BlockStateModel> TOP = new StandaloneModelKey<>(() -> "large_cauldron_top");
    public static final StandaloneModelKey<BlockStateModel> BOTTOM = new StandaloneModelKey<>(() -> "large_cauldron_bottom");

    @Override
    public boolean showVanillaFire(LargeCauldronBlockEntity tank) {
        return !NozzleExhaustUtil.hasAnyPropellant(tank);
    }

    @Override
    public LargeCauldronRenderHooks.@Nullable AfterRender extract(LargeCauldronBlockEntity tank, float partialTick) {
        Level level = tank.getLevel();
        if (level == null || !tank.isMainPart()) {
            return null;
        }
        var top = hasHorizontalNozzle(level, tank.getBlockPos()) ? FeatureRendererSupport.initialize(TOP, tank) : null;
        var bottom = hasBottomNozzle(level, tank.getBlockPos()) ? FeatureRendererSupport.initialize(BOTTOM, tank) : null;
        if (top == null && bottom == null) {
            return null;
        }
        return (pose, collector, light, overlay) -> {
            if (top != null) {
                top.submit(pose, collector, light, overlay, 0);
            }
            if (bottom != null) {
                bottom.submit(pose, collector, light, overlay, 0);
            }
        };
    }

    private static boolean hasBottomNozzle(Level level, BlockPos cauldronPos) {
        BlockPos nozzlePos = cauldronPos.below(NozzleExhaustUtil.NOZZLE_MAIN_OFFSET_Y);
        BlockState state = level.getBlockState(nozzlePos);
        return state.getBlock() instanceof NozzleBlock nozzle
            && nozzle.isMainPart(state)
            && state.getValue(NozzleBlock.FACING) == Direction.DOWN;
    }

    private static boolean hasHorizontalNozzle(Level level, BlockPos cauldronPos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos nozzlePos = cauldronPos.relative(direction, NozzleExhaustUtil.NOZZLE_MAIN_OFFSET_Y);
            BlockState state = level.getBlockState(nozzlePos);
            if (state.getBlock() instanceof NozzleBlock nozzle
                && nozzle.isMainPart(state)
                && state.getValue(NozzleBlock.FACING) == direction) {
                return true;
            }
        }
        return false;
    }
}
