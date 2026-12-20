package dev.anvilcraft.pigeonplus.rocket;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.block.NozzleBlock;
import dev.anvilcraft.pigeonplus.block.entity.RocketLaunchPadBlockEntity;
import dev.anvilcraft.pigeonplus.block.entity.RocketTankBlockEntity;
import dev.anvilcraft.pigeonplus.entity.LiquidRocketEntity;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil.JetPropellant;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import dev.dubhe.anvilcraft.init.block.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Objects;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

/** 通过管道使用的侧面接口加注，避免测试直接写入发射台恰好读取的部件。 */
@GameTestHolder(AnvilCraftPigeonPlus.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RocketTankGameTest {
    @GameTest(template = "stasis", timeoutTicks = 500)
    public static void launchWithSideFilledTanks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlockAndUpdate(base, AddonBlocks.ROCKET_LAUNCH_PAD.getDefaultState());
        var pad = (RocketLaunchPadBlockEntity) level.getBlockEntity(base);
        place(level, base.above(), AddonBlocks.NOZZLE.getDefaultState().setValue(NozzleBlock.FACING, Direction.DOWN));
        place(level, base.above(4), ModBlocks.LARGE_CAULDRON.getDefaultState());
        place(level, base.above(7), AddonBlocks.ROCKET_TANK.getDefaultState());
        place(level, base.above(10), AddonBlocks.ROCKET_TANK.getDefaultState());
        level.setBlockAndUpdate(base.above(13), AddonBlocks.ROCKET_CONTROLLER.getDefaultState());
        for (int x : new int[]{-2, 2}) {
            for (int z : new int[]{-2, 2}) {
                level.setBlockAndUpdate(base.offset(x, 1, z), AddonBlocks.ROCKET_LANDING_LEG.getDefaultState());
            }
        }
        var lower = port(level, base.above(8).east());
        var upper = port(level, base.above(11).east());
        fill(helper, upper, AddonFluids.LIQUID_OXYGEN.get());
        helper.assertTrue(pad.scan(level) == null, "只有液氧时不应允许发射");
        checkFuel(helper, pad, lower, AddonFluids.LIQUID_HYDROGEN.get(), JetPropellant.HYDROGEN);
        checkFuel(helper, pad, lower, AddonFluids.LIQUEFIED_BIOGAS.get(), JetPropellant.METHANE);
        var data = checkFuel(helper, pad, lower, ModFluids.OIL.get(), JetPropellant.KEROSENE);
        var outlet = Objects.requireNonNull(NozzleExhaustUtil.getStructuralOutletPos(level, base.above(2)));
        var rocket = LiquidRocketEntity.launch(level, data);
        if (rocket == null) {
            helper.fail("加满原油和液氧后未能发射");
            return;
        }
        helper.assertTrue(level.isEmptyBlock(base.above(7)), "起飞后储箱仍在地面");
        helper.assertTrue(rocket.outletCenter().equals(Vec3.atCenterOf(outlet)), "实体喷口与地面喷管错位");
        helper.assertTrue(rocket.throttle() > 0 && rocket.propellant() == data.recipe().renderType(), "点火时喷焰状态错误");
        helper.runAfterDelay(data.flight().halfTicks(), () -> {
            helper.assertTrue(rocket.outletCenter().y > outlet.getY() + 1, "喷口没有跟随火箭升空");
            helper.assertTrue(rocket.getBoundingBoxForCulling().contains(rocket.outletCenter().add(0, -4, 0)),
                "实体裁剪范围遗漏喷焰");
        });
        helper.runAfterDelay(data.flight().duration() + 5, () -> {
            helper.assertTrue(rocket.isRemoved(), "火箭未能着陆");
            var recipe = data.recipe();
            int fuel = data.flight().required(recipe.fuelAmount(), recipe.intervalTicks());
            int oxygen = data.flight().required(recipe.oxidizerAmount(), recipe.intervalTicks());
            checkRemainder(helper, base.above(8).east(), ModFluids.OIL.get(), fuel);
            checkRemainder(helper, base.above(11).east(), AddonFluids.LIQUID_OXYGEN.get(), oxygen);
            helper.assertTrue(pad.scan(level) != null, "返航后发射台应能再次识别余料");
            helper.succeed();
        });
    }

    private static void place(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlockAndUpdate(pos, state);
        state.getBlock().setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
    }

    private static IFluidHandler port(ServerLevel level, BlockPos pos) {
        return Objects.requireNonNull(level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.EAST),
            "储箱侧面缺少流体接口：" + pos);
    }

    private static void fill(GameTestHelper helper, IFluidHandler port, Fluid fluid) {
        int capacity = RocketTankBlockEntity.CAPACITY;
        helper.assertTrue(port.fill(new FluidStack(fluid, capacity), EXECUTE) == capacity, "侧面加注失败：" + fluid);
    }

    private static RocketLaunchPadBlockEntity.LaunchData checkFuel(
        GameTestHelper helper, RocketLaunchPadBlockEntity pad, IFluidHandler lower, Fluid fluid, JetPropellant propellant
    ) {
        lower.drain(Integer.MAX_VALUE, EXECUTE);
        fill(helper, lower, fluid);
        var data = Objects.requireNonNull(pad.scan(helper.getLevel()), "发射台未识别已加满的燃料：" + fluid);
        helper.assertTrue(data.recipe().renderType() == propellant, "选错喷管配方：" + fluid);
        return data;
    }

    private static void checkRemainder(GameTestHelper helper, BlockPos pos, Fluid fluid, int consumed) {
        FluidStack stack = port(helper.getLevel(), pos).getFluidInTank(0);
        helper.assertTrue(stack.is(fluid) && stack.getAmount() == RocketTankBlockEntity.CAPACITY - consumed,
            "返航后储箱侧面读取的流体或余量错误：" + stack);
    }
}
