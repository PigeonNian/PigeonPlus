package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Blocks;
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

    private static void checkPosition(GameTestHelper helper, Entity entity, Vec3 locked) {
        helper.assertTrue(entity.position().equals(locked), "实体偏离锁定位置");
        helper.assertTrue(entity.getPosition(0.5f).equals(locked), "锁链插值偏离锁定位置");
        helper.assertTrue(new Vec3(entity.xOld, entity.yOld, entity.zOld).equals(locked), "实体渲染仍从旧坐标插值");
        helper.assertTrue(entity.getDeltaMovement().equals(Vec3.ZERO), "实体仍有移动速度");
    }
}
