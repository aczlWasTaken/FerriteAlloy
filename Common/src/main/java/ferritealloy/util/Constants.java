package ferritealloy.util;

import ferritealloy.IPlatformHooks;

import java.util.List;

public class Constants {
    public static final String MODID = "ferritealloy";
    public static final IPlatformHooks PLATFORM_HOOKS;
    public static final String DISABLED_OVERRIDES_KEY = MODID + ":disabled_options";
    public static final String LEGACY_DISABLED_OVERRIDES_KEY = "ferritecore:disabled_options";
    public static final List<String> ALL_DISABLED_OVERRIDES_KEYS = List.of(
            DISABLED_OVERRIDES_KEY, LEGACY_DISABLED_OVERRIDES_KEY
    );

    static {
        try {
            Class<?> hooks = Class.forName("ferritealloy.PlatformHooks");
            PLATFORM_HOOKS = (IPlatformHooks) hooks.getConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
