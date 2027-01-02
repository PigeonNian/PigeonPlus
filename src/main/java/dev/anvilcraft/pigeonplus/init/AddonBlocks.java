package dev.anvilcraft.pigeonplus.init;

import com.mojang.math.Quadrant;
import dev.anvilcraft.lib.v2.registrum.util.entry.BlockEntry;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.block.AddonLiquidCauldronBlock;
import dev.anvilcraft.pigeonplus.block.AirIntakeBlock;
import dev.anvilcraft.pigeonplus.block.AnvilPumpBlock;
import dev.anvilcraft.pigeonplus.block.BlenderBlock;
import dev.anvilcraft.pigeonplus.block.ElectricBlenderBlock;
import dev.anvilcraft.pigeonplus.block.FeedSpreaderBlock;
import dev.anvilcraft.pigeonplus.block.FilledCookiePillarBlock;
import dev.anvilcraft.pigeonplus.block.LargeCreamyBreadRollBlock;
import dev.anvilcraft.pigeonplus.block.LargeFireworksRocketBlock;
import dev.anvilcraft.pigeonplus.block.LargeTntBlock;
import dev.anvilcraft.pigeonplus.block.MixedBiomassCauldronBlock;
import dev.anvilcraft.pigeonplus.block.NozzleBlock;
import dev.anvilcraft.pigeonplus.block.NozzleLightBlock;
import dev.anvilcraft.pigeonplus.block.PigeonAnvilBlock;
import dev.anvilcraft.pigeonplus.block.RocketLaunchPadBlock;
import dev.anvilcraft.pigeonplus.block.RocketTankBlock;
import dev.anvilcraft.pigeonplus.block.StasisBeaconBlock;
import dev.anvilcraft.pigeonplus.block.state.LargeCreamyBreadRollPart;
import dev.anvilcraft.pigeonplus.block.state.LargeFireworksRocketPart;
import dev.anvilcraft.pigeonplus.data.AddonItemModelUtil;
import dev.dubhe.anvilcraft.item.block.FlexibleMultiPartBlockItem;
import dev.dubhe.anvilcraft.item.block.SimpleMultiPartBlockItem;
import dev.dubhe.anvilcraft.block.multipart.FlexibleMultiPartBlock;
import dev.dubhe.anvilcraft.block.multipart.SimpleMultiPartBlock;
import dev.dubhe.anvilcraft.block.state.Cube3x3PartHalf;
import dev.dubhe.anvilcraft.block.state.DirectionCube3x3PartHalf;
import dev.dubhe.anvilcraft.block.cauldron.Layered4LevelCauldronBlock;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import dev.dubhe.anvilcraft.init.block.ModBlockTags;
import dev.dubhe.anvilcraft.util.registrater.DataGenUtil;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.core.Direction;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.registries.DeferredHolder;

import static dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus.REGISTRUM;

public class AddonBlocks {
    private static final Identifier PAPER_BLOCK_END =
        AnvilCraftPigeonPlus.of("block/paper_block");
    private static final Identifier PAPER_BLOCK_SIDE =
        AnvilCraftPigeonPlus.of("block/paper_block_side");

    static {
        REGISTRUM.defaultCreativeTab(AddonItemGroups.ADDON_ITEMS.key());
    }

    public static final BlockEntry<PigeonAnvilBlock> PIGEON_ANVIL = REGISTRUM
        .block("pigeon_anvil", PigeonAnvilBlock::new)
        .initialProperties(() -> Blocks.ANVIL)
        .properties(properties -> properties.noOcclusion().sound(BlockSoundSets.WOOL))
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            MultiVariantGenerator.dispatch(ctx.getEntry(), variant("block/pigeon_anvil"))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING_ALT)))
        .item(BlockItem::new)
        .model(() -> (ctx, gen) -> gen.createWithExistingModel(ctx.get(), AnvilCraftPigeonPlus.of("block/pigeon_anvil")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE, BlockTags.ANVIL)
        .register();

    public static final BlockEntry<BlenderBlock> BLENDER = REGISTRUM
        .block("blender", BlenderBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            MultiVariantGenerator.dispatch(ctx.getEntry()).with(
                PropertyDispatch.initial(BlenderBlock.WORKING).generate(working -> variant(working
                    ? "block/blender/pneumatic_blender_active"
                    : "block/blender/pneumatic_blender")))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING)))
        .lang("Air Blender")
        .item(BlockItem::new)
        .model(() -> (ctx, gen) -> AddonItemModelUtil.oversizedItem(
            gen, ctx.get(), AnvilCraftPigeonPlus.of("block/blender/pneumatic_blender")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<ElectricBlenderBlock> ELECTRIC_BLENDER = REGISTRUM
        .block("electric_blender", ElectricBlenderBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            MultiVariantGenerator.dispatch(ctx.getEntry()).with(
                PropertyDispatch.initial(BlenderBlock.WORKING, ElectricBlenderBlock.HEATING)
                    .generate((working, heating) -> variant(working || heating
                        ? "block/blender/electric_blender_active"
                        : "block/blender/electric_blender")))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING)))
        .item(BlockItem::new)
        .model(() -> (ctx, gen) -> AddonItemModelUtil.oversizedItem(
            gen, ctx.get(), AnvilCraftPigeonPlus.of("block/blender/electric_blender")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<AnvilPumpBlock> ANVIL_PUMP = REGISTRUM
        .block("anvil_pump", AnvilPumpBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(properties -> properties.noOcclusion().sound(BlockSoundSets.METAL))
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            MultiVariantGenerator.dispatch(ctx.getEntry(), variant("block/anvil_pump"))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING_ALT)))
        .item(BlockItem::new)
        .model(() -> (ctx, gen) -> AddonItemModelUtil.oversizedItem(
            gen, ctx.get(), AnvilCraftPigeonPlus.of("block/anvil_pump_full")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<AirIntakeBlock> AIR_INTAKE = REGISTRUM
        .block("air_intake", AirIntakeBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(properties -> properties.noOcclusion().sound(BlockSoundSets.METAL))
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            MultiVariantGenerator.dispatch(ctx.getEntry()).with(
                PropertyDispatch.initial(AirIntakeBlock.ORIENTATION).generate(orientation -> {
                    int[] rotation = AirIntakeBlock.getModelRotation(orientation);
                    return variant("block/air_intake")
                        .with(VariantMutator.X_ROT.withValue(Quadrant.parseJson(rotation[0])))
                        .with(VariantMutator.Y_ROT.withValue(Quadrant.parseJson(rotation[1])));
                }))))
        .item(BlockItem::new)
        .model(() -> (ctx, gen) -> gen.createWithExistingModel(ctx.get(), ctx.getId().withPrefix("item/")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<FeedSpreaderBlock> FEED_SPREADER = REGISTRUM
        .block("feed_spreader", FeedSpreaderBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(properties -> properties.noOcclusion().sound(BlockSoundSets.METAL))
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            BlockModelGenerators.createSimpleBlock(ctx.getEntry(), variant("block/feed_spreader_bottom"))))
        .item(BlockItem::new)
        .model(() -> (ctx, gen) -> AddonItemModelUtil.oversizedItem(
            gen, ctx.get(), AnvilCraftPigeonPlus.of("block/feed_spreader_full")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<RocketLaunchPadBlock> ROCKET_LAUNCH_PAD = REGISTRUM
        .block("rocket_launch_pad", RocketLaunchPadBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(p -> p.noOcclusion().pushReaction(PushReaction.IMMOVEABLE))
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            BlockModelGenerators.createSimpleBlock(ctx.getEntry(), variant("block/rocket_launch_pad"))))
        .item(BlockItem::new)
        .model(() -> (ctx, gen) -> gen.createWithExistingModel(ctx.get(), AnvilCraftPigeonPlus.of("block/rocket_launch_pad")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<Block> ROCKET_LANDING_LEG = REGISTRUM
        .block("rocket_landing_leg", Block::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(p -> p.noOcclusion().pushReaction(PushReaction.IMMOVEABLE))
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            BlockModelGenerators.createSimpleBlock(ctx.getEntry(), variant("block/rocket_landing_leg"))))
        .item(BlockItem::new)
        .model(() -> (ctx, gen) -> gen.createWithExistingModel(ctx.get(), AnvilCraftPigeonPlus.of("block/rocket_landing_leg")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<Block> ROCKET_CONTROLLER = REGISTRUM
        .block("rocket_controller", Block::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(p -> p.noOcclusion().pushReaction(PushReaction.IMMOVEABLE))
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            BlockModelGenerators.createSimpleBlock(ctx.getEntry(), variant("block/rocket_controller"))))
        .item(BlockItem::new)
        .model(() -> (ctx, gen) -> gen.createWithExistingModel(ctx.get(), AnvilCraftPigeonPlus.of("block/rocket_controller")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<RocketTankBlock> ROCKET_TANK = REGISTRUM
        .block("rocket_tank", RocketTankBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(p -> p
            .noOcclusion()
            .pushReaction(PushReaction.IMMOVEABLE)
            .isViewBlocking((state, level, pos, nearPlane) -> false))
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            MultiVariantGenerator.dispatch(ctx.getEntry()).with(
                PropertyDispatch.initial(RocketTankBlock.PART).generate(part -> variant(
                    part == Cube3x3PartHalf.MID_CENTER ? "block/rocket_tank" : "block/nozzle_part")))))
        .loot(SimpleMultiPartBlock::loot)
        .item(SimpleMultiPartBlockItem<Cube3x3PartHalf>::new)
        .model(() -> (ctx, gen) -> AddonItemModelUtil.oversizedItem(
            gen, ctx.get(), AnvilCraftPigeonPlus.of("block/rocket_tank")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<NozzleBlock> NOZZLE = REGISTRUM
        .block("nozzle", NozzleBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(properties -> properties
            .noOcclusion()
            .sound(BlockSoundSets.METAL)
            .forceSolidOn()
            .explosionResistance(1200))
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            MultiVariantGenerator.dispatch(ctx.getEntry()).with(
                PropertyDispatch.initial(NozzleBlock.PART, NozzleBlock.FACING)
                    .generate((part, facing) -> variant(
                            part == DirectionCube3x3PartHalf.MID_CENTER ? "block/nozzle" : "block/nozzle_part")
                        .with(nozzleXRot(facing))
                        .with(horizontalYRot(facing))))))
        .loot(FlexibleMultiPartBlock::loot)
        .item(FlexibleMultiPartBlockItem<DirectionCube3x3PartHalf, EnumProperty<Direction>, Direction>::new)
        .model(() -> (ctx, gen) -> AddonItemModelUtil.oversizedItem(
            gen, ctx.get(), AnvilCraftPigeonPlus.of("block/nozzle")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    // 空区段不会存储标记为空气的方块，因此仅复用空气的空形状和不可见渲染。
    public static final BlockEntry<NozzleLightBlock> NOZZLE_LIGHT = REGISTRUM
        .block("nozzle_light", NozzleLightBlock::new)
        .properties(properties -> properties
            .replaceable()
            .noCollision()
            .noOcclusion()
            .noLootTable()
            .pushReaction(PushReaction.POPPED)
            .lightLevel(state -> LightEngine.MAX_LEVEL))
        .tag(BlockTags.REPLACEABLE)
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(
            ctx.getEntry(), BlockModelGenerators.plainVariant(Identifier.withDefaultNamespace("block/air")))))
        .register();

    public static final BlockEntry<StasisBeaconBlock> STASIS_BEACON = REGISTRUM
        .block("stasis_beacon", StasisBeaconBlock::new)
        .initialProperties(() -> Blocks.BEACON)
        .properties(properties -> properties.isValidSpawn(Blocks::never))
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            BlockModelGenerators.createSimpleBlock(ctx.getEntry(), variant("block/stasis_beacon"))))
        .item(BlockItem::new)
        .model(() -> (ctx, gen) -> gen.createWithExistingModel(ctx.get(), AnvilCraftPigeonPlus.of("block/stasis_beacon")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<MixedBiomassCauldronBlock> MIXED_BIOMASS_CAULDRON = REGISTRUM
        .block("mixed_biomass_cauldron", MixedBiomassCauldronBlock::new)
        .initialProperties(() -> Blocks.CAULDRON)
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            MultiVariantGenerator.dispatch(ctx.getEntry()).with(
                PropertyDispatch.initial(MixedBiomassCauldronBlock.LEVEL).generate(level ->
                    variant("block/mixed_biomass_cauldron_%s".formatted(level == 4 ? "full" : "level" + level))))))
        .loot((tables, block) -> tables.dropOther(block, Items.CAULDRON))
        .tag(BlockTags.MINEABLE_WITH_PICKAXE, BlockTags.CAULDRONS)
        .onRegister(block -> Item.BY_BLOCK.put(block, Items.CAULDRON))
        .register();

    public static final BlockEntry<AddonLiquidCauldronBlock> LIQUID_CHOCOLATE_CAULDRON = liquidCauldron(
        "liquid_chocolate",
        AddonInteractionMap.LIQUID_CHOCOLATE
    );

    public static final BlockEntry<AddonLiquidCauldronBlock> LIQUID_CHOCOLATE_DARK_CAULDRON = liquidCauldron(
        "liquid_chocolate_dark",
        AddonInteractionMap.LIQUID_CHOCOLATE_DARK
    );

    public static final BlockEntry<AddonLiquidCauldronBlock> LIQUID_CHOCOLATE_WHITE_CAULDRON = liquidCauldron(
        "liquid_chocolate_white",
        AddonInteractionMap.LIQUID_CHOCOLATE_WHITE
    );

    public static final BlockEntry<FilledCookiePillarBlock> CHOCOLATE_COOKIE_PILLAR =
        filledCookiePillar("chocolate_cookie_pillar", AddonFluids.LIQUID_CHOCOLATE);

    public static final BlockEntry<FilledCookiePillarBlock> DARK_CHOCOLATE_COOKIE_PILLAR =
        filledCookiePillar("dark_chocolate_cookie_pillar", AddonFluids.LIQUID_CHOCOLATE_DARK);

    public static final BlockEntry<FilledCookiePillarBlock> WHITE_CHOCOLATE_COOKIE_PILLAR =
        filledCookiePillar("white_chocolate_cookie_pillar", AddonFluids.LIQUID_CHOCOLATE_WHITE);

    private static BlockEntry<AddonLiquidCauldronBlock> liquidCauldron(
        String name,
        CauldronInteraction.Dispatcher interactions
    ) {
        return REGISTRUM
            .block(name + "_cauldron", properties -> new AddonLiquidCauldronBlock(properties, interactions))
            .initialProperties(() -> Blocks.CAULDRON)
            .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
                MultiVariantGenerator.dispatch(ctx.getEntry()).with(
                    PropertyDispatch.initial(Layered4LevelCauldronBlock.LEVEL).generate(level ->
                        variant("block/%s_cauldron_%s".formatted(
                            name,
                            level == 4 ? "full" : "level" + level))))))
            .loot((tables, block) -> tables.dropOther(block, Items.CAULDRON))
            .tag(BlockTags.MINEABLE_WITH_PICKAXE, BlockTags.CAULDRONS)
            .onRegister(block -> Item.BY_BLOCK.put(block, Items.CAULDRON))
            .register();
    }

    private static BlockEntry<FilledCookiePillarBlock> filledCookiePillar(
        String name,
        DeferredHolder<Fluid, BaseFlowingFluid> fluid
    ) {
        return REGISTRUM
            .block(name, properties -> new FilledCookiePillarBlock(properties, fluid.get()))
            .properties(properties -> properties
                .mapColor(MapColor.NETHER)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .strength(0.4F)
                .sound(BlockSoundSets.NETHERRACK))
            .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
                BlockModelGenerators.createAxisAlignedPillarBlock(
                    ctx.getEntry(), variant("block/" + name))))
            .lang(chocolateLangName(name))
            .loot((tables, block) -> tables.dropOther(block, ModBlocks.COOKIE_PILLAR.get()))
            .tag(BlockTags.MINEABLE_WITH_PICKAXE)
            .register();
    }

    private static String chocolateLangName(String name) {
        return switch (name) {
            case "dark_chocolate_cookie_pillar" -> "Dark Chocolate Sandwich Cookie Pillar";
            case "white_chocolate_cookie_pillar" -> "White Chocolate Sandwich Cookie Pillar";
            default -> "Chocolate Sandwich Cookie Pillar";
        };
    }

    public static final BlockEntry<LargeFireworksRocketBlock> LARGE_FIREWORKS_ROCKET = REGISTRUM
        .block("large_fireworks_rocket", LargeFireworksRocketBlock::new)
        .initialProperties(() -> Blocks.WOOL.pick(DyeColor.WHITE))
        .properties(properties -> properties
            .sound(BlockSoundSets.WOOL)
            .noOcclusion()
            .isViewBlocking((state, level, pos, nearPlane) -> false))
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            MultiVariantGenerator.dispatch(ctx.getEntry()).with(
                PropertyDispatch.initial(LargeFireworksRocketBlock.PART, LargeFireworksRocketBlock.FACING)
                    .generate((part, facing) -> variant(
                            "block/large_fireworks_rocket_" + part.getModelName())
                        .with(horizontalYRot(facing))))))
        .loot(SimpleMultiPartBlock::loot)
        .item(SimpleMultiPartBlockItem<LargeFireworksRocketPart>::new)
        .model(() -> (ctx, gen) -> AddonItemModelUtil.oversizedItem(
            gen, ctx.get(), AnvilCraftPigeonPlus.of("item/large_fireworks_rocket_model")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<LargeTntBlock> LARGE_TNT = REGISTRUM
        .block("large_tnt", LargeTntBlock::new)
        .lang("Large TNT")
        .initialProperties(() -> Blocks.TNT)
        .properties(properties -> properties
            .noOcclusion()
            .pushReaction(PushReaction.IMMOVEABLE)
            .isViewBlocking((state, level, pos, nearPlane) -> false))
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            MultiVariantGenerator.dispatch(ctx.getEntry()).with(
                PropertyDispatch.initial(LargeTntBlock.PART).generate(part -> variant("block/" + LargeTntBlock.getModelName(part))))))
        .loot(SimpleMultiPartBlock::loot)
        .item(SimpleMultiPartBlockItem<Cube3x3PartHalf>::new)
        .model(() -> (ctx, gen) -> AddonItemModelUtil.oversizedItem(gen, ctx.get(), ctx.getId().withPrefix("block/")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<LargeCreamyBreadRollBlock> LARGE_CREAMY_BREAD_ROLL = REGISTRUM
        .block("large_creamy_bread_roll", LargeCreamyBreadRollBlock::new)
        .initialProperties(() -> Blocks.WOOL.pick(DyeColor.WHITE))
        .properties(properties -> properties
            .sound(BlockSoundSets.WOOL)
            .noOcclusion()
            .pushReaction(PushReaction.IMMOVEABLE)
            .isViewBlocking((state, level, pos, nearPlane) -> false))
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            MultiVariantGenerator.dispatch(ctx.getEntry()).with(
                PropertyDispatch.initial(
                        LargeCreamyBreadRollBlock.PART,
                        LargeCreamyBreadRollBlock.FACING,
                        LargeCreamyBreadRollBlock.CONNECTED_FRONT,
                        LargeCreamyBreadRollBlock.CONNECTED_BACK)
                    .generate((part, facing, front, back) -> variant(
                            "block/" + LargeCreamyBreadRollBlock.getModelName(part, front, back))
                        .with(breadRollXRot(facing))
                        .with(horizontalYRot(facing))))))
        .loot(FlexibleMultiPartBlock::loot)
        .item(FlexibleMultiPartBlockItem<LargeCreamyBreadRollPart, EnumProperty<Direction>, Direction>::new)
        .model(() -> (ctx, gen) -> gen.createWithExistingModel(
            ctx.get(), AnvilCraftPigeonPlus.of("block/large_creamy_bread_roll")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE, ModBlockTags.ANVIL_HAMMER_DENYLIST)
        .register();

    public static final BlockEntry<Block> PAPER_BLOCK = REGISTRUM
        .block("paper_block", Block::new)
        .initialProperties(() -> Blocks.WOOL.pick(DyeColor.WHITE))
        .blockstate(() -> (ctx, gen) -> gen.blockStateOutput.accept(
            BlockModelGenerators.createSimpleBlock(ctx.getEntry(), variant("block/paper_block"))))
        .item(BlockItem::new)
        .build()
        .tag(BlockTags.WOOL)
        .register();

    public static final BlockEntry<StairBlock> PAPER_BLOCK_STAIRS = REGISTRUM
        .block("paper_block_stairs", properties ->
            new StairBlock(PAPER_BLOCK.get().defaultBlockState(), properties))
        .initialProperties(() -> Blocks.WOOL.pick(DyeColor.WHITE))
        .blockstate(() -> DataGenUtil.stairsBlock(PAPER_BLOCK_END, PAPER_BLOCK_END, PAPER_BLOCK_SIDE))
        .item(BlockItem::new)
        .build()
        .tag(BlockTags.WOOL)
        .register();

    public static final BlockEntry<SlabBlock> PAPER_BLOCK_SLAB = REGISTRUM
        .block("paper_block_slab", SlabBlock::new)
        .initialProperties(() -> Blocks.WOOL.pick(DyeColor.WHITE))
        .blockstate(() -> DataGenUtil.slabBlock(PAPER_BLOCK_END, PAPER_BLOCK_END, PAPER_BLOCK_SIDE))
        .loot((tables, block) -> tables.add(block, tables.createSlabItemTable(block)))
        .item(BlockItem::new)
        .build()
        .tag(BlockTags.WOOL)
        .register();

    public static void register() {
    }

    private static MultiVariant variant(String path) {
        return BlockModelGenerators.plainVariant(AnvilCraftPigeonPlus.of(path));
    }

    private static VariantMutator horizontalYRot(Direction facing) {
        return switch (facing) {
            case EAST -> BlockModelGenerators.Y_ROT_90;
            case SOUTH -> BlockModelGenerators.Y_ROT_180;
            case WEST -> BlockModelGenerators.Y_ROT_270;
            default -> BlockModelGenerators.NOP;
        };
    }

    private static VariantMutator breadRollXRot(Direction facing) {
        return switch (facing) {
            case UP -> BlockModelGenerators.X_ROT_90;
            case DOWN -> BlockModelGenerators.X_ROT_270;
            default -> BlockModelGenerators.NOP;
        };
    }

    private static VariantMutator nozzleXRot(Direction facing) {
        return switch (facing) {
            case DOWN -> BlockModelGenerators.X_ROT_180;
            case UP -> BlockModelGenerators.NOP;
            default -> BlockModelGenerators.X_ROT_90;
        };
    }
}
