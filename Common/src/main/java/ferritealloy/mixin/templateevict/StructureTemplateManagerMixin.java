package ferritealloy.mixin.templateevict;

import ferritealloy.impl.StructureTemplateEviction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.Optional;

@Mixin(StructureTemplateManager.class)
public abstract class StructureTemplateManagerMixin implements StructureTemplateEviction.Holder {
    @Shadow
    @Final
    private Map<Identifier, Optional<StructureTemplate>> structureRepository;

    @Unique
    private final StructureTemplateEviction<Identifier, StructureTemplate> ferritealloy$eviction =
            new StructureTemplateEviction<>();

    @Shadow
    public abstract Optional<StructureTemplate> get(Identifier id);

    @Inject(method = "get", at = @At("RETURN"))
    private void ferritealloy$markUsed(Identifier id, CallbackInfoReturnable<Optional<StructureTemplate>> cir) {
        Optional<StructureTemplate> result = cir.getReturnValue();
        if (result != null && result.isPresent()) {
            StructureTemplateEviction.markUsed(result.get());
        }
    }

    @ModifyArg(
            method = "getOrCreate",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),
            index = 1
    )
    private Object ferritealloy$pinCreated(Object value) {
        StructureTemplateEviction.pinCreated(value);
        return value;
    }

    @Inject(method = "tryLoad", at = @At("HEAD"), cancellable = true)
    private void ferritealloy$resurrect(Identifier id, CallbackInfoReturnable<Optional<StructureTemplate>> cir) {
        StructureTemplate template = ferritealloy$eviction.resurrect(id);
        if (template != null) {
            cir.setReturnValue(Optional.of(template));
        }
    }

    @Inject(method = "tryLoad", at = @At("RETURN"))
    private void ferritealloy$countLoad(Identifier id, CallbackInfoReturnable<Optional<StructureTemplate>> cir) {
        if (cir.getReturnValue().isPresent()) {
            StructureTemplateEviction.countLoad();
        }
    }

    @Inject(method = "remove", at = @At("TAIL"))
    private void ferritealloy$forget(Identifier id, CallbackInfo ci) {
        ferritealloy$eviction.forget(id);
    }

    @Inject(method = "onResourceManagerReload", at = @At("TAIL"))
    private void ferritealloy$clearEvicted(ResourceManager resourceManager, CallbackInfo ci) {
        ferritealloy$eviction.clear();
    }

    @Redirect(
            method = "save(Lnet/minecraft/resources/Identifier;)Z",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;")
    )
    private Object ferritealloy$getOrLoadForSave(Map<Object, Object> repository, Object id) {
        Object cached = repository.get(id);
        return cached != null ? cached : this.get((Identifier) id);
    }

    @Override
    public void ferritealloy$tickEviction(int now) {
        ferritealloy$eviction.tick(structureRepository, now);
    }

    @Override
    public StructureTemplateEviction.Snapshot ferritealloy$evictionSnapshot() {
        return ferritealloy$eviction.snapshot(structureRepository);
    }
}
