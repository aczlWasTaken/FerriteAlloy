package ferritealloy.mixin.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ConfigFileIOTest {
    private static final FerriteConfig.Option A = new FerriteConfig.Option("optionA", "First option", true);
    private static final FerriteConfig.Option B = new FerriteConfig.Option("optionB", "Second option", false);

    @Test
    void missingFileReadsAsEmpty(@TempDir Path dir) throws IOException {
        assertTrue(ConfigFileIO.read(dir.resolve("none.properties")).isEmpty());
    }

    @Test
    void writesACommentAndAValuePerOptionAndReadsThemBack(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("sub").resolve("ferritealloy.mixin.properties");
        ConfigFileIO.write(file, List.of(A, B), name -> name.equals("optionB"));
        assertEquals(List.of("# First option", "optionA = false", "# Second option", "optionB = true"),
                Files.readAllLines(file));
        assertEquals(Map.of("optionA", false, "optionB", true), ConfigFileIO.read(file));
    }

    @Test
    void readsHandEditedValues(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("ferritealloy.mixin.properties");
        Files.write(file, List.of("# comment", "optionA=true  ", "optionB = TRUE", "unknown = false"));
        assertEquals(Map.of("optionA", true, "optionB", true, "unknown", false), ConfigFileIO.read(file));
    }

    @Test
    void leavesOutValuesThatAreNotTrueOrFalse(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("ferritealloy.mixin.properties");
        Files.write(file, List.of("optionA = ture", "optionB =", "optionC = False "));
        assertEquals(Map.of("optionC", false), ConfigFileIO.read(file));
    }

    @Test
    void loadFillsInDefaultsAndUpdatesTheFile(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("ferritealloy.mixin.properties");
        ConfigFileIO.load(file, List.of(A, B));
        assertTrue(A.isEnabled());
        assertFalse(B.isEnabled());
        assertEquals(Map.of("optionA", true, "optionB", false), ConfigFileIO.read(file));
    }

    @Test
    void turningOffAnOptionInTheFileTurnsOffWhatNeedsIt(@TempDir Path dir) throws IOException {
        FerriteConfig.Option base = new FerriteConfig.Option("base", "", true);
        FerriteConfig.Option middle = new FerriteConfig.Option("middle", "", true, base);
        FerriteConfig.Option top = new FerriteConfig.Option("top", "", true, middle);
        Path file = dir.resolve("ferritealloy.mixin.properties");
        Files.write(file, List.of("base = false"));
        ConfigFileIO.load(file, List.of(base, middle, top));
        assertFalse(middle.isEnabled());
        assertFalse(top.isEnabled());
        assertEquals(Map.of("base", false, "middle", false, "top", false), ConfigFileIO.read(file));
    }

    @Test
    void readOnlyFilesDoNotStopTheGame(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("ferritealloy.mixin.properties");
        ConfigFileIO.write(file, List.of(A, B), name -> true);
        assertTrue(file.toFile().setReadOnly());
        try {
            ConfigFileIO.write(file, List.of(A, B), name -> true);
            FerriteConfig.Option added = new FerriteConfig.Option("added", "", true);
            ConfigFileIO.load(file, List.of(A, B, added));
            assertTrue(B.isEnabled());
            assertTrue(added.isEnabled());
        } finally {
            file.toFile().setWritable(true);
        }
    }
}
