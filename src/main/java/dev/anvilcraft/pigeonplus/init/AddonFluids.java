package dev.anvilcraft.pigeonplus.init;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.block.EvaporatingLiquidBlock;
import dev.anvilcraft.pigeonplus.block.MixedBiomassBlock;
import dev.anvilcraft.pigeonplus.fluid.GasFluid;
import dev.anvilcraft.pigeonplus.fluid.PotionFluid;
import dev.dubhe.anvilcraft.fluid.WaterMovementFlowingFluid;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.material.WaterFluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.joml.Vector3f;

public class AddonFluids {
    public static final int LIQUEFIED_BIOGAS_COLOR = 0x8FD2B3;
    public static final int LIQUID_OXYGEN_COLOR = 0x87CEEB;
    public static final int LIQUID_HYDROGEN_COLOR = 0xB8E2F4;

    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, AnvilCraftPigeonPlus.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AnvilCraftPigeonPlus.MOD_ID);

    public static final DeferredHolder<Fluid, GasFluid> GASEOUS_BIOGAS = FLUIDS.register(
        "gaseous_biogas",
        () -> new GasFluid(bucketFluid("gaseous_biogas", AddonItems.GASEOUS_BIOGAS_BUCKET.key()))
    );

    public static final DeferredHolder<Fluid, GasFluid> COMPRESSED_AIR = FLUIDS.register(
        "compressed_air",
        () -> new GasFluid(bucketFluid("compressed_air", AddonItems.COMPRESSED_AIR_BUCKET.key()))
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid> LIQUEFIED_BIOGAS = FLUIDS.register(
        "liquefied_biogas",
        () -> new WaterMovementFlowingFluid(
            liquid("liquefied_biogas", AddonItems.LIQUEFIED_BIOGAS_BUCKET.key()).randomTicking(),
            AddonFluids.LIQUEFIED_BIOGAS_BLOCK, 5, 4, 1, WaterFluid.FLOW_SCALE
        )
    );

    public static final DeferredHolder<Block, LiquidBlock> LIQUEFIED_BIOGAS_BLOCK = BLOCKS.registerBlock(
        "liquefied_biogas",
        props -> new EvaporatingLiquidBlock(
            LIQUEFIED_BIOGAS.get(), liquidBlock(props).randomTicks(), new Vector3f(0.42f, 0.56f, 0.24f)
        )
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid> MIXED_BIOMASS = FLUIDS.register(
        "mixed_biomass",
        () -> new WaterMovementFlowingFluid(
            liquid("mixed_biomass", AddonItems.MIXED_BIOMASS_BUCKET.key()),
            AddonFluids.MIXED_BIOMASS_BLOCK, 10, 3, 2, WaterFluid.FLOW_SCALE
        )
    );

    public static final DeferredHolder<Block, MixedBiomassBlock> MIXED_BIOMASS_BLOCK = BLOCKS.registerBlock(
        "mixed_biomass",
        props -> new MixedBiomassBlock(MIXED_BIOMASS.get(), liquidBlock(props))
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid> LIQUID_OXYGEN = FLUIDS.register(
        "liquid_oxygen",
        () -> new WaterMovementFlowingFluid(
            liquid("liquid_oxygen", AddonItems.LIQUID_OXYGEN_BUCKET.key()).randomTicking(),
            AddonFluids.LIQUID_OXYGEN_BLOCK, 5, 4, 1, WaterFluid.FLOW_SCALE
        )
    );

    public static final DeferredHolder<Block, LiquidBlock> LIQUID_OXYGEN_BLOCK = BLOCKS.registerBlock(
        "liquid_oxygen",
        props -> new EvaporatingLiquidBlock(
            LIQUID_OXYGEN.get(), liquidBlock(props).randomTicks(), new Vector3f(0.85f, 0.95f, 1f)
        )
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid> LIQUID_HYDROGEN = FLUIDS.register(
        "liquid_hydrogen",
        () -> new WaterMovementFlowingFluid(
            liquid("liquid_hydrogen", AddonItems.LIQUID_HYDROGEN_BUCKET.key()).randomTicking(),
            AddonFluids.LIQUID_HYDROGEN_BLOCK, 5, 4, 1, WaterFluid.FLOW_SCALE
        )
    );

    public static final DeferredHolder<Block, LiquidBlock> LIQUID_HYDROGEN_BLOCK = BLOCKS.registerBlock(
        "liquid_hydrogen",
        props -> new EvaporatingLiquidBlock(
            LIQUID_HYDROGEN.get(), liquidBlock(props).randomTicks(), new Vector3f(0.78f, 0.92f, 1f)
        )
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid> LIQUID_CHOCOLATE = FLUIDS.register(
        "liquid_chocolate",
        () -> new WaterMovementFlowingFluid(
            liquid("liquid_chocolate", AddonItems.LIQUID_CHOCOLATE_BUCKET.key()),
            AddonFluids.LIQUID_CHOCOLATE_BLOCK, 20, 2, 3, WaterFluid.FLOW_SCALE
        )
    );

    public static final DeferredHolder<Block, LiquidBlock> LIQUID_CHOCOLATE_BLOCK = BLOCKS.registerBlock(
        "liquid_chocolate",
        props -> new LiquidBlock(LIQUID_CHOCOLATE.get(), liquidBlock(props))
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid> LIQUID_CHOCOLATE_DARK = FLUIDS.register(
        "liquid_chocolate_dark",
        () -> new WaterMovementFlowingFluid(
            liquid("liquid_chocolate_dark", AddonItems.LIQUID_CHOCOLATE_DARK_BUCKET.key()),
            AddonFluids.LIQUID_CHOCOLATE_DARK_BLOCK, 20, 2, 3, WaterFluid.FLOW_SCALE
        )
    );

    public static final DeferredHolder<Block, LiquidBlock> LIQUID_CHOCOLATE_DARK_BLOCK = BLOCKS.registerBlock(
        "liquid_chocolate_dark",
        props -> new LiquidBlock(LIQUID_CHOCOLATE_DARK.get(), liquidBlock(props))
    );

    public static final DeferredHolder<Fluid, BaseFlowingFluid> LIQUID_CHOCOLATE_WHITE = FLUIDS.register(
        "liquid_chocolate_white",
        () -> new WaterMovementFlowingFluid(
            liquid("liquid_chocolate_white", AddonItems.LIQUID_CHOCOLATE_WHITE_BUCKET.key()),
            AddonFluids.LIQUID_CHOCOLATE_WHITE_BLOCK, 20, 2, 3, WaterFluid.FLOW_SCALE
        )
    );

    public static final DeferredHolder<Block, LiquidBlock> LIQUID_CHOCOLATE_WHITE_BLOCK = BLOCKS.registerBlock(
        "liquid_chocolate_white",
        props -> new LiquidBlock(LIQUID_CHOCOLATE_WHITE.get(), liquidBlock(props))
    );

    public static final DeferredHolder<Fluid, PotionFluid> POTION = FLUIDS.register(
        "potion",
        () -> new PotionFluid(Fluid.Properties.of()
            .descriptionId("block.%s.potion".formatted(AnvilCraftPigeonPlus.MOD_ID))
            .explosionResistance(100)
            .soundEvent(SoundEvents.BOTTLE_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BOTTLE_EMPTY))
    );

    private static Fluid.Properties bucketFluid(String name, ResourceKey<Item> bucket) {
        return Fluid.Properties.of()
            .descriptionId("block.%s.%s".formatted(AnvilCraftPigeonPlus.MOD_ID, name))
            .bucketItem(bucket)
            .explosionResistance(100)
            .soundEvent(SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY);
    }

    private static Fluid.Properties liquid(String name, ResourceKey<Item> bucket) {
        return bucketFluid(name, bucket).drag(0.8f).supportsBoating(true);
    }

    private static BlockBehaviour.Properties liquidBlock(BlockBehaviour.Properties properties) {
        return properties.replaceable()
            .noCollision()
            .strength(100)
            .pushReaction(PushReaction.POPPED)
            .noLootTable()
            .noSound()
            .liquid();
    }

    public static void register(IEventBus modEventBus) {
        FLUIDS.register(modEventBus);
        BLOCKS.register(modEventBus);
    }
}
