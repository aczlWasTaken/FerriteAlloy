package ferritealloy.mixin.bakedquad;

import com.google.common.collect.Interner;
import com.google.common.collect.Interners;
import ferritealloy.ducks.QuadInterner;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(targets = "net.minecraft.client.resources.model.ModelBakery$InternerImpl")
public class InternerImplMixin implements QuadInterner {
    @Unique
    private final Interner<BakedQuad> ferritealloy$quads = Interners.newStrongInterner();

    @Override
    public BakedQuad ferritealloy$internQuad(BakedQuad quad) {
        return ferritealloy$quads.intern(quad);
    }
}
