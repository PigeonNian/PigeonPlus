package dev.anvilcraft.pigeonplus.integration.jei.category;

import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.anvilcraft.pigeonplus.integration.jei.AnvilCraftPigeonPlusJeiPlugin;
import dev.anvilcraft.pigeonplus.integration.jei.recipe.PotionBrewingJeiRecipe;
import dev.anvilcraft.pigeonplus.integration.jei.recipe.PotionBrewingJeiRecipes;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import dev.dubhe.anvilcraft.integration.jei.util.JeiFluidUtil;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class PotionBulkBrewingCategory extends LargeCauldronCategory<PotionBrewingJeiRecipe> {
    private static final int DISPLAY_AMOUNT = 8000;

    private static final Component BLENDER_ACTIVE = Component.translatable(
        "gui.anvilcraft_pigeon_plus.category.potion_bulk_brewing.need_blender"
    ).withStyle(ChatFormatting.GOLD);
    private static final Component HEAT_ACTIVE = Component.translatable(
        "gui.anvilcraft_pigeon_plus.category.potion_bulk_brewing.need_heat"
    ).withStyle(ChatFormatting.GOLD);
    private static final Component BULK = Component.translatable(
        "gui.anvilcraft_pigeon_plus.category.potion_bulk_brewing.bulk"
    ).withStyle(ChatFormatting.GRAY);

    public PotionBulkBrewingCategory(IGuiHelper helper) {
        super(helper, ModBlocks.LARGE_CAULDRON.asStack());
    }

    @Override
    public IRecipeType<PotionBrewingJeiRecipe> getRecipeType() {
        return AnvilCraftPigeonPlusJeiPlugin.POTION_BULK_BREWING;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("gui.anvilcraft_pigeon_plus.category.potion_bulk_brewing");
    }

    @Override
    public void setRecipe(
        IRecipeLayoutBuilder builder,
        PotionBrewingJeiRecipe recipe,
        IFocusGroup focuses
    ) {
        IRecipeSlotBuilder fluidInput = JeiFluidUtil.addFluidSlot(
            builder,
            RecipeIngredientRole.INPUT,
            inputX(0) + 1,
            inputY(0) + 1,
            16,
            16,
            DISPLAY_AMOUNT,
            true,
            recipe.inputs()
        );
        builder.addSlot(RecipeIngredientRole.INPUT, inputX(1) + 1, inputY(1) + 1)
            .add(recipe.reagent())
            .addRichTooltipCallback((slotView, tooltip) -> tooltip.add(BULK));
        builder.addSlot(RecipeIngredientRole.CRAFTING_STATION, CATALYST_X + 1, BLENDER_Y + 1)
            .addItemStacks(List.of(
                new ItemStack(AddonBlocks.ELECTRIC_BLENDER),
                new ItemStack(AddonBlocks.BLENDER)
            ))
            .addRichTooltipCallback((slotView, tooltip) -> tooltip.add(BLENDER_ACTIVE));
        builder.addSlot(RecipeIngredientRole.CRAFTING_STATION, CATALYST_X + 1, REQUIREMENT_Y + 1)
            .addItemStacks(List.of(
                new ItemStack(ModBlocks.HEATER),
                new ItemStack(ModBlocks.BURNING_HEATER)
            ))
            .addRichTooltipCallback((slotView, tooltip) -> tooltip.add(HEAT_ACTIVE));

        IRecipeSlotBuilder fluidOutput = JeiFluidUtil.addFluidSlot(
            builder,
            RecipeIngredientRole.OUTPUT,
            OUTPUT_X + 1,
            OUTPUT_Y + 1,
            16,
            16,
            DISPLAY_AMOUNT,
            true,
            recipe.outputs()
        );
        // 输入与输出按索引一一对应，联动让两边同步切换。
        // JEI 要求两端候选数量完全相等，否则抛异常、整个分类点不开，所以两端都验证。
        if (recipe.inputs().size() > 1
            && recipe.outputs().size() == recipe.inputs().size()) {
            builder.createFocusLink(fluidInput, fluidOutput);
        }
        // 药水流体没有桶，JeiFluidUtil 那套「用桶物品登记」在这里是空转，
        // 所以补上药水物品，玩家拿药水物品按 U/R 才能查到酿造配方。
        builder.addInvisibleIngredients(RecipeIngredientRole.INPUT)
            .addItemStacks(PotionBrewingJeiRecipes.potionItemsOf(recipe.inputs()));
        builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT)
            .addItemStacks(PotionBrewingJeiRecipes.potionItemsOf(recipe.outputs()));
    }

    @Override
    public void draw(
        PotionBrewingJeiRecipe recipe,
        IRecipeSlotsView recipeSlotsView,
        GuiGraphicsExtractor guiGraphics,
        double mouseX,
        double mouseY
    ) {
        drawGrid(guiGraphics, 2);
    }

    public static void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(
            AnvilCraftPigeonPlusJeiPlugin.POTION_BULK_BREWING,
            PotionBrewingJeiRecipes.build(DISPLAY_AMOUNT)
        );
    }

    public static void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(
            AnvilCraftPigeonPlusJeiPlugin.POTION_BULK_BREWING,
            ModBlocks.GIANT_ANVIL, ModBlocks.LARGE_CAULDRON, AddonBlocks.ELECTRIC_BLENDER,
            AddonBlocks.BLENDER, ModBlocks.HEATER, ModBlocks.BURNING_HEATER
        );
    }
}
