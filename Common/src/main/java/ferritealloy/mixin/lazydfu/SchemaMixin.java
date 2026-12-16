package ferritealloy.mixin.lazydfu;

import com.mojang.datafixers.schemas.Schema;
import com.mojang.datafixers.types.Type;
import ferritealloy.impl.LazyDataFixerTypes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(value = Schema.class, remap = false)
public abstract class SchemaMixin {
    @Shadow
    @Final
    @Mutable
    private Map<String, Type<?>> types;

    @Unique
    private volatile boolean ferritealloy$typesBuilt;

    @Shadow
    protected abstract Map<String, Type<?>> buildTypes();

    @Redirect(
            method = "<init>",
            at = @At(value = "INVOKE", target = "Lcom/mojang/datafixers/schemas/Schema;buildTypes()Ljava/util/Map;")
    )
    private Map<String, Type<?>> ferritealloy$deferTypes(Schema self) {
        LazyDataFixerTypes.deferred();
        return null;
    }

    @Inject(method = {"types", "getTypeRaw", "getType"}, at = @At("HEAD"))
    private void ferritealloy$buildTypesOnFirstUse(CallbackInfoReturnable<?> cir) {
        if (!this.ferritealloy$typesBuilt) {
            synchronized (this) {
                if (!this.ferritealloy$typesBuilt) {
                    this.types = this.buildTypes();
                    this.ferritealloy$typesBuilt = true;
                    LazyDataFixerTypes.built();
                }
            }
        }
    }
}
