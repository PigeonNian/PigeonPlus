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
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

public final class AirIntakeFluidHandler extends SnapshotJournal<Integer>
    implements ResourceHandler<FluidResource>, InfiniteGasPressureSource, GasDisplayFillProvider {
    public static final int CAPACITY = 4000;

    private final AirIntakeBlockEntity blockEntity;
    private int pendingIntake;
    private long cachedGameTime = Long.MIN_VALUE;
    private boolean cachedPumped;

    public AirIntakeFluidHandler(AirIntakeBlockEntity blockEntity) {
        this.blockEntity = blockEntity;
    }

    private @Nullable Level level() {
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
        return this.faceOpen(level) && this.pumpRunning(level);
    }

    private boolean faceOpen(Level level) {
        BlockPos front = this.pos().relative(this.blockEntity.intakeDirection());
        if (!level.isLoaded(front)) {
            return false;
        }
        BlockState state = level.getBlockState(front);
        return NozzleLightBlock.isOpenSpace(state) && state.getFluidState().isEmpty();
    }

    // 同一 tick 内网络状态不会变，压缩空气源会被每个端点反复查询，故按游戏时间缓存。
    private boolean pumpRunning(Level level) {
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
        return this.canIntake() ? 1f : 0f;
    }

    @Override
    public int size() {
        return 1;
    }

    @Override
    public FluidResource getResource(int index) {
        return this.canIntake() ? FluidResource.of(AddonFluids.COMPRESSED_AIR.get()) : FluidResource.EMPTY;
    }

    @Override
    public long getAmountAsLong(int index) {
        return this.canIntake() ? CAPACITY : 0;
    }

    @Override
    public long getCapacityAsLong(int index, FluidResource resource) {
        return CAPACITY;
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return false;
    }

    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        return 0;
    }

    @Override
    public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
        if (amount <= 0 || resource.isEmpty() || !resource.equals(this.getResource(index))) {
            return 0;
        }
        int extracted = Math.min(amount, CAPACITY);
        // 管网会在子事务里试抽，只有最终提交的流量才产生粒子。
        this.updateSnapshots(transaction);
        this.pendingIntake += extracted;
        return extracted;
    }

    @Override
    protected Integer createSnapshot() {
        return this.pendingIntake;
    }

    @Override
    protected void revertToSnapshot(Integer snapshot) {
        this.pendingIntake = snapshot;
    }

    @Override
    protected void onRootCommit(Integer originalState) {
        int amount = this.pendingIntake;
        this.pendingIntake = 0;
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        RandomSource random = serverLevel.getRandom();
        int count = Math.clamp(amount / 80, 2, 8);
        Vec3 center = Vec3.atCenterOf(this.pos());
        Direction intake = this.blockEntity.intakeDirection();
        Vec3 front = center.add(intake.getUnitVec3().scale(0.55));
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
