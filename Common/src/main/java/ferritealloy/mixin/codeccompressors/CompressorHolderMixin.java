package ferritealloy.mixin.codeccompressors;

import com.mojang.serialization.CompressorHolder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.KeyCompressor;
import ferritealloy.impl.LazyCompressors;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Map;

@Mixin(value = CompressorHolder.class, remap = false)
public abstract class CompressorHolderMixin {
    @Shadow
    @Final
    @Mutable
    private Map<DynamicOps<?>, KeyCompressor<?>> compressors;

    @Redirect(
            method = "<init>",
            at = @At(value = "NEW", target = "()Lit/unimi/dsi/fastutil/objects/Object2ObjectArrayMap;")
    )
    private Object2ObjectArrayMap<?, ?> ferritealloy$noMapYet() {
        return LazyCompressors.PLACEHOLDER;
    }

    @Overwrite
    @SuppressWarnings("unchecked")
    public <T> KeyCompressor<T> compressor(DynamicOps<T> ops) {
        Map<DynamicOps<?>, KeyCompressor<?>> map;
        synchronized (this) {
            map = this.compressors;
            if (map == (Object) LazyCompressors.PLACEHOLDER) {
                map = new Object2ObjectArrayMap<>();
                this.compressors = map;
            }
        }
        return (KeyCompressor<T>) map.computeIfAbsent(ops, o -> new KeyCompressor<>(ops, ((CompressorHolder) (Object) this).keys(ops)));
    }
}
