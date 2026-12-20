package dev.anvilcraft.pigeonplus.init;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.dubhe.anvilcraft.block.cauldron.Layered4LevelCauldronBlock;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.cauldron.CauldronInteractions;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCauldronInteractionEvent;

@EventBusSubscriber(modid = AnvilCraftPigeonPlus.MOD_ID)
public class AddonInteractionMap {
    public static final CauldronInteraction.Dispatcher MIXED_BIOMASS = new CauldronInteraction.Dispatcher();
    public static final CauldronInteraction.Dispatcher LIQUID_CHOCOLATE = new CauldronInteraction.Dispatcher();
    public static final CauldronInteraction.Dispatcher LIQUID_CHOCOLATE_DARK = new CauldronInteraction.Dispatcher();
    public static final CauldronInteraction.Dispatcher LIQUID_CHOCOLATE_WHITE = new CauldronInteraction.Dispatcher();

    @SubscribeEvent
    public static void registerDispatchers(RegisterCauldronInteractionEvent.Dispatcher event) {
        event.register(AnvilCraftPigeonPlus.of("mixed_biomass"), MIXED_BIOMASS);
        event.register(AnvilCraftPigeonPlus.of("liquid_chocolate"), LIQUID_CHOCOLATE);
        event.register(AnvilCraftPigeonPlus.of("liquid_chocolate_dark"), LIQUID_CHOCOLATE_DARK);
        event.register(AnvilCraftPigeonPlus.of("liquid_chocolate_white"), LIQUID_CHOCOLATE_WHITE);
    }

    @SubscribeEvent
    public static void registerInteractions(RegisterCauldronInteractionEvent.Interaction event) {
        liquidCauldron(event, "mixed_biomass",
            AddonBlocks.MIXED_BIOMASS_CAULDRON.get(), AddonItems.MIXED_BIOMASS_BUCKET.get());
        liquidCauldron(event, "liquid_chocolate",
            AddonBlocks.LIQUID_CHOCOLATE_CAULDRON.get(), AddonItems.LIQUID_CHOCOLATE_BUCKET.get());
        liquidCauldron(event, "liquid_chocolate_dark",
            AddonBlocks.LIQUID_CHOCOLATE_DARK_CAULDRON.get(), AddonItems.LIQUID_CHOCOLATE_DARK_BUCKET.get());
        liquidCauldron(event, "liquid_chocolate_white",
            AddonBlocks.LIQUID_CHOCOLATE_WHITE_CAULDRON.get(), AddonItems.LIQUID_CHOCOLATE_WHITE_BUCKET.get());
    }

    private static void liquidCauldron(
        RegisterCauldronInteractionEvent.Interaction event,
        String name,
        Layered4LevelCauldronBlock cauldron,
        Item bucket
    ) {
        event.register(
            AnvilCraftPigeonPlus.of(name),
            Items.BUCKET,
            (state, level, pos, player, hand, stack) -> CauldronInteractions.fillBucket(
                state, level, pos, player, hand, stack, bucket.getDefaultInstance(), cauldron::isFull, SoundEvents.BUCKET_FILL
            )
        );
        event.register(
            Identifier.withDefaultNamespace("empty"),
            bucket,
            (state, level, pos, player, hand, stack) -> CauldronInteractions.emptyBucket(
                level, pos, player, hand, stack, cauldron.fullFilled(), SoundEvents.BUCKET_EMPTY
            )
        );
    }
}
