package ferritealloy.mixin.sharedstrings;

import ferritealloy.impl.SharedStrings;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Identifier.class)
public class IdentifierMixin {
    @ModifyArg(
            method = {"createUntrusted", "tryBuild", "tryBySeparator"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/resources/Identifier;<init>(Ljava/lang/String;Ljava/lang/String;)V"
            ),
            index = 0
    )
    private static String ferritealloy$shareNamespace(String namespace) {
        return SharedStrings.namespace(namespace);
    }
}
