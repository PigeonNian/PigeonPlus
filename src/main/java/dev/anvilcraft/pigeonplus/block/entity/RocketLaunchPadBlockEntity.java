package dev.anvilcraft.pigeonplus.block.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.block.NozzleBlock;
import dev.anvilcraft.pigeonplus.block.RocketTankBlock;
import dev.anvilcraft.pigeonplus.entity.LiquidRocketEntity;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.anvilcraft.pigeonplus.init.AddonRecipeTypes;
import dev.anvilcraft.pigeonplus.recipe.NozzleJetRecipe;
import dev.anvilcraft.pigeonplus.rocket.RocketFlight;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.block.state.Cube3x3PartHalf;
import dev.dubhe.anvilcraft.block.state.DirectionCube3x3PartHalf;
import dev.dubhe.anvilcraft.recipe.sync.RecipesRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** 发射台负责识别固定规格箭体、倒计时以及起飞前最后一次检查。 */
public final class RocketLaunchPadBlockEntity extends BlockEntity {
    private static final int COUNTDOWN_TICKS = 100;
    private static final int MIN_HEIGHT = 32;
    private static final int MAX_HEIGHT = 512;
    private static final int HEIGHT_STEP = 32;

    private int countdown;
    private int targetHeight = 128;
    private String lastError = "message.anvilcraft_pigeon_plus.rocket.invalid";

    public RocketLaunchPadBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ROCKET_LAUNCH_PAD.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, RocketLaunchPadBlockEntity pad) {
        if (level.isClientSide() || pad.countdown <= 0 || !(level instanceof ServerLevel server)) {
            return;
        }
        pad.countdown--;
        pad.setChanged();
        if (pad.countdown > 0) {
            if (pad.countdown % 20 == 0) {
                pad.notifyNearby(server, Component.translatable(
                    "message.anvilcraft_pigeon_plus.rocket.countdown", pad.countdown / 20));
            }
            return;
        }
        LaunchData data = pad.scan(server);
        if (data == null) {
            pad.notifyNearby(server, Component.translatable(pad.lastError));
            pad.setChanged();
            return;
        }
        LiquidRocketEntity rocket = LiquidRocketEntity.launch(server, data);
        if (rocket == null) {
            pad.lastError = "message.anvilcraft_pigeon_plus.rocket.spawn_failed";
            pad.notifyNearby(server, Component.translatable(pad.lastError));
            pad.setChanged();
            return;
        }
        pad.notifyNearby(server, Component.translatable("message.anvilcraft_pigeon_plus.rocket.launch"));
        pad.setChanged();
    }

    public boolean start(ServerLevel level, Player player) {
        if (this.countdown > 0) {
            player.sendOverlayMessage(Component.translatable(
                "message.anvilcraft_pigeon_plus.rocket.countdown", Math.ceilDiv(this.countdown, 20)));
            return false;
        }
        if (this.scan(level) == null) {
            player.sendOverlayMessage(Component.translatable(this.lastError));
            return false;
        }
        this.countdown = COUNTDOWN_TICKS;
        this.setChanged();
        player.sendOverlayMessage(Component.translatable(
            "message.anvilcraft_pigeon_plus.rocket.countdown", COUNTDOWN_TICKS / 20));
        return true;
    }

    public void inspect(ServerLevel level, Player player) {
        LaunchData data = this.scan(level);
        if (data == null) {
            player.sendOverlayMessage(Component.translatable(this.lastError));
            return;
        }
        RocketFlight flight = data.flight();
        player.sendOverlayMessage(Component.translatable(
            "message.anvilcraft_pigeon_plus.rocket.ready", data.tankFluids().size(), this.targetHeight,
            flight.duration()));
    }

    public void adjust(Player player) {
        this.targetHeight = this.targetHeight >= MAX_HEIGHT ? MIN_HEIGHT : this.targetHeight + HEIGHT_STEP;
        this.setChanged();
        player.sendOverlayMessage(Component.translatable(
            "message.anvilcraft_pigeon_plus.rocket.height", this.targetHeight));
    }

    @Nullable
    public LaunchData scan(ServerLevel level) {
        BlockPos base = this.worldPosition;
        BlockState nozzleState = level.getBlockState(base.above(2));
        if (!(nozzleState.getBlock() instanceof NozzleBlock nozzle)
            || !nozzle.isMainPart(nozzleState)
            || nozzleState.getValue(NozzleBlock.FACING) != Direction.DOWN
            || !isComplete(level, base.above(2), nozzle, nozzleState)) {
            this.lastError = "message.anvilcraft_pigeon_plus.rocket.need_nozzle";
            return null;
        }

        BlockPos cauldronPos = base.above(5);
        Block cauldronBlock = level.getBlockState(cauldronPos).getBlock();
        if (!(level.getBlockEntity(cauldronPos) instanceof LargeCauldronBlockEntity cauldron)
            || !cauldron.isMainPart()
            || !isCauldronComplete(level, cauldronPos, cauldronBlock)) {
            this.lastError = "message.anvilcraft_pigeon_plus.rocket.need_cauldron";
            return null;
        }

        List<FluidStack> tankFluids = new ArrayList<>();
        int tanks = 0;
        for (int i = 0; i < 4; i++) {
            BlockPos tankPos = base.above(8 + i * 3);
            BlockState tankState = level.getBlockState(tankPos);
            if (!(tankState.getBlock() instanceof RocketTankBlock tank)
                || tankState.getValue(RocketTankBlock.PART) != Cube3x3PartHalf.MID_CENTER
                || !isComplete(level, tankPos, tank, tankState)) {
                break;
            }
            RocketTankBlockEntity tankEntity = RocketTankBlockEntity.getMain(level, tankPos);
            if (tankEntity == null) {
                this.lastError = "message.anvilcraft_pigeon_plus.rocket.need_tank";
                return null;
            }
            FluidStack fluid = tankEntity.fluidStack().copy();
            AnvilCraftPigeonPlus.LOGGER.debug("火箭发射台 {}，储箱主块 {}，流体 {}，数量 {} mB",
                base, tankEntity.getBlockPos(), BuiltInRegistries.FLUID.getKey(fluid.getFluid()), fluid.getAmount());
            tankFluids.add(fluid);
            tanks++;
        }
        if (tanks == 0) {
            this.lastError = "message.anvilcraft_pigeon_plus.rocket.need_tank";
            return null;
        }

        BlockPos controllerPos = base.above(7 + tanks * 3);
        if (!level.getBlockState(controllerPos).is(AddonBlocks.ROCKET_CONTROLLER.get())) {
            this.lastError = "message.anvilcraft_pigeon_plus.rocket.need_controller";
            return null;
        }
        for (int x : new int[] {-2, 2}) {
            for (int z : new int[] {-2, 2}) {
                if (!level.getBlockState(base.offset(x, 1, z)).is(AddonBlocks.ROCKET_LANDING_LEG.get())) {
                    this.lastError = "message.anvilcraft_pigeon_plus.rocket.need_legs";
                    return null;
                }
            }
        }

        NozzleJetRecipe recipe = findRecipe(level, tankFluids);
        if (recipe == null) {
            this.lastError = "message.anvilcraft_pigeon_plus.rocket.need_propellant";
            return null;
        }
        int total = tankFluids.stream().mapToInt(FluidStack::getAmount).sum();
        RocketFlight flight;
        try {
            flight = RocketFlight.plan(this.targetHeight, tanks, total, recipe);
        } catch (IllegalArgumentException error) {
            this.lastError = "message.anvilcraft_pigeon_plus.rocket.weak_thrust";
            return null;
        }
        int fuel = totalMatching(tankFluids, recipe::acceptsFuel);
        int oxidizer = totalMatching(tankFluids, recipe.oxidizer()::test);
        int fuelRequired = required(flight, recipe.fuelAmount(), recipe.intervalTicks());
        int oxidizerRequired = required(flight, recipe.oxidizerAmount(), recipe.intervalTicks());
        AnvilCraftPigeonPlus.LOGGER.debug(
            "火箭发射台 {} 选中 {}，燃料可用/需求 {}/{} mB，氧化剂可用/需求 {}/{} mB",
            base, recipe.renderType(), fuel, fuelRequired, oxidizer, oxidizerRequired);
        if (fuel < fuelRequired || oxidizer < oxidizerRequired) {
            this.lastError = "message.anvilcraft_pigeon_plus.rocket.not_enough_fuel";
            return null;
        }

        List<RocketPiece> pieces = capture(level, base, nozzle, nozzleState, cauldronBlock, tanks);
        if (pieces == null) {
            this.lastError = "message.anvilcraft_pigeon_plus.rocket.need_cauldron";
            return null;
        }
        List<FluidStack> cauldronFluids = new ArrayList<>();
        for (int i = 0; i < cauldron.getFluids().size(); i++) {
            cauldronFluids.add(cauldron.getFluids().getFluidInTank(i).copy());
        }
        return new LaunchData(base, pieces, tankFluids, cauldronFluids, cauldron.isIgnited(), tanks, flight, recipe);
    }

    private static int required(RocketFlight flight, int amount, int intervalTicks) {
        return flight.required(amount, intervalTicks);
    }

    private static int totalMatching(List<FluidStack> fluids, java.util.function.Predicate<FluidStack> predicate) {
        return fluids.stream().filter(stack -> !stack.isEmpty() && predicate.test(stack)).mapToInt(FluidStack::getAmount).sum();
    }

    @Nullable
    private static NozzleJetRecipe findRecipe(ServerLevel level, List<FluidStack> fluids) {
        var recipes = RecipesRecord.getRecipes(level);
        if (recipes == null) {
            return null;
        }
        var jetRecipes = recipes.byType(AddonRecipeTypes.NOZZLE_JET_TYPE.get());
        AnvilCraftPigeonPlus.LOGGER.debug("火箭发射台配方扫描：找到 {} 个 nozzle_jet 配方", jetRecipes.size());
        NozzleJetRecipe best = null;
        for (var holder : jetRecipes) {
            NozzleJetRecipe recipe = holder.value();
            boolean fuel = fluids.stream().anyMatch(stack -> !stack.isEmpty() && recipe.acceptsFuel(stack));
            boolean oxidizer = fluids.stream().anyMatch(stack -> !stack.isEmpty() && recipe.oxidizer().test(stack));
            AnvilCraftPigeonPlus.LOGGER.debug(
                "火箭发射台配方 {}：fuelMatch={}，oxidizerMatch={}，priority={}",
                holder.id(), fuel, oxidizer, recipe.priority());
            if (fuel && oxidizer && (best == null || recipe.priority() > best.priority())) {
                best = recipe;
            }
        }
        return best;
    }

    private static boolean isComplete(ServerLevel level, BlockPos mainPos, NozzleBlock block, BlockState mainState) {
        for (DirectionCube3x3PartHalf part : DirectionCube3x3PartHalf.values()) {
            BlockPos pos = mainPos.offset(block.offsetFrom(mainState, part));
            BlockState state = level.getBlockState(pos);
            if (!state.is(block) || state.getValue(NozzleBlock.PART) != part) {
                return false;
            }
        }
        return true;
    }

    private static boolean isComplete(ServerLevel level, BlockPos mainPos, RocketTankBlock block, BlockState mainState) {
        for (Cube3x3PartHalf part : Cube3x3PartHalf.values()) {
            BlockPos pos = mainPos.offset(block.offsetFrom(mainState, part));
            BlockState state = level.getBlockState(pos);
            if (!state.is(block) || state.getValue(RocketTankBlock.PART) != part) {
                return false;
            }
        }
        return true;
    }

    private static boolean isCauldronComplete(ServerLevel level, BlockPos mainPos, Block block) {
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (!level.getBlockState(mainPos.offset(x, y, z)).is(block)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static @Nullable List<RocketPiece> capture(
        ServerLevel level, BlockPos base, NozzleBlock nozzle, BlockState nozzleState, Block cauldronBlock, int tanks
    ) {
        List<RocketPiece> pieces = new ArrayList<>();
        for (DirectionCube3x3PartHalf part : DirectionCube3x3PartHalf.values()) {
            BlockPos pos = base.above(2).offset(nozzle.offsetFrom(nozzleState, part));
            pieces.add(new RocketPiece(pos.subtract(base), level.getBlockState(pos)));
        }
        BlockPos cauldronPos = base.above(5);
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    BlockPos pos = cauldronPos.offset(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (!state.is(cauldronBlock)) {
                        return null;
                    }
                    pieces.add(new RocketPiece(pos.subtract(base), state));
                }
            }
        }
        for (int i = 0; i < tanks; i++) {
            BlockPos tankPos = base.above(8 + i * 3);
            BlockState mainState = level.getBlockState(tankPos);
            RocketTankBlock tank = (RocketTankBlock) mainState.getBlock();
            for (Cube3x3PartHalf part : Cube3x3PartHalf.values()) {
                BlockPos pos = tankPos.offset(tank.offsetFrom(mainState, part));
                pieces.add(new RocketPiece(pos.subtract(base), level.getBlockState(pos)));
            }
        }
        BlockPos controllerPos = base.above(7 + tanks * 3);
        pieces.add(new RocketPiece(controllerPos.subtract(base), level.getBlockState(controllerPos)));
        for (int x : new int[] {-2, 2}) {
            for (int z : new int[] {-2, 2}) {
                BlockPos pos = base.offset(x, 1, z);
                pieces.add(new RocketPiece(pos.subtract(base), level.getBlockState(pos)));
            }
        }
        return pieces;
    }

    private void notifyNearby(ServerLevel level, Component message) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(this.worldPosition.getX() + 0.5, this.worldPosition.getY(), this.worldPosition.getZ() + 0.5) < 64 * 64) {
                player.sendOverlayMessage(message);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Countdown", this.countdown);
        output.putInt("TargetHeight", this.targetHeight);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.countdown = input.getIntOr("Countdown", 0);
        this.targetHeight = input.getIntOr("TargetHeight", 128);
    }

    public record RocketPiece(BlockPos offset, BlockState state) {
        public static final Codec<RocketPiece> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("Offset").forGetter(RocketPiece::offset),
            BlockState.CODEC.fieldOf("State").forGetter(RocketPiece::state)
        ).apply(instance, RocketPiece::new));
    }

    public record LaunchData(
        BlockPos pad,
        List<RocketPiece> pieces,
        List<FluidStack> tankFluids,
        List<FluidStack> cauldronFluids,
        boolean cauldronIgnited,
        int tankCount,
        RocketFlight flight,
        NozzleJetRecipe recipe
    ) {
    }
}
