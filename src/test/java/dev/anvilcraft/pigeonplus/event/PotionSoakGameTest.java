package dev.anvilcraft.pigeonplus.event;

import com.mojang.authlib.GameProfile;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.fluid.PotionFluidUtil;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.dubhe.anvilcraft.api.event.LargeCauldronEvent;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@GameTestHolder(AnvilCraftPigeonPlus.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PotionSoakGameTest {
    @GameTest(template = "stasis")
    public static void cauldronWindows(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 3, 2));
        var block = ModBlocks.LARGE_CAULDRON.get();
        var state = block.getStateDefinition().getPossibleStates().stream().filter(block::isMainPart).findFirst().orElseThrow();
        level.setBlockAndUpdate(pos, state);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        if (!(level.getBlockEntity(pos) instanceof LargeCauldronBlockEntity pot)) {
            helper.fail("大锅主方块缺失");
            return;
        }
        var fluids = pot.getFluids();
        var potion = PotionFluidUtil.withContents(
            new FluidStack(AddonFluids.POTION.get(), 1000), new PotionContents(Potions.NIGHT_VISION));
        fluids.setFluids(new ArrayList<>(List.of(potion)));
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "example"));
        var floor = pos.getCenter().add(0, -1, 0);
        // 玻璃外表面相对锅体外缘内缩两像素，贴窗时玩家仍与窗户所在的方块重叠。
        double distance = 1.5 - 2 / 16d + player.getBbWidth() / 2;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var window = pos.relative(side);
            player.setPos(floor.relative(side, distance));
            helper.assertTrue(player.getBoundingBox().intersects(new AABB(window)), "玩家应与窗户所在方块重叠");
            PotionSoakEffectListener.onCauldronInside(new LargeCauldronEvent.EntityInside(
                level, window, level.getBlockState(window), player));
            helper.assertTrue(!player.hasEffect(MobEffects.NIGHT_VISION) && fluids.getTotalAmount() == 1000,
                "贴在锅外的玻璃上不应获得药效或消耗药水：" + side);
        }
        // 同一刻进入锅内，验证外侧接触没有占用浸泡冷却。
        player.setPos(floor.add(0.9, 0, 0));
        var window = pos.east();
        PotionSoakEffectListener.onCauldronInside(new LargeCauldronEvent.EntityInside(
            level, window, level.getBlockState(window), player));
        helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION) && fluids.getTotalAmount() == 750,
            "进入玻璃内侧的药水后应获得夜视并消耗一瓶药水");
        helper.succeed();
    }
}
