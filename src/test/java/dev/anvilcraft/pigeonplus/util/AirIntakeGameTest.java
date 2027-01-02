package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.block.AirIntakeBlock;
import dev.anvilcraft.pigeonplus.block.entity.AirIntakeBlockEntity;
import dev.anvilcraft.pigeonplus.block.entity.AnvilPumpBlockEntity;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.dubhe.anvilcraft.block.state.Orientation;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import dev.dubhe.anvilcraft.util.GravityManager.GravitySourceManager;
import dev.dubhe.anvilcraft.util.GravityManager.GravitySourceType;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(AnvilCraftPigeonPlus.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AirIntakeGameTest {
    private static final BlockPos INTAKE = new BlockPos(2, 2, 2);

    private static void setup(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(INTAKE);
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                helper.setBlock(x, 2, z, Blocks.STONE);
            }
        }
        helper.setBlock(INTAKE.below(2), ModBlocks.CREATIVE_GENERATOR.get());
        helper.setBlock(INTAKE.below(), ModBlocks.PUMP.get());
        helper.setBlock(INTAKE, AddonBlocks.AIR_INTAKE.get());
        helper.setBlock(1, 1, 2, ModBlocks.TRANSMISSION_POLE.get());
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(
                level.getBlockEntity(pos) instanceof AirIntakeBlockEntity intake && intake.isWorking(),
                "进气口未工作"
            );
            Vec3 center = Vec3.atBottomCenterOf(pos.above());
            helper.assertTrue(
                GravitySourceManager.calculateGravityVector(level, center, 0.08).y < 0,
                "工作中的进气口缺少引力"
            );
        });
    }

    @GameTest(template = "stasis")
    public static void hoglins(GameTestHelper helper) {
        setup(helper);
        Vec3 center = Vec3.atBottomCenterOf(helper.absolutePos(INTAKE.above()));
        List<Mob> herd = new ArrayList<>();
        helper.runAtTickTime(10, () -> {
            for (int i = 0; i < 32; i++) {
                double angle = i * Math.PI / 16;
                Vec3 start = new Vec3(2.5 + 1.6 * Math.cos(angle), 3, 2.5 + 1.6 * Math.sin(angle));
                var hoglin = helper.spawn(EntityType.HOGLIN, start);
                hoglin.setBaby(false);
                herd.add(hoglin);
            }
        });
        for (int tick = 25; tick <= 65; tick++) {
            helper.runAtTickTime(tick, () -> {
                for (var mob : herd) {
                    helper.assertTrue(
                        mob.position().distanceTo(center) < 0.4,
                        "疣猪兽偏离进气口 " + mob.position().subtract(center)
                    );
                    helper.assertTrue(mob.getHealth() == mob.getMaxHealth(), "吸附期间受到挤压伤害");
                }
            });
        }
        helper.runAtTickTime(66, () -> helper.setBlock(INTAKE.above(6), Blocks.ANVIL));
        helper.runAtTickTime(86, () -> {
            for (var mob : herd) {
                var damage = mob.getLastDamageSource();
                helper.assertTrue(damage != null && damage.is(DamageTypes.FALLING_ANVIL), "铁砧漏砸疣猪兽 " + damage);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "stasis")
    public static void release(GameTestHelper helper) {
        setup(helper);
        Vec3 center = Vec3.atBottomCenterOf(helper.absolutePos(INTAKE.above()));
        var calf = helper.spawn(EntityType.HOGLIN, 1, 3, 2);
        calf.setBaby(true);
        var cow = helper.spawn(EntityType.COW, 3, 3, 2);
        var chicken = helper.spawn(EntityType.CHICKEN, 2, 3, 1);
        var pig = helper.spawn(EntityType.PIG, 2, 3, 3);
        helper.runAtTickTime(40, () -> {
            for (var mob : List.of(calf, cow, chicken, pig)) {
                helper.assertTrue(
                    mob.position().distanceTo(center) < 0.4,
                    mob.getType() + " 偏离进气口 " + mob.position().subtract(center)
                );
            }
            helper.setBlock(INTAKE.below(), Blocks.AIR);
        });
        // 两个实体完全同心时原版没有推挤方向，错开后观察停泵后的分离。
        helper.runAtTickTime(43, () -> {
            cow.setPos(center.add(0.1, 0, 0));
            pig.setPos(center.subtract(0.1, 0, 0));
        });
        helper.runAtTickTime(53, () -> {
            helper.assertTrue(
                GravitySourceManager.calculateGravityVector(helper.getLevel(), center, 0.08).equals(Vec3.ZERO),
                "停泵后仍有引力"
            );
            helper.assertTrue(cow.distanceTo(pig) > 0.5, "停泵后生物仍未分开");
            helper.succeed();
        });
    }

    @GameTest(template = "stasis")
    public static void sight(GameTestHelper helper) {
        setup(helper);
        var level = helper.getLevel();
        BlockPos wall = INTAKE.above(2);
        helper.setBlock(wall, Blocks.STONE);
        var hoglin = helper.spawnWithNoFreeWill(EntityType.HOGLIN, wall.above());
        hoglin.setBaby(false);
        helper.runAtTickTime(20, () -> {
            Vec3 point = hoglin.getBoundingBox().getCenter();
            helper.assertTrue(
                GravitySourceManager.calculateGravityVector(level, point, 0.08).equals(Vec3.ZERO),
                "进气口引力穿过实心墙"
            );
            helper.assertTrue(Math.abs(hoglin.getDeltaMovement().y) < 0.2, "进气口隔墙吸附生物");
            BlockPos other = helper.absolutePos(wall.above().east());
            GravitySourceManager.addSource(level, other, new GravitySourceType(1, 3));
            try {
                helper.assertTrue(
                    GravitySourceManager.calculateGravityVector(level, point, 0.08).x > 0,
                    "进气口遮挡影响了其他引力源"
                );
            } finally {
                GravitySourceManager.removeSource(level, other);
            }
            helper.setBlock(wall, Blocks.IRON_BARS);
        });
        helper.runAtTickTime(25, () -> {
            Vec3 point = hoglin.getBoundingBox().getCenter();
            helper.assertTrue(
                GravitySourceManager.calculateGravityVector(level, point, 0.08).equals(Vec3.ZERO),
                "铁栏应遮挡中心射线"
            );
            helper.assertTrue(hoglin.getDeltaMovement().y < -0.3, "进气口未吸住铁栏两侧露出的生物");
            helper.setBlock(INTAKE.above(), Blocks.STONE);
        });
        helper.runAtTickTime(28, () -> {
            Vec3 front = Vec3.atCenterOf(helper.absolutePos(INTAKE.above()));
            helper.assertTrue(
                GravitySourceManager.calculateGravityVector(level, front, 0.08).equals(Vec3.ZERO),
                "堵住进气面后引力未消失"
            );
            helper.setBlock(INTAKE.above(), Blocks.AIR);
        });
        helper.runAtTickTime(31, () -> {
            Vec3 front = Vec3.atCenterOf(helper.absolutePos(INTAKE.above()));
            helper.assertTrue(
                GravitySourceManager.calculateGravityVector(level, front, 0.08).y < 0,
                "移开障碍后引力未恢复"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "stasis")
    public static void side(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(INTAKE);
        helper.setBlock(INTAKE.west(), AddonBlocks.ANVIL_PUMP.get());
        helper.setBlock(
            INTAKE,
            AddonBlocks.AIR_INTAKE.getDefaultState().setValue(AirIntakeBlock.ORIENTATION, Orientation.EAST_UP)
        );
        var pump = (AnvilPumpBlockEntity) level.getBlockEntity(pos.west());
        helper.assertTrue(pump != null && pump.activate(10), "铁砧泵未启动");
        var hoglin = helper.spawn(EntityType.HOGLIN, 4, 2, 2);
        hoglin.setBaby(false);
        helper.runAfterDelay(15, () -> {
            Vec3 offset = hoglin.getBoundingBox().getCenter().subtract(Vec3.atCenterOf(pos.east()));
            helper.assertTrue(offset.length() < 0.4, "侧向进气口未吸住疣猪兽 " + offset);
            helper.setBlock(INTAKE, Blocks.AIR);
            helper.assertTrue(
                GravitySourceManager.calculateGravityVector(level, hoglin.position(), 0.08).equals(Vec3.ZERO),
                "拆除后仍有引力"
            );
            helper.setBlock(INTAKE.above(4), AddonBlocks.ANVIL_PUMP.get());
            helper.setBlock(
                INTAKE.above(3),
                AddonBlocks.AIR_INTAKE.getDefaultState().setValue(AirIntakeBlock.ORIENTATION, Orientation.DOWN_NORTH)
            );
            var topPump = (AnvilPumpBlockEntity) level.getBlockEntity(pos.above(4));
            helper.assertTrue(topPump != null && topPump.activate(10), "顶部铁砧泵未启动");
        });
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(
                Math.abs(hoglin.getBoundingBox().maxY - pos.above(3).getY()) < 0.2,
                "倒挂进气口未吸住疣猪兽"
            );
            helper.succeed();
        });
    }
}
