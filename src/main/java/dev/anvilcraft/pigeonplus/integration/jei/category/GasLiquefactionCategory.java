package dev.anvilcraft.pigeonplus.integration.jei.category;

import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.anvilcraft.pigeonplus.integration.jei.AnvilCraftPigeonPlusJeiPlugin;
import dev.anvilcraft.pigeonplus.init.AddonRecipeTypes;
import dev.anvilcraft.pigeonplus.recipe.GasLiquefactionRecipe;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import dev.dubhe.anvilcraft.integration.jei.util.JeiFluidUtil;
import dev.dubhe.anvilcraft.integration.jei.util.JeiRecipeUtil;
import dev.dubhe.anvilcraft.integration.jei.util.JeiRenderHelper;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeHolderType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;

public class GasLiquefactionCategory implements IRecipeCategory<RecipeHolder<GasLiquefactionRecipe>> {
    private static final int WIDTH = 162;
    private static final int HEIGHT = 72;
    private static final int GAS_X = 8;
    private static final int FLUID_Y = 30;
    private static final int LIQUID_X = 138;
    private static final int LEFT_ARROW_X = 40;
    private static final int LEFT_ARROW_Y = 30;
    private static final float TANK_SCALE = 1.6f;

    private final Component title;
    private final IDrawable icon;
    private final IDrawable pump;
    private final IDrawable slotDefault;
    private final IDrawable arrowDefault;

    public GasLiquefactionCategory(IGuiHelper helper) {
        this.title = Component.translatable("gui.anvilcraft_pigeon_plus.category.gas_liquefaction");
        this.icon = helper.createDrawableItemStack(new ItemStack(ModBlocks.LARGE_FLUID_TANK));
        this.pump = helper.createDrawableItemStack(new ItemStack(ModBlocks.PUMP));
        this.slotDefault = JeiRenderHelper.getSlotDefault(helper);
        this.arrowDefault = JeiRenderHelper.getArrowDefault(helper);
    }

    @Override
    public IRecipeHolderType<GasLiquefactionRecipe> getRecipeType() {
        return AnvilCraftPigeonPlusJeiPlugin.GAS_LIQUEFACTION;
    }

    @Override
    public Component getTitle() {
        return this.title;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return this.icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<GasLiquefactionRecipe> holder, IFocusGroup focuses) {
        GasLiquefactionRecipe recipe = holder.value();
        JeiFluidUtil.addFluidSlot(
            builder, RecipeIngredientRole.INPUT, GAS_X, FLUID_Y, 16, 16,
            recipe.inputTemplate().amount(), false, List.of(recipe.input())
        );
        JeiFluidUtil.addFluidSlot(
            builder, RecipeIngredientRole.OUTPUT, LIQUID_X, FLUID_Y, 16, 16,
            recipe.outputTemplate().amount(), false, List.of(recipe.output())
        );
    }

    @Override
    public void draw(
        RecipeHolder<GasLiquefactionRecipe> recipe,
        IRecipeSlotsView recipeSlotsView,
        GuiGraphicsExtractor guiGraphics,
        double mouseX,
        double mouseY
    ) {
        this.slotDefault.draw(guiGraphics, GAS_X - 1, FLUID_Y - 1);
        this.slotDefault.draw(guiGraphics, LIQUID_X - 1, FLUID_Y - 1);
        this.arrowDefault.draw(guiGraphics, LEFT_ARROW_X, LEFT_ARROW_Y);
        this.arrowDefault.draw(guiGraphics, 108, 30);
        this.pump.draw(guiGraphics, LEFT_ARROW_X, 40);
        guiGraphics.pose().pushMatrix();
        guiGraphics.pose().translate((WIDTH - 16 * TANK_SCALE) / 2, 25);
        guiGraphics.pose().scale(TANK_SCALE, TANK_SCALE);
        guiGraphics.item(new ItemStack(ModBlocks.LARGE_FLUID_TANK), 0, 0);
        guiGraphics.pose().popMatrix();
        guiGraphics.text(
            Minecraft.getInstance().font,
            Component.translatable("gui.anvilcraft_pigeon_plus.gas_liquefaction.fill_then"),
            69,
            7,
            0xFF404040,
            false
        );
        guiGraphics.text(
            Minecraft.getInstance().font,
            Component.translatable("gui.anvilcraft_pigeon_plus.gas_liquefaction.liquefy"),
            108,
            55,
            0xFF404040,
            false
        );
        guiGraphics.text(
            Minecraft.getInstance().font,
            Component.translatable("gui.anvilcraft_pigeon_plus.gas_liquefaction.keep_pumping"),
            32,
            55,
            0xFF404040,
            false
        );
    }

    public static void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(
            AnvilCraftPigeonPlusJeiPlugin.GAS_LIQUEFACTION,
            JeiRecipeUtil.getRecipeHoldersFromType(AddonRecipeTypes.GAS_LIQUEFACTION_TYPE.get())
        );
    }

    public static void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(
            AnvilCraftPigeonPlusJeiPlugin.GAS_LIQUEFACTION,
            AddonBlocks.ANVIL_PUMP, ModBlocks.PUMP, ModBlocks.LARGE_FLUID_TANK
        );
    }
}
