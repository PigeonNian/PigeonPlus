package dev.anvilcraft.pigeonplus.integration.jei.category;

import dev.dubhe.anvilcraft.block.LargeCauldronBlock;
import dev.dubhe.anvilcraft.block.state.Cube3x3PartHalf;
import dev.dubhe.anvilcraft.client.support.RenderSupport;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import dev.dubhe.anvilcraft.integration.jei.util.JeiBlockIngredientUtil;
import dev.dubhe.anvilcraft.integration.jei.util.JeiRenderHelper;
import mezz.jei.api.gui.ITickTimer;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** 大锅配方共用同一套模型和槽位坐标，各分类保留各自的输入排列和催化剂顺序。 */
abstract class LargeCauldronCategory<T> implements IRecipeCategory<T> {
    private static final float MODEL_SCALE = 7.5F;
    static final int OUTPUT_X = 129;
    static final int OUTPUT_Y = 24;
    static final int CATALYST_X = 100;
    static final int BLENDER_Y = 41;
    static final int REQUIREMENT_Y = 59;

    private final IDrawable icon;
    private final IDrawable slot;
    private final IDrawable arrowIn;
    private final IDrawable arrowOut;
    private final ITickTimer timer;
    private final BlockState largeCauldron;
    private final BlockState giantAnvil;

    LargeCauldronCategory(IGuiHelper helper, ItemStack icon) {
        this.icon = helper.createDrawableItemStack(icon);
        this.slot = JeiRenderHelper.getSlotDefault(helper);
        this.arrowIn = JeiRenderHelper.getArrowInput(helper);
        this.arrowOut = JeiRenderHelper.getArrowOutput(helper);
        this.timer = helper.createTickTimer(30, 60, true);
        this.largeCauldron = ModBlocks.LARGE_CAULDRON.getDefaultState()
            .setValue(LargeCauldronBlock.HALF, Cube3x3PartHalf.MID_CENTER);
        this.giantAnvil = JeiBlockIngredientUtil.getRenderablePreviewState(
            ModBlocks.GIANT_ANVIL.getDefaultState());
    }

    @Override
    public int getWidth() {
        return 162;
    }

    @Override
    public int getHeight() {
        return 82;
    }

    @Override
    public IDrawable getIcon() {
        return this.icon;
    }

    static int inputX(int index) {
        return 6 + index % 2 * 19;
    }

    static int inputY(int index) {
        return 14 + index / 2 * 19;
    }

    void drawGrid(GuiGraphics graphics, int inputs) {
        for (int index = 0; index < inputs; index++) {
            slot.draw(graphics, inputX(index), inputY(index));
        }
        drawCatalysts(graphics);
        slot.draw(graphics, OUTPUT_X, OUTPUT_Y);
        drawCauldron(graphics);
    }

    void drawSingleInput(GuiGraphics graphics, int x, int y) {
        slot.draw(graphics, x, y);
        slot.draw(graphics, OUTPUT_X, OUTPUT_Y);
        drawCatalysts(graphics);
        drawCauldron(graphics);
    }

    private void drawCatalysts(GuiGraphics graphics) {
        slot.draw(graphics, CATALYST_X, BLENDER_Y);
        slot.draw(graphics, CATALYST_X, REQUIREMENT_Y);
    }

    private void drawCauldron(GuiGraphics guiGraphics) {
        this.arrowIn.draw(guiGraphics, 47, 30);
        this.arrowOut.draw(guiGraphics, 99, 29);

        float anvilYOffset = JeiRenderHelper.getAnvilAnimationOffset(this.timer) / 3F;
        RenderSupport.renderBlock(
            guiGraphics, this.giantAnvil, 81, 23 + anvilYOffset, 20, MODEL_SCALE, RenderSupport.SINGLE_BLOCK);
        RenderSupport.renderBlock(
            guiGraphics, this.largeCauldron, 81, 45, 10, MODEL_SCALE, RenderSupport.SINGLE_BLOCK);
    }
}
