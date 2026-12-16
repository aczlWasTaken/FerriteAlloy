package ferritealloy;

public interface IPlatformHooks {
    String computeBlockstateCacheFieldName();

    boolean isModLoaded(String modId);
}
