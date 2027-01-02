package dev.anvilcraft.pigeonplus.init;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.block.EvaporatingLiquidBlock;
import dev.anvilcraft.pigeonplus.block.MixedBiomassBlock;
import dev.anvilcraft.pigeonplus.fluid.GasFluid;
import dev.anvilcraft.pigeonplus.fluid.PotionFluid;
import dev.anvilcraft.pigeonplus.fluid.PotionFluidType;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.joml.Vector3f;

public class AddonFluids {
    public static final int LIQUEFIED_BIOGAS_COLOR = 0x8FD2B3;
    public static final int LIQUID_OXYGEN_COLOR = 0x87CEEB;
    public static final int LIQUID_HYDROGEN_COLOR = 0xB8E2F4;

    public static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(
        NeoForgeRegistries.FLUID_TYPES, AnvilCraftPigeonPlus.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(
        Registries.FLUID, AnvilCraftPigeonPlus.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AnvilCraftPigeonPlus.MOD_ID);

    public static final DeferredHolder<FluidType, FluidType> GASEOUS_BIOGAS_TYPE = FLUID_TYPES.register(
        "gaseous_biogas",
        () -> new FluidType(gasType("gaseous_biogas", -1000, 200, 300))
    );

    public static final DeferredHolder<Fluid, GasFluid> GASEOUS_BIOGAS = FLUIDS.register(
        "gaseous_biogas",
        () -> new GasFluid(GASEOUS_BIOGAS_TYPE, AddonItems.GASEOUS_BIOGAS_BUCKET)
    );

    public static final DeferredHolder<FluidType, FluidType> COMPRESSED_AIR_TYPE = FLUID_TYPES.register(
        "compressed_air",
        () -> new FluidType(gasType("compressed_air", -1000, 200, 300))
    );

    public static final DeferredHolder<Fluid, GasFluid> COMPRESSED_AIR = FLUIDS.register(
        "compressed_air",
        () -> new GasFluid(COMPRESSED_AIR_TYPE, AddonItems.COMPRESSED_AIR_BUCKET)
    );

    public static final DeferredHolder<FluidType, FluidType> LIQUEFIED_BIOGAS_TYPE = FLUID_TYPES.register(
        "liquefied_biogas",
        () -> new FluidType(liquidType("liquefied_biogas", 450, 700, 112))
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid> LIQUEFIED_BIOGAS = FLUIDS.register(
        "liquefied_biogas",
        () -> new BaseFlowingFluid.Source(liquefiedBiogasProperties())
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> LIQUEFIED_BIOGAS_FLOWING = FLUIDS.register(
        "flowing_liquefied_biogas",
        () -> new BaseFlowingFluid.Flowing(liquefiedBiogasProperties())
    );

    public static final DeferredHolder<Block, LiquidBlock> LIQUEFIED_BIOGAS_BLOCK = BLOCKS.registerBlock(
        "liquefied_biogas",
        props -> new EvaporatingLiquidBlock(
            LIQUEFIED_BIOGAS.get(), liquidBlock(props).randomTicks(), new Vector3f(0.42f, 0.56f, 0.24f))
    );

    public static final DeferredHolder<FluidType, FluidType> MIXED_BIOMASS_TYPE = FLUID_TYPES.register(
        "mixed_biomass",
        () -> new FluidType(liquidType("mixed_biomass", 1100, 2000, 300))
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid> MIXED_BIOMASS = FLUIDS.register(
        "mixed_biomass",
        () -> new BaseFlowingFluid.Source(mixedBiomassProperties())
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> MIXED_BIOMASS_FLOWING = FLUIDS.register(
        "flowing_mixed_biomass",
        () -> new BaseFlowingFluid.Flowing(mixedBiomassProperties())
    );

    public static final DeferredHolder<Block, MixedBiomassBlock> MIXED_BIOMASS_BLOCK = BLOCKS.registerBlock(
        "mixed_biomass",
        props -> new MixedBiomassBlock(MIXED_BIOMASS.get(), liquidBlock(props))
    );

    public static final DeferredHolder<FluidType, FluidType> LIQUID_OXYGEN_TYPE = FLUID_TYPES.register(
        "liquid_oxygen",
        () -> new FluidType(liquidType("liquid_oxygen", 1140, 200, 90))
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid> LIQUID_OXYGEN = FLUIDS.register(
        "liquid_oxygen",
        () -> new BaseFlowingFluid.Source(liquidOxygenProperties())
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> LIQUID_OXYGEN_FLOWING = FLUIDS.register(
        "flowing_liquid_oxygen",
        () -> new BaseFlowingFluid.Flowing(liquidOxygenProperties())
    );

    public static final DeferredHolder<Block, LiquidBlock> LIQUID_OXYGEN_BLOCK = BLOCKS.registerBlock(
        "liquid_oxygen",
        props -> new EvaporatingLiquidBlock(
            LIQUID_OXYGEN.get(), liquidBlock(props).randomTicks(), new Vector3f(0.85f, 0.95f, 1f))
    );

    public static final DeferredHolder<FluidType, FluidType> LIQUID_HYDROGEN_TYPE = FLUID_TYPES.register(
        "liquid_hydrogen",
        () -> new FluidType(liquidType("liquid_hydrogen", 70, 100, 20))
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid> LIQUID_HYDROGEN = FLUIDS.register(
        "liquid_hydrogen",
        () -> new BaseFlowingFluid.Source(liquidHydrogenProperties())
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> LIQUID_HYDROGEN_FLOWING = FLUIDS.register(
        "flowing_liquid_hydrogen",
        () -> new BaseFlowingFluid.Flowing(liquidHydrogenProperties())
    );

    public static final DeferredHolder<Block, LiquidBlock> LIQUID_HYDROGEN_BLOCK = BLOCKS.registerBlock(
        "liquid_hydrogen",
        props -> new EvaporatingLiquidBlock(
            LIQUID_HYDROGEN.get(), liquidBlock(props).randomTicks(), new Vector3f(0.78f, 0.92f, 1f))
    );

    public static final DeferredHolder<FluidType, FluidType> LIQUID_CHOCOLATE_TYPE = FLUID_TYPES.register(
        "liquid_chocolate",
        () -> new FluidType(liquidType("liquid_chocolate", 1300, 3000, 320))
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid> LIQUID_CHOCOLATE = FLUIDS.register(
        "liquid_chocolate",
        () -> new BaseFlowingFluid.Source(liquidChocolateProperties())
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> LIQUID_CHOCOLATE_FLOWING = FLUIDS.register(
        "flowing_liquid_chocolate",
        () -> new BaseFlowingFluid.Flowing(liquidChocolateProperties())
    );

    public static final DeferredHolder<Block, LiquidBlock> LIQUID_CHOCOLATE_BLOCK = BLOCKS.registerBlock(
        "liquid_chocolate",
        props -> new LiquidBlock(LIQUID_CHOCOLATE.get(), liquidBlock(props))
    );

    public static final DeferredHolder<FluidType, FluidType> LIQUID_CHOCOLATE_DARK_TYPE = FLUID_TYPES.register(
        "liquid_chocolate_dark",
        () -> new FluidType(liquidType("liquid_chocolate_dark", 1300, 3000, 320))
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid> LIQUID_CHOCOLATE_DARK = FLUIDS.register(
        "liquid_chocolate_dark",
        () -> new BaseFlowingFluid.Source(liquidChocolateDarkProperties())
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> LIQUID_CHOCOLATE_DARK_FLOWING = FLUIDS.register(
        "flowing_liquid_chocolate_dark",
        () -> new BaseFlowingFluid.Flowing(liquidChocolateDarkProperties())
    );

    public static final DeferredHolder<Block, LiquidBlock> LIQUID_CHOCOLATE_DARK_BLOCK = BLOCKS.registerBlock(
        "liquid_chocolate_dark",
        props -> new LiquidBlock(LIQUID_CHOCOLATE_DARK.get(), liquidBlock(props))
    );

    public static final DeferredHolder<FluidType, FluidType> LIQUID_CHOCOLATE_WHITE_TYPE = FLUID_TYPES.register(
        "liquid_chocolate_white",
        () -> new FluidType(liquidType("liquid_chocolate_white", 1300, 3000, 320))
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid> LIQUID_CHOCOLATE_WHITE = FLUIDS.register(
        "liquid_chocolate_white",
        () -> new BaseFlowingFluid.Source(liquidChocolateWhiteProperties())
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> LIQUID_CHOCOLATE_WHITE_FLOWING = FLUIDS.register(
        "flowing_liquid_chocolate_white",
        () -> new BaseFlowingFluid.Flowing(liquidChocolateWhiteProperties())
    );

    public static final DeferredHolder<Block, LiquidBlock> LIQUID_CHOCOLATE_WHITE_BLOCK = BLOCKS.registerBlock(
        "liquid_chocolate_white",
        props -> new LiquidBlock(LIQUID_CHOCOLATE_WHITE.get(), liquidBlock(props))
    );

    public static final DeferredHolder<FluidType, FluidType> POTION_TYPE = FLUID_TYPES.register(
        "potion",
        () -> new PotionFluidType(FluidType.Properties.create()
            .descriptionId("block.%s.potion".formatted(AnvilCraftPigeonPlus.MOD_ID))
            .density(1000)
            .viscosity(1000)
            .temperature(300)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BOTTLE_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BOTTLE_EMPTY))
    );

    public static final DeferredHolder<Fluid, PotionFluid> POTION = FLUIDS.register(
        "potion",
        PotionFluid::new
    );

    private static FluidType.Properties gasType(String name, int density, int viscosity, int temperature) {
        return FluidType.Properties.create()
            .descriptionId("block.%s.%s".formatted(AnvilCraftPigeonPlus.MOD_ID, name))
            .density(density)
            .viscosity(viscosity)
            .temperature(temperature)
            .canDrown(false)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY);
    }

    private static FluidType.Properties liquidType(String name, int density, int viscosity, int temperature) {
        return FluidType.Properties.create()
            .descriptionId("block.%s.%s".formatted(AnvilCraftPigeonPlus.MOD_ID, name))
            .density(density)
            .viscosity(viscosity)
            .temperature(temperature)
            .supportsBoating(true)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY);
    }

    private static BaseFlowingFluid.Properties mixedBiomassProperties() {
        return new BaseFlowingFluid.Properties(MIXED_BIOMASS_TYPE, MIXED_BIOMASS, MIXED_BIOMASS_FLOWING)
            .bucket(AddonItems.MIXED_BIOMASS_BUCKET)
            .block(MIXED_BIOMASS_BLOCK)
            .slopeFindDistance(3)
            .levelDecreasePerBlock(2)
            .tickRate(10)
            .explosionResistance(100.0f);
    }

    private static BaseFlowingFluid.Properties liquefiedBiogasProperties() {
        return new BaseFlowingFluid.Properties(LIQUEFIED_BIOGAS_TYPE, LIQUEFIED_BIOGAS, LIQUEFIED_BIOGAS_FLOWING)
            .bucket(AddonItems.LIQUEFIED_BIOGAS_BUCKET)
            .block(LIQUEFIED_BIOGAS_BLOCK)
            .slopeFindDistance(4)
            .levelDecreasePerBlock(1)
            .tickRate(5)
            .explosionResistance(100.0f);
    }

    private static BaseFlowingFluid.Properties liquidOxygenProperties() {
        return new BaseFlowingFluid.Properties(LIQUID_OXYGEN_TYPE, LIQUID_OXYGEN, LIQUID_OXYGEN_FLOWING)
            .bucket(AddonItems.LIQUID_OXYGEN_BUCKET)
            .block(LIQUID_OXYGEN_BLOCK)
            .slopeFindDistance(4)
            .levelDecreasePerBlock(1)
            .tickRate(5)
            .explosionResistance(100.0f);
    }

    private static BaseFlowingFluid.Properties liquidHydrogenProperties() {
        return new BaseFlowingFluid.Properties(LIQUID_HYDROGEN_TYPE, LIQUID_HYDROGEN, LIQUID_HYDROGEN_FLOWING)
            .bucket(AddonItems.LIQUID_HYDROGEN_BUCKET)
            .block(LIQUID_HYDROGEN_BLOCK)
            .slopeFindDistance(4)
            .levelDecreasePerBlock(1)
            .tickRate(5)
            .explosionResistance(100.0f);
    }

    private static BaseFlowingFluid.Properties liquidChocolateProperties() {
        return new BaseFlowingFluid.Properties(LIQUID_CHOCOLATE_TYPE, LIQUID_CHOCOLATE, LIQUID_CHOCOLATE_FLOWING)
            .bucket(AddonItems.LIQUID_CHOCOLATE_BUCKET)
            .block(LIQUID_CHOCOLATE_BLOCK)
            .slopeFindDistance(2)
            .levelDecreasePerBlock(3)
            .tickRate(20)
            .explosionResistance(100.0f);
    }

    private static BaseFlowingFluid.Properties liquidChocolateDarkProperties() {
        return new BaseFlowingFluid.Properties(
            LIQUID_CHOCOLATE_DARK_TYPE, LIQUID_CHOCOLATE_DARK, LIQUID_CHOCOLATE_DARK_FLOWING)
            .bucket(AddonItems.LIQUID_CHOCOLATE_DARK_BUCKET)
            .block(LIQUID_CHOCOLATE_DARK_BLOCK)
            .slopeFindDistance(2)
            .levelDecreasePerBlock(3)
            .tickRate(20)
            .explosionResistance(100.0f);
    }

    private static BaseFlowingFluid.Properties liquidChocolateWhiteProperties() {
        return new BaseFlowingFluid.Properties(
            LIQUID_CHOCOLATE_WHITE_TYPE, LIQUID_CHOCOLATE_WHITE, LIQUID_CHOCOLATE_WHITE_FLOWING)
            .bucket(AddonItems.LIQUID_CHOCOLATE_WHITE_BUCKET)
            .block(LIQUID_CHOCOLATE_WHITE_BLOCK)
            .slopeFindDistance(2)
            .levelDecreasePerBlock(3)
            .tickRate(20)
            .explosionResistance(100.0f);
    }

    private static BlockBehaviour.Properties liquidBlock(BlockBehaviour.Properties properties) {
        return properties.replaceable()
            .noCollision()
            .strength(100)
            .pushReaction(PushReaction.DESTROY)
            .noLootTable()
            .liquid();
    }

    public static void register(IEventBus modEventBus) {
        FLUID_TYPES.register(modEventBus);
        FLUIDS.register(modEventBus);
        BLOCKS.register(modEventBus);
    }
}
