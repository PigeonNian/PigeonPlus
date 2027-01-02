package dev.anvilcraft.pigeonplus.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.joml.Vector3f;

final class NozzleOcclusionTest {
    public static void main(String[] args) {
        if (!NozzleOcclusionTest.class.desiredAssertionStatus()) {
            throw new IllegalStateException("回归检查需要启用 Java 断言");
        }
        for (Direction facing : Direction.values()) {
            verifyOcclusion(new BlockPos(-12, 30, 7), facing);
            var ignition = new NozzleOcclusion(facing, 3.6f);
            var narrow = Shapes.box(0.1875, 0.125, 0.25, 1, 1, 0.75);
            ignition.scan(BlockPos.ZERO, pos -> pos.equals(BlockPos.ZERO.relative(facing, 2)) ? narrow : Shapes.empty());
            verifyGrid(ignition);
        }
    }

    private static void verifyOcclusion(BlockPos outlet, Direction facing) {
        NozzleOcclusion jet = new NozzleOcclusion(facing, NozzleOcclusion.RUNNING_RADIUS);
        BlockPos first = outlet.relative(facing, 3);
        BlockPos second = outlet.relative(facing, 8);
        Direction side = facing.getAxis().isHorizontal() ? Direction.UP : Direction.WEST;
        Vec3 center = Vec3.atCenterOf(outlet.relative(facing, 5));
        AABB hidden = AABB.ofSize(center, 0.6, 0.6, 0.6);
        AABB exposed = AABB.ofSize(center.relative(side, 1), 0.6, 0.6, 0.6);
        AABB bounds = NozzleOcclusion.damageBounds(outlet, facing);
        assert bounds.intersects(hidden) && bounds.intersects(exposed) : facing;
        jet.scan(outlet, pos -> Shapes.empty());
        float full = jet.length();
        assert jet.mask().length == 0 && jet.reaches(outlet, hidden) : facing;
        assert !jet.reaches(outlet, new AABB(outlet.relative(facing.getOpposite()))) : facing;
        assert !jet.reaches(outlet, new AABB(outlet.relative(facing, (int) full - 1))) : facing;
        assert !jet.reaches(outlet, new AABB(outlet.relative(facing, 4).relative(side, 3))) : facing;

        jet.scan(outlet, pos -> pos.equals(first) ? Shapes.block() : Shapes.empty());
        verifyGrid(jet);
        assert jet.length() == full : facing;
        assert depth(jet, 0, 0) == 4 && !jet.reaches(outlet, hidden) : facing;
        assert depth(jet, 1, 0) == full && jet.reaches(outlet, exposed) : facing;
        assert jet.reaches(outlet, new AABB(first.relative(facing.getOpposite()))) : facing;
        assert !jet.reaches(outlet, new AABB(first)) : facing;
        assert !jet.reaches(outlet, AABB.ofSize(center, 1, 1, 1)) : facing;
        assert jet.reaches(outlet, AABB.ofSize(center.relative(side, 0.25), 0.6, 0.6, 0.6)) : facing;
        Direction across = facing.getAxis() == Direction.Axis.Z ? Direction.EAST : Direction.SOUTH;
        AABB corner = AABB.ofSize(center.relative(side, 2).relative(across, 2), 0.2, 0.2, 0.2);
        assert bounds.intersects(corner) && !jet.reaches(outlet, corner) : facing;

        float[] previous = jet.mask();
        float[] snapshot = previous.clone();
        jet.scan(outlet, pos -> pos.equals(second) || (!pos.equals(first) && pos.get(facing.getAxis()) == first.get(facing.getAxis()))
            ? Shapes.block() : Shapes.empty());
        assert java.util.Arrays.equals(previous, snapshot) : "后续扫描修改了已提交的遮挡图";
        assert depth(jet, 0, 0) == 9 && depth(jet, 1, 0) == 4 : facing;
        assert jet.length() == 9 && jet.reaches(outlet, hidden) && !jet.reaches(outlet, exposed) : facing;
        assert !jet.reaches(outlet, new AABB(second.relative(facing))) : facing;

        var slab = Shapes.box(0, 0, 0, 1, 0.5, 1);
        jet.scan(outlet, pos -> pos.equals(first) ? slab : pos.equals(second) ? Shapes.block() : Shapes.empty());
        verifyGrid(jet);
        if (facing.getAxis().isHorizontal()) {
            Vector3f up = new Vector3f(0, 0.25f, 0).rotate(facing.getRotation().conjugate());
            assert depth(jet, up.x, up.z) == 9 : facing;
            assert depth(jet, -up.x, -up.z) == 4 : facing;
            assert jet.reaches(outlet, AABB.ofSize(center.add(0, 0.25, 0), 0.5, 0.5, 0.5)) : facing;
            assert !jet.reaches(outlet, AABB.ofSize(center.add(0, -0.25, 0), 0.5, 0.5, 0.5)) : facing;
            var thin = Shapes.box(0, 0.5, 0, 1, 0.52, 1);
            jet.scan(outlet, pos -> pos.equals(first) ? thin : Shapes.empty());
            verifyGrid(jet);
            assert !jet.reaches(outlet, AABB.ofSize(center.add(0, 0.01, 0), 0.2, 0.01, 0.2)) : facing;
            assert jet.reaches(outlet, AABB.ofSize(center.add(0, 0.1, 0), 0.2, 0.05, 0.2)) : facing;
            var slit = Shapes.or(Shapes.box(0, 0, 0, 1, 0.5, 1), Shapes.box(0, 0.5625, 0, 1, 1, 1));
            jet.scan(outlet, pos -> pos.equals(first) ? slit : Shapes.empty());
            verifyGrid(jet);
            assert jet.reaches(outlet, hidden) : facing;
            assert !jet.reaches(outlet, AABB.ofSize(center.add(0, 0.25, 0), 0.2, 0.25, 0.2)) : facing;
            var fence = Shapes.box(0.375, 0, 0.375, 0.625, 1.5, 0.625);
            AABB low = AABB.ofSize(center.add(0, -2.1, 0), 0.1, 0.1, 0.1);
            assert jet.reaches(outlet, low) : facing;
            jet.scan(outlet, pos -> pos.equals(first.below(3)) ? fence : Shapes.empty());
            assert !jet.reaches(outlet, low) : facing;
        } else {
            assert depth(jet, 0, 0) == (facing == Direction.DOWN ? 4.5f : 4) : facing;
            assert !jet.reaches(outlet, hidden) : facing;
        }
        jet.scan(outlet, pos -> pos.get(facing.getAxis()) == first.get(facing.getAxis()) ? Shapes.block() : Shapes.empty());
        assert jet.length() == 4 && jet.mask().length == 0 : facing;
        assert !jet.reaches(outlet, hidden) && !jet.reaches(outlet, exposed) : facing;
        jet.scan(outlet, pos -> Shapes.empty());
        assert jet.length() == full && jet.mask().length == 0 && jet.reaches(outlet, hidden) : facing;
    }

    private static void verifyGrid(NozzleOcclusion jet) {
        float[] mask = jet.mask();
        assert mask.length > 0 : "应保留部分遮挡的截面";
        int width = (int) Math.sqrt(mask.length);
        int spanX = 1 << jet.xShift();
        int spanZ = 1 << jet.zShift();
        for (int z = 0; z < width; z++) {
            for (int x = 0; x < width; x++) {
                int first = (z - z % spanZ) * width + x - x % spanX;
                assert mask[z * width + x] == mask[first] : "合并遮挡格跨过了深度边界";
            }
        }
    }

    private static float depth(NozzleOcclusion jet, float x, float z) {
        float[] mask = jet.mask();
        int width = (int) Math.sqrt(mask.length);
        return mask[(width / 2 + Math.round(z * 16)) * width + width / 2 + Math.round(x * 16)];
    }
}
