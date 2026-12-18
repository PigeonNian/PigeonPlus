package dev.anvilcraft.pigeonplus.integration.jei.category;

import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.anvilcraft.pigeonplus.init.AddonRecipeTypes;
import dev.anvilcraft.pigeonplus.integration.jei.AnvilCraftPigeonPlusJeiPlugin;
import dev.anvilcraft.pigeonplus.recipe.FermentationRecipe;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import dev.dubhe.anvilcraft.integration.jei.util.JeiFluidUtil;
import dev.dubhe.anvilcraft.integration.jei.util.JeiRecipeUtil;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;

public class FermentationCategory extends LargeCauldronCategory<RecipeHolder<FermentationRecipe>> {
    private static final int INPUT_X = 15;
    private static final int INPUT_Y = 23;

    private static final Component BLENDER_REQUIREMENT = Component.translatable(
        "gui.anvilcraft_pigeon_plus.category.fermentation.need_blender"
    ).withStyle(ChatFormatting.GOLD);
    private static final Component HEAT_REQUIREMENT = Component.translatable(
        "gui.anvilcraft_pigeon_plus.category.fermentation.need_heat"
    ).withStyle(ChatFormatting.GOLD);

    public FermentationCategory(IGuiHelper helper) {
        super(helper, new ItemStack(AddonBlocks.BLENDER));
    }

    @Override
    public RecipeType<RecipeHolder<FermentationRecipe>> getRecipeType() {
        return AnvilCraftPigeonPlusJeiPlugin.FERMENTATION;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("gui.anvilcraft_pigeon_plus.category.fermentation");
    }

    @Override
    public void setRecipe(
        IRecipeLayoutBuilder builder,
        RecipeHolder<FermentationRecipe> recipeHolder,
        IFocusGroup focuses
    ) {
        FermentationRecipe recipe = recipeHolder.value();
        JeiFluidUtil.addFluidSlot(
            builder,
            RecipeIngredientRole.INPUT,
            INPUT_X + 1,
            INPUT_Y + 1,
            16,
            16,
            recipe.input().getAmount(),
            false,
            List.of(recipe.input())
        );
        JeiFluidUtil.addFluidSlot(
            builder,
            RecipeIngredientRole.OUTPUT,
            OUTPUT_X + 1,
            OUTPUT_Y + 1,
            16,
            16,
            recipe.output().getAmount(),
            true,
            List.of(recipe.output())
        );
        builder.addSlot(RecipeIngredientRole.CATALYST, CATALYST_X + 1, BLENDER_Y + 1)
            .addItemStacks(List.of(
                new ItemStack(AddonBlocks.BLENDER),
                new ItemStack(AddonBlocks.ELECTRIC_BLENDER)
            ))
            .addRichTooltipCallback((slotView, tooltip) -> tooltip.add(BLENDER_REQUIREMENT));
        // 热源单独一格：和搅拌机缺一不可，混在一格里轮播会看成二选一。
        builder.addSlot(RecipeIngredientRole.CATALYST, CATALYST_X + 1, REQUIREMENT_Y + 1)
            .addItemStacks(List.of(
                new ItemStack(ModBlocks.HEATER),
                new ItemStack(ModBlocks.BURNING_HEATER)
            ))
            .addRichTooltipCallback((slotView, tooltip) -> tooltip.add(HEAT_REQUIREMENT));
    }

    @Override
    public void draw(
        RecipeHolder<FermentationRecipe> recipeHolder,
        IRecipeSlotsView recipeSlotsView,
        GuiGraphics guiGraphics,
        double mouseX,
        double mouseY
    ) {
        drawSingleInput(guiGraphics, INPUT_X, INPUT_Y);
    }

    public static void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(
            AnvilCraftPigeonPlusJeiPlugin.FERMENTATION,
            JeiRecipeUtil.getRecipeHoldersFromType(AddonRecipeTypes.FERMENTATION_TYPE.get())
        );
    }

    public static void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(
            ModBlocks.LARGE_CAULDRON.asStack(), AnvilCraftPigeonPlusJeiPlugin.FERMENTATION);
        registration.addRecipeCatalyst(
            ModBlocks.GIANT_ANVIL.asStack(), AnvilCraftPigeonPlusJeiPlugin.FERMENTATION);
        registration.addRecipeCatalyst(
            new ItemStack(AddonBlocks.BLENDER), AnvilCraftPigeonPlusJeiPlugin.FERMENTATION);
        registration.addRecipeCatalyst(
            new ItemStack(AddonBlocks.ELECTRIC_BLENDER), AnvilCraftPigeonPlusJeiPlugin.FERMENTATION);
        registration.addRecipeCatalyst(
            new ItemStack(ModBlocks.HEATER), AnvilCraftPigeonPlusJeiPlugin.FERMENTATION);
        registration.addRecipeCatalyst(
            new ItemStack(ModBlocks.BURNING_HEATER), AnvilCraftPigeonPlusJeiPlugin.FERMENTATION);
    }
}
