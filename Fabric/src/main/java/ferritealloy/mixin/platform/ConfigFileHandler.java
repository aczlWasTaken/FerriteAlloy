package ferritealloy.mixin.platform;

import ferritealloy.mixin.config.ConfigFileIO;
import ferritealloy.mixin.config.FerriteCoreCompat;
import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.IPlatformConfigHooks;
import ferritealloy.util.Constants;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.CustomValue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public class ConfigFileHandler implements IPlatformConfigHooks {
    private static final Logger LOGGER = LoggerFactory.getLogger(ConfigFileHandler.class);

    @Override
    public void readAndUpdateConfig(List<FerriteConfig.Option> options) throws IOException {
        ConfigFileIO.load(configFile(), options);
    }

    @Override
    public Path configFile() {
        return FabricLoader.getInstance().getConfigDir().resolve(Constants.MODID + ".mixin.properties");
    }

    @Override
    public void collectDisabledOverrides(OverrideCallback disableOption) {
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            String modId = mod.getMetadata().getId();
            for (String key : Constants.ALL_DISABLED_OVERRIDES_KEYS) {
                if (FerriteCoreCompat.ignoresOverrideKey(key, modId)) {
                    continue;
                }
                CustomValue customValue = mod.getMetadata().getCustomValues().get(key);
                if (customValue == null) {
                    continue;
                }
                if (customValue.getType() != CustomValue.CvType.ARRAY) {
                    LOGGER.warn("Mod {} sets {} to a {}, not a list of option names; ignoring it",
                            modId, key, customValue.getType());
                    continue;
                }
                for (CustomValue disabledOptionValue : customValue.getAsArray()) {
                    if (disabledOptionValue.getType() != CustomValue.CvType.STRING) {
                        LOGGER.warn("Mod {} lists a {} in {}, not an option name; ignoring it",
                                modId, disabledOptionValue.getType(), key);
                        continue;
                    }
                    disableOption.addOverride(disabledOptionValue.getAsString(), modId);
                }
            }
        }
        if (FabricLoader.getInstance().isModLoaded(FerriteCoreCompat.FERRITECORE_ID)) {
            LOGGER.warn(FerriteCoreCompat.WARNING);
        }
    }
}
