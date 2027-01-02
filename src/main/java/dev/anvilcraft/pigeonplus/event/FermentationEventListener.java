package dev.anvilcraft.pigeonplus.event;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.init.AddonRecipeTypes;
import dev.anvilcraft.pigeonplus.recipe.FermentationRecipe;
import dev.dubhe.anvilcraft.api.event.AnvilEvent;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.recipe.sync.RecipesRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

import java.util.List;

/** 普通铁砧与巨型铁砧都可以触发发酵。 */
@EventBusSubscriber(modid = AnvilCraftPigeonPlus.MOD_ID)
public class FermentationEventListener {
    @SubscribeEvent
    public static void onAnvilLand(AnvilEvent.OnLand event) {
        tryFerment(event.getLevel(), event.getPos());
    }

    @SubscribeEvent
    public static void onGiantAnvilLand(AnvilEvent.GiantOnLand event) {
        tryFerment(event.getLevel(), event.getPos());
    }

    private static void tryFerment(Level level, BlockPos anvilPos) {
        CauldronReaction reaction = CauldronReaction.FERMENTATION;
        LargeCauldronBlockEntity main = reaction.findReadyCauldron(level, anvilPos);
        if (main == null) {
            return;
        }
        for (RecipeHolder<FermentationRecipe> holder
            : RecipesRecord.getRecipes(level).byType(AddonRecipeTypes.FERMENTATION_TYPE.get())) {
            FermentationRecipe recipe = holder.value();
            if (reaction.process(main.getFluids(), List.of(recipe.input()), recipe.output())) {
                CauldronReaction.consumeFuel(level, main.getBlockPos());
                return;
            }
        }
    }
}
