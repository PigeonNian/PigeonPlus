package dev.anvilcraft.pigeonplus.client.renderer;

import org.joml.Matrix4f;
import org.joml.Vector4f;

/** 汇总本帧所有喷流在屏幕上的范围，供深度裁剪和热折射共用。 */
final class NozzleSceneRegion {
    private final Matrix4f clip = new Matrix4f();
    private final Vector4f point = new Vector4f();
    private float left;
    private float bottom;
    private float right;
    private float top;

    void reset() {
        left = bottom = 1;
        right = top = -1;
    }

    void include(Matrix4f viewProjection, Matrix4f pose, float radius, float length) {
        if (left <= -1 && bottom <= -1 && right >= 1 && top >= 1) {
            return;
        }
        viewProjection.mul(pose, clip);
        for (int i = 0; i < 8; i++) {
            point.set((i & 1) == 0 ? -radius : radius, (i & 2) == 0 ? 0 : length,
                (i & 4) == 0 ? -radius : radius, 1).mul(clip);
            // 体积穿过视点时，透视除法后的角点无法包住全部可见面。
            if (point.w <= 0) {
                left = bottom = -1;
                right = top = 1;
                return;
            }
            float x = point.x / point.w;
            float y = point.y / point.w;
            left = Math.min(left, x);
            bottom = Math.min(bottom, y);
            right = Math.max(right, x);
            top = Math.max(top, y);
        }
    }

    Rect pixels(int width, int height) {
        // 热折射在两个方向上最多偏移画面高度的 0.4%，再留出线性插值和投影舍入的边界。
        int border = (int) Math.ceil(0.004 * height) + 2;
        int x = (int) Math.floor((Math.max(-1, left) + 1) * 0.5 * width);
        int y = (int) Math.floor((Math.max(-1, bottom) + 1) * 0.5 * height);
        int endX = (int) Math.ceil((Math.min(1, right) + 1) * 0.5 * width);
        int endY = (int) Math.ceil((Math.min(1, top) + 1) * 0.5 * height);
        x = Math.max(0, x - border);
        y = Math.max(0, y - border);
        return new Rect(x, y, Math.min(width, endX + border) - x, Math.min(height, endY + border) - y);
    }

    record Rect(int x, int y, int width, int height) {
    }
}
