package dev.anvilcraft.pigeonplus.block.entity;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.fluid.PotionBottleFluidHandler;
import dev.anvilcraft.pigeonplus.util.AnvilPumpFluidHandler;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AnvilCraftPigeonPlus.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlenderBlockEntity>> BLENDER =
        BLOCK_ENTITIES.register("blender", () ->
            BlockEntityType.Builder.of(BlenderBlockEntity::new, AddonBlocks.BLENDER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ElectricBlenderBlockEntity>> ELECTRIC_BLENDER =
        BLOCK_ENTITIES.register("electric_blender", () ->
            BlockEntityType.Builder.of(ElectricBlenderBlockEntity::new, AddonBlocks.ELECTRIC_BLENDER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnvilPumpBlockEntity>> ANVIL_PUMP =
        BLOCK_ENTITIES.register("anvil_pump", () ->
            BlockEntityType.Builder.of(AnvilPumpBlockEntity::new, AddonBlocks.ANVIL_PUMP.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AirIntakeBlockEntity>> AIR_INTAKE =
        BLOCK_ENTITIES.register("air_intake", () ->
            BlockEntityType.Builder.of(AirIntakeBlockEntity::new, AddonBlocks.AIR_INTAKE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FeedSpreaderBlockEntity>> FEED_SPREADER =
        BLOCK_ENTITIES.register("feed_spreader", () ->
            BlockEntityType.Builder.of(FeedSpreaderBlockEntity::new, AddonBlocks.FEED_SPREADER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StasisBeaconBlockEntity>> STASIS_BEACON =
        BLOCK_ENTITIES.register("stasis_beacon", () ->
            BlockEntityType.Builder.of(StasisBeaconBlockEntity::new, AddonBlocks.STASIS_BEACON.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NozzleExhaustBlockEntity>> NOZZLE_EXHAUST =
        BLOCK_ENTITIES.register("nozzle_exhaust", () ->
            BlockEntityType.Builder.of(NozzleExhaustBlockEntity::new, AddonBlocks.NOZZLE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LargeFireworksRocketBlockEntity>> LARGE_FIREWORKS_ROCKET =
        BLOCK_ENTITIES.register("large_fireworks_rocket", () ->
            BlockEntityType.Builder.of(LargeFireworksRocketBlockEntity::new, AddonBlocks.LARGE_FIREWORKS_ROCKET.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RocketLaunchPadBlockEntity>> ROCKET_LAUNCH_PAD =
        BLOCK_ENTITIES.register("rocket_launch_pad", () ->
            BlockEntityType.Builder.of(RocketLaunchPadBlockEntity::new, AddonBlocks.ROCKET_LAUNCH_PAD.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RocketTankBlockEntity>> ROCKET_TANK =
        BLOCK_ENTITIES.register("rocket_tank", () ->
            BlockEntityType.Builder.of(RocketTankBlockEntity::new, AddonBlocks.ROCKET_TANK.get()).build(null));

    public static void register(IEventBus bus) {
        BLOCK_ENTITIES.register(bus);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ROCKET_TANK.get(), RocketTankBlockEntity::getFluidHandler);
        event.registerBlockEntity(
            Capabilities.FluidHandler.BLOCK,
            BLENDER.get(),
            BlenderBlockEntity::getFluidHandler
        );
        event.registerBlockEntity(
            Capabilities.ItemHandler.BLOCK,
            FEED_SPREADER.get(),
            (blockEntity, side) -> blockEntity.getInventory()
        );
        event.registerBlockEntity(
            Capabilities.FluidHandler.BLOCK,
            ANVIL_PUMP.get(),
            (blockEntity, side) -> AnvilPumpFluidHandler.INSTANCE
        );
        // 进气口只在泵接口那一面提供流体能力，其余面返回 null，管网就不会把管道接到进气面。
        //
        // side == null 必须一并放行：管道节点判断邻居走的是不带方向的 isFluidHandler(level, pos)，
        // 拿不到朝向；若对 null 返回 null，节点会把进气口当成非流体方块而完全不连接。
        // 放行 null 不会造成错误的流体通路：端点登记走 findAll(level, pos, sideToPipe)，传的是具体朝向，
        // 非泵接口面依旧返回 null，因此不会从进气面抽气。
        event.registerBlockEntity(
            Capabilities.FluidHandler.BLOCK,
            AIR_INTAKE.get(),
            (blockEntity, side) -> side == null || side == blockEntity.portDirection()
                ? blockEntity.getFluidHandler()
                : null
        );
        event.registerItem(
            Capabilities.FluidHandler.ITEM,
            (stack, context) -> new PotionBottleFluidHandler(stack),
            Items.POTION,
            Items.SPLASH_POTION,
            Items.LINGERING_POTION
        );
    }
}
