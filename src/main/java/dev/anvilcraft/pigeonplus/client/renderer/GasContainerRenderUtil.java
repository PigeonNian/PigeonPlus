package dev.anvilcraft.pigeonplus.client.renderer;

import dev.anvilcraft.pigeonplus.fluid.GasFluid;
import dev.dubhe.anvilcraft.client.renderer.FluidRenderLayers.Layer;

import java.util.ArrayList;
import java.util.List;

public final class GasContainerRenderUtil {
    private GasContainerRenderUtil() {
    }

    /** 同一容器内的多种气体共用液面以上的空间，浓度由各自的实际装量决定。 */
    public static List<Layer> mixGases(List<Layer> layers) {
        double surface = 0;
        List<Layer> mixed = null;
        for (int i = 0; i < layers.size(); i++) {
            Layer layer = layers.get(i);
            if (layer.resource().getFluid() instanceof GasFluid) {
                if (mixed == null) {
                    mixed = new ArrayList<>(layers);
                }
                mixed.set(i, new Layer(layer.resource(), layer.amount(), surface, 1, layer.opacity(), true));
            } else {
                surface = layer.top();
            }
        }
        return mixed == null ? layers : List.copyOf(mixed);
    }
}
