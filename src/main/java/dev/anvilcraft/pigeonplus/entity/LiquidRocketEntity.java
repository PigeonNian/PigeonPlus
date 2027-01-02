package dev.anvilcraft.pigeonplus.entity;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.block.entity.NozzleExhaustBlockEntity;
import dev.anvilcraft.pigeonplus.block.entity.RocketLaunchPadBlockEntity;
import dev.anvilcraft.pigeonplus.block.entity.RocketTankBlockEntity;
import dev.anvilcraft.pigeonplus.client.particle.NozzleImpactParticle;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.anvilcraft.pigeonplus.init.AddonEntities;
import dev.anvilcraft.pigeonplus.recipe.NozzleJetRecipe;
import dev.anvilcraft.pigeonplus.rocket.RocketFlight;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil;
import dev.anvilcraft.pigeonplus.util.NozzleSoundField;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 单级液体火箭，保存地面结构并按对称曲线完成升空与返航。 */
public final class LiquidRocketEntity extends Entity {
    // 实体底面位于喷管底层，喷管主块比底层高一格。
    public static final int OUTLET_Y = 1 + NozzleExhaustUtil.NOZZLE_MAIN_OFFSET_Y - NozzleExhaustUtil.JET_OUTLET_OFFSET_Y;
    private static final EntityDataAccessor<Integer> DATA_TANK_COUNT =
        SynchedEntityData.defineId(LiquidRocketEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> DATA_LAUNCH_TIME =
        SynchedEntityData.defineId(LiquidRocketEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> DATA_THROTTLE =
        SynchedEntityData.defineId(LiquidRocketEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<String> DATA_PROPELLANT =
        SynchedEntityData.defineId(LiquidRocketEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DATA_DESCENDING =
        SynchedEntityData.defineId(LiquidRocketEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_WAITING =
        SynchedEntityData.defineId(LiquidRocketEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> DATA_STRUCTURE =
        SynchedEntityData.defineId(LiquidRocketEntity.class, EntityDataSerializers.STRING);

    private BlockPos pad = BlockPos.ZERO;
    private List<RocketLaunchPadBlockEntity.RocketPiece> pieces = List.of();
    private List<FluidStack> tankFluids = new ArrayList<>();
    private List<FluidStack> cauldronFluids = new ArrayList<>();
    private @Nullable RocketFlight flight;
    private @Nullable NozzleJetRecipe recipe;
    private int age;
    private int tankCount;
    private int requiredFuel;
    private int requiredOxidizer;
    private int fuelConsumed;
    private int oxidizerConsumed;
    private final List<Identifier> fuelFluids = new ArrayList<>();
    private final List<Identifier> oxidizerFluids = new ArrayList<>();
    private boolean cauldronIgnited;
    private List<RocketLaunchPadBlockEntity.RocketPiece> decodedClientPieces = List.of();
    private float previousThrottle;
    private float currentThrottle;

    public LiquidRocketEntity(EntityType<? extends LiquidRocketEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = false;
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static @Nullable LiquidRocketEntity launch(ServerLevel level, RocketLaunchPadBlockEntity.LaunchData data) {
        LiquidRocketEntity rocket = new LiquidRocketEntity(AddonEntities.LIQUID_ROCKET.get(), level);
        rocket.pad = data.pad();
        rocket.pieces = List.copyOf(data.pieces());
        rocket.tankFluids = copyFluids(data.tankFluids());
        rocket.cauldronFluids = copyFluids(data.cauldronFluids());
        rocket.cauldronIgnited = data.cauldronIgnited();
        rocket.flight = data.flight();
        rocket.recipe = data.recipe();
        rocket.tankCount = data.tankCount();
        rocket.requiredFuel = rocket.flight.required(rocket.recipe.fuelAmount(), rocket.recipe.intervalTicks());
        rocket.requiredOxidizer = rocket.flight.required(rocket.recipe.oxidizerAmount(), rocket.recipe.intervalTicks());
        for (FluidStack stack : rocket.tankFluids) {
            if (!stack.isEmpty() && rocket.recipe.acceptsFuel(stack)) {
                Identifier id = BuiltInRegistries.FLUID.getKey(stack.getFluid());
                if (!rocket.fuelFluids.contains(id)) {
                    rocket.fuelFluids.add(id);
                }
            }
            if (!stack.isEmpty() && rocket.recipe.oxidizer().test(stack)) {
                Identifier id = BuiltInRegistries.FLUID.getKey(stack.getFluid());
                if (!rocket.oxidizerFluids.contains(id)) {
                    rocket.oxidizerFluids.add(id);
                }
            }
        }
        rocket.setPos(data.pad().getX() + 0.5, data.pad().getY() + 1.0, data.pad().getZ() + 0.5);
        rocket.entityData.set(DATA_LAUNCH_TIME, level.getGameTime());
        rocket.entityData.set(DATA_THROTTLE, rocket.flight.throttle(0));
        rocket.entityData.set(DATA_TANK_COUNT, rocket.tankCount);
        rocket.entityData.set(DATA_PROPELLANT, rocket.recipe.renderType().getSerializedName());
        rocket.entityData.set(DATA_STRUCTURE, encodePieces(rocket.pieces));
        if (!level.addFreshEntity(rocket)) {
            return null;
        }
        if (!rocket.removeBlocks(level)) {
            rocket.discard();
            return null;
        }
        return rocket;
    }

    private final InterpolationHandler interpolation = new InterpolationHandler(this);

    @Override
    public InterpolationHandler getInterpolation() {
        return this.interpolation;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_TANK_COUNT, 0);
        builder.define(DATA_LAUNCH_TIME, 0L);
        builder.define(DATA_THROTTLE, 0f);
        builder.define(DATA_PROPELLANT, NozzleExhaustUtil.JetPropellant.KEROSENE.getSerializedName());
        builder.define(DATA_DESCENDING, false);
        builder.define(DATA_WAITING, false);
        builder.define(DATA_STRUCTURE, "");
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel server) {
            this.serverTick(server);
        } else if (this.level().isClientSide()) {
            this.interpolation.interpolate();
            this.previousThrottle = this.currentThrottle;
            this.currentThrottle = this.throttle();
            if (!this.waiting() && this.currentThrottle > 0) {
                NozzleImpactParticle.tickRocket(this.level(), this.outletCenter(), this.exhaustPower(1), this.ignition(0));
            }
        }
    }

    public Vec3 outletCenter() {
        return this.position().add(0, OUTLET_Y + 0.5, 0);
    }

    public float ignition(float partialTick) {
        return Math.min(1, (this.flightTicks() + partialTick) / NozzleExhaustBlockEntity.FLAME_GROWTH_TICKS);
    }

    public float exhaustPower(float partialTick) {
        // 对低油门开方，让悬停附近的小幅变化仍能反映在喷焰上。
        return (float) Math.sqrt(Mth.lerp(partialTick, this.previousThrottle, this.currentThrottle));
    }

    private void serverTick(ServerLevel level) {
        if (this.flight == null) {
            return;
        }
        if (this.age < this.flight.duration()) {
            this.age++;
            double altitude = this.flight.altitude(this.age);
            this.entityData.set(DATA_THROTTLE, this.flight.throttle(this.age));
            this.entityData.set(DATA_DESCENDING, this.age > this.flight.halfTicks());
            this.setPos(this.pad.getX() + 0.5, this.pad.getY() + 1.0 + altitude, this.pad.getZ() + 0.5);
            this.consumeFuel();
            if ((this.age - 1) % NozzleSoundField.INTERVAL == 0 && this.throttle() > 0) {
                NozzleSoundField.emit(level, this.blockPosition().above(OUTLET_Y), this.age == 1);
            }
            return;
        }
        this.consumeFuel();
        this.entityData.set(DATA_THROTTLE, 0.0F);
        this.entityData.set(DATA_DESCENDING, true);
        if (!this.canRestore(level)) {
            this.entityData.set(DATA_WAITING, true);
            this.setPos(this.pad.getX() + 0.5, this.pad.getY() + 1.0, this.pad.getZ() + 0.5);
            return;
        }
        if (this.restoreBlocks(level)) {
            this.discard();
        }
    }

    private void consumeFuel() {
        if (this.flight == null || this.flight.duration() <= 0) {
            return;
        }
        int targetFuel = (int) Math.ceil((double) this.requiredFuel * Math.min(this.age, this.flight.duration()) / this.flight.duration());
        int targetOxidizer = (int) Math.ceil((double) this.requiredOxidizer * Math.min(this.age, this.flight.duration()) / this.flight.duration());
        int fuel = this.drainFluid(this.fuelFluids, targetFuel - this.fuelConsumed);
        int oxidizer = this.drainFluid(this.oxidizerFluids, targetOxidizer - this.oxidizerConsumed);
        this.fuelConsumed += fuel;
        this.oxidizerConsumed += oxidizer;
    }

    private int drainFluid(List<Identifier> fluids, int amount) {
        if (amount <= 0) {
            return 0;
        }
        int remaining = amount;
        for (FluidStack stack : this.tankFluids) {
            if (remaining <= 0 || stack.isEmpty()
                || !fluids.contains(BuiltInRegistries.FLUID.getKey(stack.getFluid()))) {
                continue;
            }
            int drained = Math.min(remaining, stack.getAmount());
            stack.shrink(drained);
            remaining -= drained;
        }
        return amount - remaining;
    }

    public int flightTicks() {
        return this.level().isClientSide()
            ? (int) Math.max(0, this.level().getGameTime() - this.entityData.get(DATA_LAUNCH_TIME))
            : this.age;
    }

    private boolean canRestore(ServerLevel level) {
        if (!level.getBlockState(this.pad).is(AddonBlocks.ROCKET_LAUNCH_PAD.get())) {
            return false;
        }
        for (RocketLaunchPadBlockEntity.RocketPiece piece : this.pieces) {
            BlockPos pos = this.pad.offset(piece.offset());
            if (!level.getBlockState(pos).canBeReplaced()) {
                return false;
            }
        }
        AABB target = new AABB(this.pad).inflate(3.0, 10.0, 3.0);
        return level.getEntities(this, target, entity -> entity.isAlive() && !entity.isSpectator()).isEmpty();
    }

    private boolean removeBlocks(ServerLevel level) {
        List<RocketLaunchPadBlockEntity.RocketPiece> removed = new ArrayList<>();
        for (RocketLaunchPadBlockEntity.RocketPiece piece : this.pieces) {
            if (!level.setBlock(this.pad.offset(piece.offset()), Block.stateById(0),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS)) {
                for (RocketLaunchPadBlockEntity.RocketPiece rollback : removed) {
                    level.setBlock(this.pad.offset(rollback.offset()), rollback.state(),
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                }
                return false;
            }
            removed.add(piece);
        }
        return true;
    }

    private boolean restoreBlocks(ServerLevel level) {
        List<BlockPos> restored = new ArrayList<>();
        for (RocketLaunchPadBlockEntity.RocketPiece piece : this.pieces) {
            BlockPos pos = this.pad.offset(piece.offset());
            if (!level.setBlock(pos, piece.state(),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS)) {
                clearRestored(level, restored);
                return false;
            }
            restored.add(pos);
        }
        for (int i = 0; i < this.tankFluids.size(); i++) {
            RocketTankBlockEntity tank = RocketTankBlockEntity.getMain(level, this.pad.above(8 + i * 3));
            if (tank == null) {
                clearRestored(level, restored);
                return false;
            }
            tank.setFluid(this.tankFluids.get(i));
        }
        BlockEntity blockEntity = level.getBlockEntity(this.pad.above(5));
        if (!(blockEntity instanceof LargeCauldronBlockEntity cauldron)) {
            clearRestored(level, restored);
            return false;
        }
        try (Transaction transaction = Transaction.openRoot()) {
            for (FluidStack stack : this.cauldronFluids) {
                if (!stack.isEmpty()) {
                    int inserted = cauldron.getFluids().insert(FluidResource.of(stack), stack.getAmount(), transaction);
                    if (inserted != stack.getAmount()) {
                        clearRestored(level, restored);
                        return false;
                    }
                }
            }
            transaction.commit();
        }
        cauldron.setIgnited(this.cauldronIgnited);
        return true;
    }

    private static void clearRestored(ServerLevel level, List<BlockPos> positions) {
        for (BlockPos pos : positions) {
            level.setBlock(pos, Block.stateById(0),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }
    }

    public int tankCount() {
        return this.entityData.get(DATA_TANK_COUNT);
    }

    public float throttle() {
        return this.entityData.get(DATA_THROTTLE);
    }

    public NozzleExhaustUtil.JetPropellant propellant() {
        return NozzleExhaustUtil.JetPropellant.valueOf(this.entityData.get(DATA_PROPELLANT).toUpperCase(Locale.ROOT));
    }

    public boolean descending() {
        return this.entityData.get(DATA_DESCENDING);
    }

    public boolean waiting() {
        return this.entityData.get(DATA_WAITING);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key == DATA_STRUCTURE) {
            this.decodedClientPieces = decodePieces(this.entityData.get(DATA_STRUCTURE));
        }
    }

    public List<RocketLaunchPadBlockEntity.RocketPiece> clientPieces() {
        return this.pieces.isEmpty() ? this.decodedClientPieces : this.pieces;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("PadX", this.pad.getX());
        output.putInt("PadY", this.pad.getY());
        output.putInt("PadZ", this.pad.getZ());
        output.putInt("Age", this.age);
        output.putInt("TankCount", this.tankCount);
        output.store("Structure", RocketLaunchPadBlockEntity.RocketPiece.CODEC.listOf(), this.pieces);
        output.store("TankFluids", FluidStack.OPTIONAL_CODEC.listOf(), this.tankFluids);
        output.store("CauldronFluids", FluidStack.OPTIONAL_CODEC.listOf(), this.cauldronFluids);
        output.putInt("RequiredFuel", this.requiredFuel);
        output.putInt("RequiredOxidizer", this.requiredOxidizer);
        output.putInt("FuelConsumed", this.fuelConsumed);
        output.putInt("OxidizerConsumed", this.oxidizerConsumed);
        output.putBoolean("CauldronIgnited", this.cauldronIgnited);
        if (this.flight != null) {
            output.store("Flight", RocketFlight.CODEC, this.flight);
        }
        output.putFloat("Throttle", this.throttle());
        output.putBoolean("Descending", this.descending());
        output.putBoolean("Waiting", this.waiting());
        output.store("FuelFluids", Identifier.CODEC.listOf(), this.fuelFluids);
        output.store("OxidizerFluids", Identifier.CODEC.listOf(), this.oxidizerFluids);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.pad = new BlockPos(
            input.getIntOr("PadX", 0),
            input.getIntOr("PadY", 0),
            input.getIntOr("PadZ", 0)
        );
        this.age = input.getIntOr("Age", 0);
        this.entityData.set(DATA_LAUNCH_TIME, this.level().getGameTime() - this.age);
        this.tankCount = input.getIntOr("TankCount", 0);
        this.pieces = input.read("Structure", RocketLaunchPadBlockEntity.RocketPiece.CODEC.listOf()).orElse(List.of());
        this.tankFluids = copyFluids(input.read("TankFluids", FluidStack.OPTIONAL_CODEC.listOf()).orElse(List.of()));
        this.cauldronFluids = copyFluids(input.read("CauldronFluids", FluidStack.OPTIONAL_CODEC.listOf()).orElse(List.of()));
        this.requiredFuel = input.getIntOr("RequiredFuel", 0);
        this.requiredOxidizer = input.getIntOr("RequiredOxidizer", 0);
        this.fuelConsumed = input.getIntOr("FuelConsumed", 0);
        this.oxidizerConsumed = input.getIntOr("OxidizerConsumed", 0);
        this.cauldronIgnited = input.getBooleanOr("CauldronIgnited", false);
        this.fuelFluids.clear();
        this.fuelFluids.addAll(input.read("FuelFluids", Identifier.CODEC.listOf()).orElse(List.of()));
        this.oxidizerFluids.clear();
        this.oxidizerFluids.addAll(input.read("OxidizerFluids", Identifier.CODEC.listOf()).orElse(List.of()));
        this.flight = input.read("Flight", RocketFlight.CODEC).orElse(null);
        if (this.flight != null) {
            this.entityData.set(DATA_PROPELLANT, this.flight.propellant().getSerializedName());
        }
        this.entityData.set(DATA_TANK_COUNT, this.tankCount);
        this.entityData.set(DATA_THROTTLE, input.getFloatOr("Throttle", 0f));
        this.entityData.set(DATA_DESCENDING, input.getBooleanOr("Descending", false));
        this.entityData.set(DATA_WAITING, input.getBooleanOr("Waiting", false));
        this.entityData.set(DATA_STRUCTURE, encodePieces(this.pieces));
        this.decodedClientPieces = this.pieces;
    }

    private static String encodePieces(List<RocketLaunchPadBlockEntity.RocketPiece> pieces) {
        CompoundTag result = new CompoundTag();
        List<BlockState> palette = new ArrayList<>();
        ListTag paletteTag = new ListTag();
        int[] packed = new int[pieces.size() * 4];
        for (int i = 0; i < pieces.size(); i++) {
            RocketLaunchPadBlockEntity.RocketPiece piece = pieces.get(i);
            int stateIndex = palette.indexOf(piece.state());
            if (stateIndex < 0) {
                stateIndex = palette.size();
                palette.add(piece.state());
                paletteTag.add(NbtUtils.writeBlockState(piece.state()));
            }
            int base = i * 4;
            packed[base] = piece.offset().getX();
            packed[base + 1] = piece.offset().getY();
            packed[base + 2] = piece.offset().getZ();
            packed[base + 3] = stateIndex;
        }
        result.put("Palette", paletteTag);
        result.put("Pieces", new IntArrayTag(packed));
        return result.toString();
    }

    private static List<RocketLaunchPadBlockEntity.RocketPiece> decodePieces(String encoded) {
        if (encoded.isEmpty()) {
            return List.of();
        }
        CompoundTag tag;
        try {
            tag = TagParser.parseCompoundFully(encoded);
        } catch (CommandSyntaxException error) {
            AnvilCraftPigeonPlus.LOGGER.warn("无法解析火箭结构数据：{}", error.getMessage());
            return List.of();
        }
        List<BlockState> palette = new ArrayList<>();
        tag.getList("Palette").ifPresent(list -> {
            for (Tag raw : list) {
                if (raw instanceof CompoundTag entry) {
                    palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK, entry));
                }
            }
        });
        int[] packed = tag.getIntArray("Pieces").orElse(new int[0]);
        List<RocketLaunchPadBlockEntity.RocketPiece> result = new ArrayList<>(packed.length / 4);
        for (int i = 0; i + 3 < packed.length; i += 4) {
            int stateIndex = packed[i + 3];
            if (stateIndex < 0 || stateIndex >= palette.size()) {
                continue;
            }
            result.add(new RocketLaunchPadBlockEntity.RocketPiece(
                new BlockPos(packed[i], packed[i + 1], packed[i + 2]),
                palette.get(stateIndex)
            ));
        }
        return result;
    }

    private static List<FluidStack> copyFluids(List<FluidStack> source) {
        return source.stream().map(FluidStack::copy).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }

    public AABB cullingBounds() {
        AABB body = new AABB(this.getX() - 3, this.getY(), this.getZ() - 3,
            this.getX() + 3, this.getY() + 21, this.getZ() + 3);
        if (this.waiting() || this.throttle() <= 0) {
            return body;
        }
        // 点火冲击波比箭体宽，跨帧移动时还需覆盖上一刻的喷焰末端。
        return body.inflate(3, 0, 3).expandTowards(0, -NozzleExhaustUtil.JET_RENDER_LENGTH, 0);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public void move(MoverType type, Vec3 movement) {
        this.setPos(this.position().add(movement));
    }
}
