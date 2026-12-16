package ferritealloy.mixin.platform;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.IPlatformConfigHooks;

import java.nio.file.Path;
import java.util.List;

public class ConfigFileHandler implements IPlatformConfigHooks {
    @Override
    public void readAndUpdateConfig(List<FerriteConfig.Option> options) {
        for (FerriteConfig.Option o : options) {
            o.set(name -> options.stream().filter(x -> x.getName().equals(name)).findFirst().orElseThrow()
                    .getDefaultValue());
        }
    }

    @Override
    public Path configFile() {
        return Path.of("build", "tmp", "ferritealloy.mixin.properties");
    }

    @Override
    public void collectDisabledOverrides(OverrideCallback disableOption) {
    }
}
