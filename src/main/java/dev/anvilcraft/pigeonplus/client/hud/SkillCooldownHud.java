package dev.anvilcraft.pigeonplus.client.hud;

import dev.anvilcraft.pigeonplus.util.DoomfistEnchantmentUtil;
import dev.anvilcraft.pigeonplus.util.SkillCooldowns;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** 按最宽技能行对齐右下角的冷却提示，技能就绪时仍保留行高。 */
public final class SkillCooldownHud {
    private static final SkillCooldowns.Skill[] SKILLS = SkillCooldowns.Skill.values();
    private static final int MARGIN = 6;
    private static final int ROW_HEIGHT = 11;
    private static final int GAP = 4;
    private static final int COLOR_READY = 0xFFFFFFFF;
    private static final int COLOR_COOLDOWN = 0xFF5A5A5A;
    private static final int COLOR_KEY = 0xFF9A9A9A;

    private SkillCooldownHud() {
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.screen != null) {
            return;
        }
        LocalPlayer player = minecraft.player;
        if (player == null || !DoomfistEnchantmentUtil.isWieldingDoomfist(player)) {
            return;
        }

        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(minecraft.isPaused());
        Row[] rows = new Row[SKILLS.length];
        int widest = 0;
        for (int i = 0; i < SKILLS.length; i++) {
            Row row = measure(minecraft, SKILLS[i], partialTick);
            rows[i] = row;
            widest = Math.max(widest, row.width());
        }
        int left = graphics.guiWidth() - MARGIN - widest;
        int y = graphics.guiHeight() - MARGIN - rows.length * ROW_HEIGHT;
        for (Row row : rows) {
            row.draw(graphics, minecraft.font, left, y);
            y += ROW_HEIGHT;
        }
    }

    private static Row measure(Minecraft minecraft, SkillCooldowns.Skill skill, float partialTick) {
        KeyMapping mapping = mappingFor(minecraft, skill.keyHint());
        String key = mapping == null || mapping.isUnbound() ? "" : "[" + mapping.getTranslatedKeyMessage().getString() + "]";
        Component label = Component.translatable(skill.translationKey());
        int seconds = SkillCooldowns.remainingSecondsCeil(skill, partialTick);
        String cooldown = seconds > 0 ? Integer.toString(seconds) : "";
        Font font = minecraft.font;
        int keyWidth = font.width(key);
        int labelWidth = font.width(label);
        // 未绑定按键时仍按两列间距计算整行宽度，绘制时省略按键列。
        int width = keyWidth + labelWidth + font.width(cooldown) + 2 * GAP;
        return new Row(key, label, cooldown, keyWidth, labelWidth, width);
    }

    private static KeyMapping mappingFor(Minecraft minecraft, SkillCooldowns.KeyHint hint) {
        return switch (hint) {
            case USE -> minecraft.options.keyUse;
            case SHIFT -> minecraft.options.keyShift;
            case INVENTORY -> minecraft.options.keyInventory;
        };
    }

    private record Row(String key, Component label, String cooldown, int keyWidth, int labelWidth, int width) {
        void draw(GuiGraphics graphics, Font font, int x, int y) {
            if (!key.isEmpty()) {
                graphics.drawString(font, key, x, y, COLOR_KEY, true);
                x += keyWidth + GAP;
            }
            int color = cooldown.isEmpty() ? COLOR_READY : COLOR_COOLDOWN;
            graphics.drawString(font, label, x, y, color, true);
            if (!cooldown.isEmpty()) {
                graphics.drawString(font, cooldown, x + labelWidth + GAP, y, color, true);
            }
        }
    }
}
