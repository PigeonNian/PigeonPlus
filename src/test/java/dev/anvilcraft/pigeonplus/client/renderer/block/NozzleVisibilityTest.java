package dev.anvilcraft.pigeonplus.client.renderer.block;

import com.mojang.blaze3d.shaders.FogShape;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import static dev.anvilcraft.pigeonplus.client.renderer.block.NozzleExhaustBlockEntityRenderer.bounds;
import static dev.anvilcraft.pigeonplus.client.renderer.block.NozzleExhaustBlockEntityRenderer.withinFogRange;

final class NozzleVisibilityTest {

    public static void main(String[] args) {
        if (!NozzleVisibilityTest.class.desiredAssertionStatus()) {
            throw new IllegalStateException("回归检查需要启用 Java 断言");
        }
        BlockPos pos = new BlockPos(-12, 30, 7);
        for (Direction facing : Direction.values()) {
            AABB jet = bounds(pos, facing, 18, 1);
            Vec3 camera = Vec3.atCenterOf(pos).relative(facing, 24);
            for (FogShape shape : FogShape.values()) {
                assert withinFogRange(jet, camera, 10, shape) : facing;
                assert !withinFogRange(bounds(pos, facing, 4, 1), camera, 10, shape) : facing;
                assert withinFogRange(jet, jet.getCenter(), 1, shape) : facing;
                assert !withinFogRange(jet, camera.relative(facing, 10), 10, shape) : facing;
            }
        }
        AABB box = new AABB(8, 8, -1, 12, 12, 1);
        assert withinFogRange(box, Vec3.ZERO, 10, FogShape.CYLINDER);
        assert !withinFogRange(box, Vec3.ZERO, 10, FogShape.SPHERE);
        assert !withinFogRange(box, Vec3.ZERO, 8, FogShape.CYLINDER);

        Frustum frustum = new Frustum(new Matrix4f(), new Matrix4f().perspective((float) Math.PI / 2, 1, 0.05F, 128));
        frustum.prepare(0, 0, 0);
        BlockPos outside = new BlockPos(-20, 0, -8);
        assert !frustum.isVisible(bounds(outside, Direction.EAST, 3, 1));
        assert frustum.isVisible(bounds(outside, Direction.EAST, 16, 1));
        assert !frustum.isVisible(bounds(outside, Direction.WEST, 16, 1));
    }
}
