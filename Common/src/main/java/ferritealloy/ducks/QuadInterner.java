package ferritealloy.ducks;

import net.minecraft.client.resources.model.geometry.BakedQuad;

public interface QuadInterner {
    BakedQuad ferritealloy$internQuad(BakedQuad quad);
}
