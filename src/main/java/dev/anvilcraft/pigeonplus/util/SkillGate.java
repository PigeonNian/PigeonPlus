package dev.anvilcraft.pigeonplus.util;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;

public final class SkillGate {
    private static final int PUNCH_HUNGER_COST = 3;

    private SkillGate() {
    }

    static void consumePunchHunger(FoodData food) {
        food.setFoodLevel(Math.max(0, food.getFoodLevel() - PUNCH_HUNGER_COST));
    }

    public static boolean isBusy(Player player) {
        return isCharging(player)
            || RocketPunchManager.isDashing(player)
            || UppercutManager.isAscending(player)
            || SlamManager.isSlamming(player);
    }

    public static boolean isCharging(Player player) {
        return player.isUsingItem() && DoomfistEnchantmentUtil.isDoomfistHammer(player.getUseItem());
    }
}
