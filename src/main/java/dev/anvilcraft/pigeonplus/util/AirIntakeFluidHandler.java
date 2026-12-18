package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.block.AnvilPumpBlock;
import dev.anvilcraft.pigeonplus.block.NozzleLightBlock;
import dev.anvilcraft.pigeonplus.block.entity.AirIntakeBlockEntity;
import dev.anvilcraft.pigeonplus.block.entity.AnvilPumpBlockEntity;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.dubhe.anvilcraft.api.fluid.GasDisplayFillProvider;
import dev.dubhe.anvilcraft.api.fluid.network.FluidNetworkScanner;
import dev.dubhe.anvilcraft.api.fluid.network.FluidPipeNetwork;
import dev.dubhe.anvilcraft.api.fluid.network.InfiniteGasPressureSource;
import dev.dubhe.anvilcraft.block.entity.fluid.PumpBlockEntity;
import dev.dubhe.anvilcraft.block.fluid.PumpBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.NotNull;

public final class AirIntakeFluidHandler implements IFluidHandler, InfiniteGasPressureSource, GasDisplayFillProvider {
    public static final int CAPACITY = 4000;

    private final AirIntakeBlockEntity blockEntity;
    private long cachedGameTime = Long.MIN_VALUE;
    private boolean cachedPumped;

    public AirIntakeFluidHandler(AirIntakeBlockEntity blockEntity) {
        this.blockEntity = blockEntity;
    }

    private Level level() {
        return this.blockEntity.getLevel();
    }

    private BlockPos pos() {
        return this.blockEntity.getBlockPos();
    }

    public boolean canIntake() {
        Level level = this.level();
        if (level == null) {
            return false;
        }
        return this.faceOpen() && this.pumpRunning();
    }

    private boolean faceOpen() {
        Level level = this.level();
        BlockPos front = this.pos().relative(this.blockEntity.intakeDirection());
        if (!level.isLoaded(front)) {
            return false;
        }
        BlockState state = level.getBlockState(front);
        return NozzleLightBlock.isOpenSpace(state) && state.getFluidState().isEmpty();
    }

    // 同一 tick 内网络状态不会变，压缩空气源会被每个端点反复查询，故按游戏时间缓存。
    private boolean pumpRunning() {
        Level level = this.level();
        long now = level.getGameTime();
        if (now == this.cachedGameTime) {
            return this.cachedPumped;
        }
        this.cachedGameTime = now;
        this.cachedPumped = hasWorkingPump(level, this.pos(), this.blockEntity.portDirection());
        return this.cachedPumped;
    }

    @Override
    public boolean isSupplyingInfiniteGasPressure() {
        return this.canIntake();
    }

    @Override
    public float gasDisplayFill(FluidStack gas) {
        return this.canIntake() ? 1.0F : 0.0F;
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public @NotNull FluidStack getFluidInTank(int tank) {
        return this.canIntake()
            ? new FluidStack(AddonFluids.COMPRESSED_AIR.get(), CAPACITY)
            : FluidStack.EMPTY;
    }

    @Override
    public int getTankCapacity(int tank) {
        return CAPACITY;
    }

    /** 进气口不接受任何流体：它只产出压缩空气。 */
    @Override
    public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
        return false;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return 0;
    }

    @Override
    public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
        if (!resource.getFluid().isSame(AddonFluids.COMPRESSED_AIR.get()) || !this.canIntake()) {
            return FluidStack.EMPTY;
        }
        int amount = Math.min(resource.getAmount(), CAPACITY);
        this.spawnIntakeParticles(amount, action);
        return resource.copyWithAmount(amount);
    }

    @Override
    public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
        if (!this.canIntake()) {
            return FluidStack.EMPTY;
        }
        int amount = Math.min(maxDrain, CAPACITY);
        this.spawnIntakeParticles(amount, action);
        return new FluidStack(AddonFluids.COMPRESSED_AIR.get(), amount);
    }

    private void spawnIntakeParticles(int amount, FluidAction action) {
        if (action != FluidAction.EXECUTE || amount <= 0 || !(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        RandomSource random = serverLevel.getRandom();
        int count = Math.clamp(amount / 80, 2, 8);
        Vec3 center = Vec3.atCenterOf(this.pos());
        Direction intake = this.blockEntity.intakeDirection();
        Vec3 front = center.add(Vec3.atLowerCornerOf(intake.getNormal()).scale(0.55));
        for (int i = 0; i < count; i++) {
            Vec3 offset = new Vec3(
                (random.nextDouble() - 0.5) * 0.75,
                (random.nextDouble() - 0.5) * 0.75,
                (random.nextDouble() - 0.5) * 0.75
            );
            Vec3 particlePos = front.add(offset);
            Vec3 velocity = center.subtract(particlePos)
                .normalize()
                .scale(0.06 + random.nextDouble() * 0.07)
                .add(
                    (random.nextDouble() - 0.5) * 0.015,
                    (random.nextDouble() - 0.5) * 0.015,
                    (random.nextDouble() - 0.5) * 0.015
                );
            serverLevel.sendParticles(
                ParticleTypes.CLOUD,
                particlePos.x,
                particlePos.y,
                particlePos.z,
                0,
                velocity.x,
                velocity.y,
                velocity.z,
                1.0
            );
        }
    }

    private static boolean hasWorkingPump(Level level, BlockPos pos, Direction port) {
        BlockPos portPos = pos.relative(port);
        if (!level.isLoaded(portPos)) {
            return false;
        }
        // 泵直接贴在泵接口上也算工作，此时没有管道网络可扫描。
        if (isPumpWorking(level, portPos)) {
            return true;
        }
        if (!FluidNetworkScanner.isPipePart(level.getBlockState(portPos))) {
            return false;
        }
        FluidPipeNetwork network = FluidNetworkScanner.scan(level, portPos);
        if (network == null) {
            return false;
        }
        for (BlockPos part : network.getParts()) {
            if (isPumpWorking(level, part)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPumpWorking(Level level, BlockPos pumpPos) {
        BlockState state = level.getBlockState(pumpPos);
        // 铁砧泵没有 OVERLOAD 属性，只能查 POWERED；工作条件与本体泵同为 canPump()。
        if (state.getBlock() instanceof AnvilPumpBlock) {
            return !state.getValue(PumpBlock.POWERED)
                && level.getBlockEntity(pumpPos) instanceof AnvilPumpBlockEntity pump
                && pump.canPump();
        }
        if (!(state.getBlock() instanceof PumpBlock)) {
            return false;
        }
        return !state.getValue(PumpBlock.POWERED)
            && !state.getValue(PumpBlock.OVERLOAD)
            && level.getBlockEntity(pumpPos) instanceof PumpBlockEntity pbe
            && pbe.canPump();
    }
}
