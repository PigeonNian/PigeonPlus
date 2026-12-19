package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.init.AddonSounds;
import dev.dubhe.anvilcraft.block.entity.ActiveSilencerBlockEntity;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 验证听者未加载喷口区块时，远场声音仍受声源附近的主动消音器控制。 */
@GameTestHolder(AnvilCraftPigeonPlus.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NozzleSilencerGameTest {
    @GameTest(template = "stasis")
    public static void changeFilter(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        var rumble = new NozzleSoundField.Pulse(pos.east(), false);
        var launch = new NozzleSoundField.Pulse(pos.east(), true);
        helper.assertTrue(!NozzleSoundField.isMuted(level, rumble), "放置消音器前应有轰鸣");
        level.setBlockAndUpdate(pos, ModBlocks.ACTIVE_SILENCER.getDefaultState());
        if (!(level.getBlockEntity(pos) instanceof ActiveSilencerBlockEntity silencer)) {
            helper.fail("主动消音器未生成");
            return;
        }
        var sound = AddonSounds.ENGINE_DISTANT.get().getLocation();
        silencer.addSound(sound);
        helper.assertTrue(NozzleSoundField.isMuted(level, rumble), "加入列表后应消除轰鸣");
        helper.assertTrue(!NozzleSoundField.isMuted(level, launch), "只消除轰鸣应保留起喷声");
        silencer.addSound(AddonSounds.ENGINE_DISTANT_LAUNCH.get().getLocation());
        helper.assertTrue(NozzleSoundField.isMuted(level, launch), "加入起喷声后应消除爆响");
        level.setBlockAndUpdate(pos.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        helper.assertTrue(!NozzleSoundField.isMuted(level, rumble), "红石供电应停用消音器");
        level.setBlockAndUpdate(pos.west(), Blocks.AIR.defaultBlockState());
        helper.assertTrue(NozzleSoundField.isMuted(level, rumble), "断电应重新消音");
        silencer.removeSound(sound);
        helper.assertTrue(!NozzleSoundField.isMuted(level, rumble), "移出列表后应恢复轰鸣");
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        helper.assertTrue(!NozzleSoundField.isMuted(level, launch), "拆除后应恢复起喷声");
        helper.succeed();
    }
}
