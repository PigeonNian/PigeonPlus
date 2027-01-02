package dev.anvilcraft.pigeonplus.entity;

import net.minecraft.core.BlockPos;

import java.util.Comparator;
import java.util.List;

/** 位置次序会影响爆炸逐刻处理和随机数的分配。 */
final class ExplosionOrderTest {
    public static void main(String[] args) {
        if (!ExplosionOrderTest.class.desiredAssertionStatus()) {
            throw new IllegalStateException("回归检查需要启用 Java 断言");
        }
        int radius = LargeTntEntity.MELTING_RADIUS;
        BlockPos center = new BlockPos(-135, 65, 287);
        List<BlockPos> ignition = BlockPos.betweenClosedStream(
                center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))
            .filter(pos -> pos.distSqr(center) <= radius * radius)
            .map(BlockPos::immutable)
            .toList();
        assert ignition.size() == LargeTntExplosion.IGNITION_OFFSETS.size();
        var cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < ignition.size(); i++) {
            cursor.setWithOffset(center, LargeTntExplosion.IGNITION_OFFSETS.get(i));
            assert ignition.get(i).equals(cursor) : i;
        }

        List<BlockPos> expected = ignition.stream()
            .sorted(Comparator.comparingDouble((BlockPos pos) -> pos.distSqr(center))
                .thenComparingInt(BlockPos::getX)
                .thenComparingInt(BlockPos::getY)
                .thenComparingInt(BlockPos::getZ))
            .toList();
        assert expected.size() == LargeTntExplosion.OFFSETS.size();
        for (int i = 0; i < expected.size(); i++) {
            assert expected.get(i).equals(center.offset(LargeTntExplosion.OFFSETS.get(i))) : i;
        }
    }
}
