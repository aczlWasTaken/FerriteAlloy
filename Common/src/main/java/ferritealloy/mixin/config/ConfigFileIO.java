package ferritealloy.mixin.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Predicate;

public final class ConfigFileIO {
    private static final Logger LOGGER = LoggerFactory.getLogger(ConfigFileIO.class);

    private ConfigFileIO() {}

    public static void load(Path file, List<FerriteConfig.Option> options) throws IOException {
        Map<String, Boolean> saved = read(file);
        Map<String, Boolean> actual = new HashMap<>();
        for (FerriteConfig.Option option : options) {
            option.set(name -> saved.getOrDefault(name, option.getDefaultValue()));
            actual.put(option.getName(), option.isEnabled());
        }
        try {
            write(file, options, actual::get);
        } catch (IOException e) {
            LOGGER.warn("Could not update {}, using the values read from it", file, e);
        }
    }

    public static Map<String, Boolean> read(Path file) throws IOException {
        Map<String, Boolean> values = new HashMap<>();
        if (!Files.exists(file)) {
            return values;
        }
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            properties.load(in);
        }
        for (String key : properties.stringPropertyNames()) {
            String value = properties.getProperty(key).trim();
            if (value.equalsIgnoreCase("true")) {
                values.put(key, true);
            } else if (value.equalsIgnoreCase("false")) {
                values.put(key, false);
            }
        }
        return values;
    }

    public static List<String> lines(List<FerriteConfig.Option> options, Predicate<String> isEnabled) {
        List<String> lines = new ArrayList<>();
        for (FerriteConfig.Option option : options) {
            lines.add("# " + option.getComment());
            lines.add(option.getName() + " = " + isEnabled.test(option.getName()));
        }
        return lines;
    }

    public static void write(Path file, List<FerriteConfig.Option> options, Predicate<String> isEnabled)
            throws IOException {
        List<String> lines = lines(options, isEnabled);
        if (Files.exists(file) && Files.readAllLines(file, StandardCharsets.ISO_8859_1).equals(lines)) {
            return;
        }
        Path dir = file.toAbsolutePath().getParent();
        if (dir != null && !Files.isDirectory(dir)) {
            Files.createDirectories(dir);
        }
        Files.write(file, lines);
    }
}
