package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.block.NozzleLightBlock;
import dev.anvilcraft.pigeonplus.fluid.GasFluid;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidInstance;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

public class GasEscapeUtil {
    private static final int DRAIN_GAS_ESCAPE_INTERVAL_TICKS = 5;
    private static final int DRAIN_GAS_ESCAPE_AMOUNT = FluidInstance.BUCKET_VOLUME / 4;

    private GasEscapeUtil() {
    }

    public static void escapeDrainGas(Level level, BlockPos pos, ResourceHandler<FluidResource> handler) {
        if (level.isClientSide()
            || level.getGameTime() % DRAIN_GAS_ESCAPE_INTERVAL_TICKS != 0
            || !isDrainAirExposed(level, pos)) {
            return;
        }
        for (int tank = 0; tank < handler.size(); tank++) {
            FluidResource stack = handler.getResource(tank);
            if (!(stack.getFluid() instanceof GasFluid)) {
                continue;
            }
            int amount = Math.min(DRAIN_GAS_ESCAPE_AMOUNT, handler.getAmountAsInt(tank));
            int drained = FluidTransactions.extract(handler, tank, stack, amount);
            if (drained > 0) {
                spawnDrainGasParticles((ServerLevel) level, pos, stack.toStack(drained));
            }
        }
    }

    /** 排气口（排水口）是否至少有一面朝着开阔空气，气体才会逸散。 */
    public static boolean isDrainAirExposed(Level level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos checkPos = pos.relative(direction);
            if (!level.isLoaded(checkPos)) {
                continue;
            }
            BlockState state = level.getBlockState(checkPos);
            if (NozzleLightBlock.isOpenSpace(state) && state.getFluidState().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasStoredBiogas(ResourceHandler<FluidResource> handler) {
        for (int tank = 0; tank < handler.size(); tank++) {
            FluidResource stack = handler.getResource(tank);
            if (!stack.isEmpty() && stack.getFluid() == AddonFluids.GASEOUS_BIOGAS.get()) {
                return true;
            }
        }
        return false;
    }

    private static void spawnDrainGasParticles(ServerLevel level, BlockPos pos, FluidStack gas) {
        RandomSource random = level.getRandom();
        DustParticleOptions particle = new DustParticleOptions(gasParticleColor(gas.getFluid()), 0.9f);
        Vec3 center = Vec3.atCenterOf(pos);
        int count = Math.clamp(gas.getAmount() / 40, 6, 18);
        for (int i = 0; i < count; i++) {
            Direction direction = Direction.getRandom(random);
            Vec3 normal = direction.getUnitVec3();
            Vec3 particlePos = center.add(normal.scale(0.48)).add(
                (random.nextDouble() - 0.5) * 0.35,
                (random.nextDouble() - 0.5) * 0.35,
                (random.nextDouble() - 0.5) * 0.35
            );
            Vec3 velocity = normal.scale(0.035 + random.nextDouble() * 0.045).add(
                (random.nextDouble() - 0.5) * 0.025,
                0.035 + random.nextDouble() * 0.035,
                (random.nextDouble() - 0.5) * 0.025
            );
            level.sendParticles(
                particle,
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

    private static int gasParticleColor(Fluid fluid) {
        if (fluid == AddonFluids.GASEOUS_BIOGAS.get()) {
            return 0x6B8F3D;
        }
        if (fluid == AddonFluids.COMPRESSED_AIR.get()) {
            return 0xD9F2FF;
        }
        return 0xCCD9E6;
    }
}
