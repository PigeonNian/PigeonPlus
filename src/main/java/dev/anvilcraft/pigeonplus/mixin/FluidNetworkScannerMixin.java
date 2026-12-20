package dev.anvilcraft.pigeonplus.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.anvilcraft.pigeonplus.block.AnvilPumpBlock;
import dev.anvilcraft.pigeonplus.block.entity.AnvilPumpBlockEntity;
import dev.dubhe.anvilcraft.api.fluid.network.FluidNetworkScanner;
import dev.dubhe.anvilcraft.block.fluid.PumpBlock;
import dev.dubhe.anvilcraft.block.state.Orientation;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 管网沿用本体的扫描和阀门规则，铁砧泵只提供连接朝向、工作状态与实际扬程。 */
@Mixin(FluidNetworkScanner.class)
public abstract class FluidNetworkScannerMixin {
    @ModifyExpressionValue(
        method = "scan",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"
        )
    )
    private static BlockState pigeonplus$scanPump(BlockState state) {
        return pigeonplus$pipeState(state);
    }

    @Inject(method = {"hasAnyConnectionToward", "isConnectablePump"}, at = @At("HEAD"), cancellable = true)
    private static void pigeonplus$connectableFace(BlockState state, Direction face, CallbackInfoReturnable<Boolean> cir) {
        if (state.getBlock() instanceof AnvilPumpBlock) {
            cir.setReturnValue(AnvilPumpBlock.isConnectableFace(state, face));
        }
    }

    @ModifyVariable(method = {"isPipePart", "enqueuePump"}, at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static BlockState pigeonplus$connectPump(BlockState state) {
        return pigeonplus$pipeState(state);
    }

    @Unique
    private static BlockState pigeonplus$pipeState(BlockState state) {
        if (!(state.getBlock() instanceof AnvilPumpBlock)) {
            return state;
        }
        // 扫描和入队都读取 ORIENTATION，铁砧泵只保存水平 FACING。转换仅用于计算，不写回世界。
        Orientation orientation = switch (AnvilPumpBlock.getOutputDirection(state)) {
            case NORTH -> Orientation.NORTH_UP;
            case SOUTH -> Orientation.SOUTH_UP;
            case WEST -> Orientation.WEST_UP;
            case EAST -> Orientation.EAST_UP;
            default -> throw new IllegalStateException("铁砧泵的朝向必须水平");
        };
        return ModBlocks.PUMP.getDefaultState().setValue(PumpBlock.ORIENTATION, orientation)
            .setValue(PumpBlock.POWERED, state.getValue(PumpBlock.POWERED));
    }

    @Inject(method = "isPumpWorking", at = @At("HEAD"), cancellable = true)
    private static void pigeonplus$working(Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (level.getBlockEntity(pos) instanceof AnvilPumpBlockEntity pump) {
            cir.setReturnValue(pump.canPump());
        }
    }

    @Inject(method = "pumpHalfLift", at = @At("HEAD"), cancellable = true)
    private static void pigeonplus$headlift(Level level, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (level.getBlockEntity(pos) instanceof AnvilPumpBlockEntity pump) {
            cir.setReturnValue(pump.getCurrentHeadlift());
        }
    }
}
