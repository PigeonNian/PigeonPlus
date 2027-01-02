package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.block.StasisBeaconBlock;
import dev.anvilcraft.pigeonplus.block.entity.StasisBeaconBlockEntity;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(AnvilCraftPigeonPlus.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StasisGameTest {
    @GameTest(template = "stasis")
    public static void fallingAnvil(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos beacon = helper.absolutePos(new BlockPos(2, 1, 2));
        FallingBlockEntity anvil = FallingBlockEntity.fall(level, beacon.above(6), Blocks.ANVIL.defaultBlockState());
        double initialY = anvil.getY();
        helper.runAfterDelay(3, () -> {
            Vec3 locked = anvil.position();
            helper.assertTrue(locked.y < initialY, "铁砧应先下落再锁定");
            helper.assertTrue(StasisTimeFreezeManager.tryFreeze(anvil, beacon, level.getGameTime()), "铁砧锁定失败");
            checkPosition(helper, anvil, locked);
            FallingBlockEntity sand = FallingBlockEntity.fall(level, beacon.above(8), Blocks.SAND.defaultBlockState());
            double sandY = sand.getY();
            helper.runAfterDelay(5, () -> {
                checkPosition(helper, anvil, locked);
                helper.assertTrue(sand.getY() < sandY, "未锁定的下落方块应继续移动");
                StasisTimeFreezeManager.release(level, anvil.getUUID(), true);
                helper.runAfterDelay(3, () -> {
                    helper.assertTrue(anvil.getY() < locked.y, "解锁后铁砧应恢复下落");
                    helper.succeed();
                });
            });
        });
    }

    private static BlockPos placePoweredBeacon(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        var base = ModBlocks.FROST_METAL_BLOCK.get().defaultBlockState();
        for (var block : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, -1, 1))) {
            level.setBlockAndUpdate(block.immutable(), base);
        }
        level.setBlockAndUpdate(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(pos, AddonBlocks.STASIS_BEACON.get().defaultBlockState());
        return pos;
    }

    @GameTest(template = "stasis", timeoutTicks = 120)
    public static void comparator(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = placePoweredBeacon(helper);
        BlockPos comparator = pos.west();
        var state = Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.EAST);
        level.setBlockAndUpdate(comparator, state);
        var mob = helper.spawn(EntityType.VILLAGER, 2.5f, 4, 2.5f);
        mob.setNoAi(true);
        mob.setNoGravity(true);

        // 在两次底座检查之间完成整个开关周期，并留出比较器自身的更新延迟。
        helper.startSequence()
            .thenWaitUntil(() -> helper.assertTrue(level.getGameTime() % 80 == 1, "等待底座检查结束"))
            .thenExecute(() -> level.removeBlock(pos.east(), false))
            .thenExecuteAfter(1, () -> {
                helper.assertTrue(StasisTimeFreezeManager.isFrozenBy(mob, pos), "断电首刻应重新冻结实体");
                checkSignal(helper, comparator, 0, "目标静止");
                StasisTimeFreezeManager.captureMomentum(mob, new Vec3(0, -32, 0));
            })
            .thenExecuteAfter(4, () -> {
                checkSignal(helper, comparator, 9, "累计速度达到 32");
                StasisTimeFreezeManager.captureMomentum(mob, new Vec3(0, -96, 0));
            })
            .thenExecuteAfter(4, () -> {
                checkSignal(helper, comparator, 13, "累计速度达到 128");
                StasisTimeFreezeManager.captureMomentum(mob, new Vec3(0, -128, 0));
            })
            .thenExecuteAfter(4, () -> {
                checkSignal(helper, comparator, 15, "累计速度达到 256");
                level.setBlockAndUpdate(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            })
            .thenExecuteAfter(1, () -> {
                helper.assertTrue(!StasisTimeFreezeManager.isFrozen(mob), "通电首刻应释放实体");
                helper.assertTrue(level.getBlockState(pos).getAnalogOutputSignal(level, pos) == 0, "释放时应立即清空信标输出");
                mob.discard();
            })
            .thenExecuteAfter(3, () -> checkSignal(helper, comparator, 0, "信标通电"))
            .thenSucceed();
    }

    private static void checkSignal(GameTestHelper helper, BlockPos comparator, int expected, String condition) {
        int actual = helper.getLevel().getSignal(comparator, Direction.EAST);
        helper.assertTrue(actual == expected, condition + "时比较器应输出 " + expected + "，实际输出 " + actual);
    }

    @GameTest(template = "stasis")
    public static void redstone(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = placePoweredBeacon(helper);
        if (!(level.getBlockEntity(pos) instanceof StasisBeaconBlockEntity beacon)) {
            helper.fail("静滞信标缺失");
            return;
        }
        var mob = helper.spawn(EntityType.VILLAGER, 2.5f, 4, 2.5f);
        Runnable tick = () -> StasisBeaconBlockEntity.tick(level, pos, level.getBlockState(pos), beacon);
        tick.run();
        for (int cycle = 0; cycle < 2; cycle++) {
            level.removeBlock(pos.east(), false);
            tick.run();
            helper.assertTrue(level.getBlockState(pos).getValue(StasisBeaconBlock.LIT), "断电首刻应恢复光柱");
            helper.assertTrue(StasisTimeFreezeManager.isFrozenBy(mob, pos), "断电首刻应锁定生物");
            level.setBlockAndUpdate(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            tick.run();
            helper.assertTrue(!StasisTimeFreezeManager.isFrozen(mob), "通电应立即释放生物");
            helper.assertTrue(!level.getBlockState(pos).getValue(StasisBeaconBlock.LIT), "通电应关闭光柱");
        }
        level.removeBlock(pos.below(), false);
        level.removeBlock(pos.east(), false);
        tick.run();
        helper.assertTrue(!StasisTimeFreezeManager.isFrozen(mob), "底座残缺时不能重新锁定");
        level.setBlockAndUpdate(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        tick.run();
        level.setBlockAndUpdate(pos.below(), ModBlocks.FROST_METAL_BLOCK.get().defaultBlockState());
        level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
        level.removeBlock(pos.east(), false);
        tick.run();
        helper.assertTrue(!StasisTimeFreezeManager.isFrozen(mob), "断电时不能穿过遮挡锁定生物");
        level.setBlockAndUpdate(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        tick.run();
        level.removeBlock(pos.above(), false);
        level.removeBlock(pos.east(), false);
        tick.run();
        helper.assertTrue(StasisTimeFreezeManager.isFrozenBy(mob, pos), "移除遮挡后应在断电首刻恢复锁定");
        helper.succeed();
    }

    private static void checkPosition(GameTestHelper helper, Entity entity, Vec3 locked) {
        helper.assertTrue(entity.position().equals(locked), "实体偏离锁定位置");
        helper.assertTrue(entity.getPosition(0.5f).equals(locked), "锁链插值偏离锁定位置");
        helper.assertTrue(new Vec3(entity.xOld, entity.yOld, entity.zOld).equals(locked), "实体渲染仍从旧坐标插值");
        helper.assertTrue(entity.getDeltaMovement().equals(Vec3.ZERO), "实体仍有移动速度");
    }
}
