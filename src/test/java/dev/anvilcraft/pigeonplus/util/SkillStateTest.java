package dev.anvilcraft.pigeonplus.util;

import net.minecraft.world.food.FoodData;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

import static dev.anvilcraft.pigeonplus.util.SkillCooldowns.Skill.ROCKET_PUNCH;
import static dev.anvilcraft.pigeonplus.util.SkillCooldowns.Skill.UPPERCUT;

final class SkillStateTest {
    public static void main(String[] args) {
        if (!SkillStateTest.class.desiredAssertionStatus()) {
            throw new IllegalStateException("回归检查需要启用 Java 断言");
        }
        cooldownsExpireIndependentlyAndAcceptResync();
        invalidPacketOrdinalsDoNotSelectAnotherSkill();
        climbingKeepsFirstImpulseUntilDashEnds();
        verticalAndHorizontalMovementKeepTheirOwnDuration();
        horizontalProjectionPreservesHeading();
        punchHungerStopsAtZero();
    }

    private static void punchHungerStopsAtZero() {
        FoodData food = new FoodData();
        food.setFoodLevel(5);
        SkillGate.consumePunchHunger(food);
        assert food.getFoodLevel() == 2;
        SkillGate.consumePunchHunger(food);
        assert food.getFoodLevel() == 0;
        SkillGate.consumePunchHunger(food);
        assert food.getFoodLevel() == 0;
    }

    private static void horizontalProjectionPreservesHeading() {
        assert PunchTargeting.horizontal(new Vec3(0, 1, 0)).equals(new Vec3(0, 0, 1));
        assert PunchTargeting.horizontal(new Vec3(-0.0009, -1, 0)).equals(new Vec3(0, 0, 1));
        assert PunchTargeting.horizontal(new Vec3(-0.001, 1, 0)).equals(new Vec3(-1, 0, 0));
        Vec3 direction = PunchTargeting.horizontal(new Vec3(3, -12, 4));
        assert direction.distanceToSqr(new Vec3(0.6, 0, 0.8)) < 1E-20;
    }

    private static void cooldownsExpireIndependentlyAndAcceptResync() {
        SkillCooldowns.applySync(ROCKET_PUNCH, 2);
        SkillCooldowns.applySync(UPPERCUT, 22);
        SkillCooldowns.clientTick();
        assert SkillCooldowns.remainingTicks(ROCKET_PUNCH, 0.5f) == 0.5f;
        assert SkillCooldowns.remainingSecondsCeil(UPPERCUT, 0.5f) == 2;
        SkillCooldowns.clientTick();
        assert SkillCooldowns.isReady(ROCKET_PUNCH, 0);
        assert SkillCooldowns.isOnCooldownClient(UPPERCUT);
        SkillCooldowns.applySync(UPPERCUT, 1);
        SkillCooldowns.clientTick();
        assert !SkillCooldowns.isOnCooldownClient(UPPERCUT);
    }

    private static void invalidPacketOrdinalsDoNotSelectAnotherSkill() {
        for (SkillCooldowns.Skill skill : SkillCooldowns.Skill.values()) {
            assert SkillCooldowns.Skill.byOrdinal(skill.ordinal()) == skill;
        }
        assert SkillCooldowns.Skill.byOrdinal(-1) == null;
        assert SkillCooldowns.Skill.byOrdinal(SkillCooldowns.Skill.values().length) == null;
    }

    private static void climbingKeepsFirstImpulseUntilDashEnds() {
        UUID player = UUID.randomUUID();
        RocketPunchDashRegistry.start(player, new Vec3(1, 0, 0), 2, 2, 90);
        RocketPunchDashRegistry.climb(player, 0.25);
        RocketPunchDashRegistry.climb(player, 0.75);
        RocketPunchDashRegistry.tick(player);
        var dash = RocketPunchDashRegistry.get(player);
        assert dash != null && dash.climbSpeed() == 0.25;
        RocketPunchDashRegistry.tick(player);
        assert !RocketPunchDashRegistry.isDashing(player);
    }

    private static void verticalAndHorizontalMovementKeepTheirOwnDuration() {
        UUID player = UUID.randomUUID();
        UppercutAscentRegistry.start(player, 0.5, 2);
        SlamLeapRegistry.start(player, new Vec3(0, 0, -1), 0.75, 0.25, 1);
        var leap = SlamLeapRegistry.get(player);
        assert leap != null && new Vec3(0, 0.25, -0.75).equals(SlamLeapRegistry.leapVelocity(leap));
        SlamLeapRegistry.tick(player);
        UppercutAscentRegistry.tick(player);
        assert !SlamLeapRegistry.isLeaping(player);
        var ascent = UppercutAscentRegistry.get(player);
        assert ascent != null && new Vec3(0, 0.5, 0).equals(UppercutAscentRegistry.ascentVelocity(ascent));
        UppercutAscentRegistry.tick(player);
        assert !UppercutAscentRegistry.isAscending(player);
    }
}
