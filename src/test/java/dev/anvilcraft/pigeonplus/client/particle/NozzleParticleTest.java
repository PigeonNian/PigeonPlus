package dev.anvilcraft.pigeonplus.client.particle;

import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;

final class NozzleParticleTest {
    public static void main(String[] args) {
        var camera = new CameraRenderState();
        var groups = new ParticlesRenderState();
        var particles = new QuadParticleRenderState();
        for (boolean improved : new boolean[] {false, true, false}) {
            var scene = new SubmitNodeStorage();
            scene.setUseImprovedTransparency(improved);
            particles.add(NozzleParticleGroup.LAYER, 0, 0, -2, 0, 0, 0, 1, 1, 0, 1, 0, 1, 0x80FFFFFF, 0);
            var frame = new NozzleParticleGroup.Frame(particles);
            groups.add(frame);
            assert NozzleParticleGroup.hasVisibleParticles(groups) : "没有喷焰的残留粒子也需要场景深度";
            groups.submit(scene, camera);
            assert scene.order(0).oitTranslucent.isEmpty() : "喷管粒子参与了场景深度合成";
            var deferred = frame.takeDeferred();
            if (improved) {
                assert deferred != null && !deferred.order(0).afterTerrain.isEmpty() : "独立批次遗漏粒子";
                assert deferred.order(0).oitTranslucent.isEmpty() : "独立批次仍在写入透明深度";
            } else {
                assert deferred == null && !scene.order(0).afterTerrain.isEmpty() : "普通模式应沿用原版粒子阶段";
            }
            assert frame.takeDeferred() == null : "同一批粒子不能重复绘制";
            groups.reset();
            assert particles.isEmpty() && !NozzleParticleGroup.hasVisibleParticles(groups) : "粒子跨帧残留";
        }
        var pipeline = NozzleParticleGroup.LAYER.pipelineProvider().apply(null);
        assert pipeline != null;
        assert new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false).equals(pipeline.getDepthStencilState())
            : "蒸汽应受场景遮挡但不能写入深度";
        var color = pipeline.getColorTargetStates().getFirst();
        assert color != null && color.blendFunction().isPresent() : "蒸汽应与背景混合";
    }
}
