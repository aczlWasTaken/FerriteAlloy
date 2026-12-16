package ferritealloy.mixin.sharedstrings;

import com.ibm.icu.impl.locale.LSR;
import ferritealloy.impl.SharedStrings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = LSR.class, remap = false)
public class LocaleSubtagsMixin {
    private static final String CONSTRUCTOR =
            "Lcom/ibm/icu/impl/locale/LSR;<init>(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;I)V";

    @ModifyArg(method = "decodeInts", at = @At(value = "INVOKE", target = CONSTRUCTOR), index = 1)
    private static String ferritealloy$shareScript(String script) {
        return SharedStrings.localeCode(script);
    }

    @ModifyArg(method = "decodeInts", at = @At(value = "INVOKE", target = CONSTRUCTOR), index = 2)
    private static String ferritealloy$shareRegion(String region) {
        return SharedStrings.localeCode(region);
    }
}
