package ferritealloy.impl;

import com.google.common.collect.Interner;
import com.google.common.collect.Interners;
import ferritealloy.ducks.QuadInterner;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.joml.Vector3fc;

public final class LazyModelInterner implements ModelBaker.Interner, QuadInterner {
    private volatile ModelBaker.Interner delegate;

    public LazyModelInterner(ModelBaker.Interner loading) {
        this.delegate = loading;
    }

    @Override
    public Vector3fc vector(Vector3fc vector) {
        return delegate.vector(vector);
    }

    @Override
    public BakedQuad.MaterialInfo materialInfo(BakedQuad.MaterialInfo material) {
        return delegate.materialInfo(material);
    }

    @Override
    public BakedQuad ferritealloy$internQuad(BakedQuad quad) {
        return delegate instanceof QuadInterner quads ? quads.ferritealloy$internQuad(quad) : quad;
    }

    public void finishLoading() {
        delegate = new AfterLoading();
    }

    public boolean isLoading() {
        return !(delegate instanceof AfterLoading);
    }

    private static final class AfterLoading implements ModelBaker.Interner {
        private final Interner<Vector3fc> vectors = Interners.newStrongInterner();
        private final Interner<BakedQuad.MaterialInfo> materialInfos = Interners.newStrongInterner();

        @Override
        public Vector3fc vector(Vector3fc vector) {
            return vectors.intern(vector);
        }

        @Override
        public BakedQuad.MaterialInfo materialInfo(BakedQuad.MaterialInfo material) {
            return materialInfos.intern(material);
        }
    }
}
