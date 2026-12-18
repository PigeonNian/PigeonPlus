package dev.anvilcraft.pigeonplus.integration.jei.category;

import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.anvilcraft.pigeonplus.init.AddonRecipeTypes;
import dev.anvilcraft.pigeonplus.integration.jei.AnvilCraftPigeonPlusJeiPlugin;
import dev.anvilcraft.pigeonplus.recipe.ReformingRecipe;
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

public class ReformingCategory extends LargeCauldronCategory<RecipeHolder<ReformingRecipe>> {
    private static final Component BLENDER_REQUIREMENT = Component.translatable(
        "gui.anvilcraft_pigeon_plus.category.reforming.need_blender"
    ).withStyle(ChatFormatting.GOLD);
    private static final Component MAGNET_REQUIREMENT = Component.translatable(
        "gui.anvilcraft_pigeon_plus.category.reforming.need_magnet"
    ).withStyle(ChatFormatting.GOLD);

    public ReformingCategory(IGuiHelper helper) {
        super(helper, new ItemStack(ModBlocks.MAGNET_BLOCK));
    }

    @Override
    public RecipeType<RecipeHolder<ReformingRecipe>> getRecipeType() {
        return AnvilCraftPigeonPlusJeiPlugin.REFORMING;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("gui.anvilcraft_pigeon_plus.category.reforming");
    }

    @Override
    public void setRecipe(
        IRecipeLayoutBuilder builder,
        RecipeHolder<ReformingRecipe> recipeHolder,
        IFocusGroup focuses
    ) {
        ReformingRecipe recipe = recipeHolder.value();
        for (int index = 0; index < recipe.inputs().size(); index++) {
            var input = recipe.inputs().get(index);
            JeiFluidUtil.addFluidSlot(
                builder,
                RecipeIngredientRole.INPUT,
                inputX(index) + 1,
                inputY(index) + 1,
                16,
                16,
                input.getAmount(),
                false,
                List.of(input)
            );
        }
        builder.addSlot(RecipeIngredientRole.CATALYST, CATALYST_X + 1, BLENDER_Y + 1)
            .addItemStacks(List.of(
                new ItemStack(AddonBlocks.BLENDER),
                new ItemStack(AddonBlocks.ELECTRIC_BLENDER)
            ))
            .addRichTooltipCallback((slotView, tooltip) -> tooltip.add(BLENDER_REQUIREMENT));
        // 磁铁块单独一格：两者缺一不可，轮播会让人误以为「有其一即可」。
        builder.addSlot(RecipeIngredientRole.CATALYST, CATALYST_X + 1, REQUIREMENT_Y + 1)
            .addItemStack(new ItemStack(ModBlocks.MAGNET_BLOCK))
            .addRichTooltipCallback((slotView, tooltip) -> tooltip.add(MAGNET_REQUIREMENT));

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
    }

    @Override
    public void draw(
        RecipeHolder<ReformingRecipe> recipeHolder,
        IRecipeSlotsView recipeSlotsView,
        GuiGraphics guiGraphics,
        double mouseX,
        double mouseY
    ) {
        drawGrid(guiGraphics, recipeHolder.value().inputs().size());
    }

    public static void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(
            AnvilCraftPigeonPlusJeiPlugin.REFORMING,
            JeiRecipeUtil.getRecipeHoldersFromType(AddonRecipeTypes.REFORMING_TYPE.get())
        );
    }

    public static void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        // 只有「大型炼药锅 + 巨型铁砧」这套组合能执行重整：
        // 普通铁砧、皇家/余烬/浮霜/超限/幽匿铁砧都不行，不能沿用本体的通用铁砧催化剂列表。
        registration.addRecipeCatalyst(
            new ItemStack(ModBlocks.GIANT_ANVIL), AnvilCraftPigeonPlusJeiPlugin.REFORMING);
        registration.addRecipeCatalyst(
            ModBlocks.LARGE_CAULDRON.asStack(), AnvilCraftPigeonPlusJeiPlugin.REFORMING);
        registration.addRecipeCatalyst(
            new ItemStack(AddonBlocks.BLENDER), AnvilCraftPigeonPlusJeiPlugin.REFORMING);
        registration.addRecipeCatalyst(
            new ItemStack(AddonBlocks.ELECTRIC_BLENDER), AnvilCraftPigeonPlusJeiPlugin.REFORMING);
        registration.addRecipeCatalyst(
            ModBlocks.MAGNET_BLOCK.asStack(), AnvilCraftPigeonPlusJeiPlugin.REFORMING);
    }
}
