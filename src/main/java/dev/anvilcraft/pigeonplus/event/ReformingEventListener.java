package dev.anvilcraft.pigeonplus.event;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.init.AddonRecipeTypes;
import dev.anvilcraft.pigeonplus.recipe.ReformingRecipe;
import dev.dubhe.anvilcraft.api.event.AnvilEvent;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.entity.FallingGiantAnvilEntity;
import dev.dubhe.anvilcraft.recipe.sync.RecipesRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** 巨型铁砧在配有磁铁催化剂的加热搅拌装置上触发蒸汽重整。 */
@EventBusSubscriber(modid = AnvilCraftPigeonPlus.MOD_ID)
public class ReformingEventListener {
    // 巨型铁砧逐格发出的 OnLand 事件才提供紧贴锅体的坐标。
    @SubscribeEvent
    public static void onAnvilLand(AnvilEvent.OnLand event) {
        if (!(event.getEntity() instanceof FallingGiantAnvilEntity)) {
            return;
        }
        tryReform(event.getLevel(), event.getPos());
    }

    private static void tryReform(Level level, BlockPos anvilPos) {
        CauldronReaction reaction = CauldronReaction.REFORMING;
        LargeCauldronBlockEntity main = reaction.findReadyCauldron(level, anvilPos);
        if (main == null) {
            return;
        }
        for (RecipeHolder<ReformingRecipe> holder
            : RecipesRecord.getRecipes(level).byType(AddonRecipeTypes.REFORMING_TYPE.get())) {
            ReformingRecipe recipe = holder.value();
            if (reaction.process(main.getFluids(), recipe.inputs(), recipe.output())) {
                CauldronReaction.consumeFuel(level, main.getBlockPos());
                return;
            }
        }
    }
}
