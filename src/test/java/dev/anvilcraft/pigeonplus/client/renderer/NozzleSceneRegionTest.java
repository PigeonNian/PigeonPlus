package dev.anvilcraft.pigeonplus.client.renderer;

import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class NozzleSceneRegionTest {
    public static void main(String[] args) {
        if (!NozzleSceneRegionTest.class.desiredAssertionStatus()) {
            throw new IllegalStateException("回归检查需要启用 Java 断言");
        }
        NozzleSceneRegion region = new NozzleSceneRegion();
        Matrix4f projection = new Matrix4f().perspective(1, 1.6f, 0.05f, 256).rotateZ(0.02f);
        int width = 1600;
        int height = 1000;
        for (Direction facing : Direction.values()) {
            region.reset();
            Matrix4f pose = new Matrix4f().translation(-12, -6, -68).rotate(facing.getRotation()).scale(1.5f);
            region.include(projection, pose, 1.5f, 16);
            var first = region.pixels(width, height);
            assert first.width() < width && first.height() < height : facing;
            // 用实际顶点的两次变换检查包围范围，包含折射的正负偏移。
            for (int i = 0; i < 8; i++) {
                Vector3f vertex = new Vector3f((i & 1) == 0 ? -1.5f : 1.5f,
                    (i & 2) == 0 ? 0 : 16, (i & 4) == 0 ? -1.5f : 1.5f);
                vertex.mulPosition(pose).mulProject(projection);
                float x = (vertex.x + 1) * width / 2;
                float y = (vertex.y + 1) * height / 2;
                assert first.x() <= x - 4 && first.x() + first.width() >= x + 4 : facing;
                assert first.y() <= y - 4 && first.y() + first.height() >= y + 4 : facing;
            }
            region.include(projection, new Matrix4f().translation(12, 0, -15), 2, 12);
            var both = region.pixels(width, height);
            assert both.x() <= first.x() && both.width() > first.width() : facing;
            assert both.x() + both.width() <= width && both.y() + both.height() <= height;
        }
        region.include(projection, new Matrix4f(), 1.5f, 16);
        assert region.pixels(width, height).equals(new NozzleSceneRegion.Rect(0, 0, width, height));
        region.reset();
        region.include(projection, new Matrix4f().translation(0, 0, -64), 1.5f, 16);
        var distant = region.pixels(width, height);
        assert distant.width() * distant.height() < width * height / 2;
    }
}
