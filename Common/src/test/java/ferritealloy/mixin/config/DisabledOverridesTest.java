package ferritealloy.mixin.config;

import ferritealloy.mixin.config.FerriteConfig.Option;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DisabledOverridesTest {
    @Test
    void turningOffAnOptionTurnsOffWhatNeedsIt() {
        Option base = new Option("base", "", true);
        Option dependent = new Option("dependent", "", true, base);
        Option second = new Option("second", "", true, dependent);
        Option alreadyOff = new Option("alreadyOff", "", false, base);
        Option unrelated = new Option("unrelated", "", true);
        List<Option> options = List.of(base, dependent, second, alreadyOff, unrelated);
        for (Option option : options) {
            option.set(name -> !name.equals("alreadyOff"));
        }
        Map<String, String> disabledByMod = new HashMap<>(Map.of("base", "somemod"));

        FerriteConfig.applyDisabledOverrides(options, Set.of("base"), disabledByMod);

        assertFalse(base.isEnabled());
        assertFalse(dependent.isEnabled());
        assertFalse(second.isEnabled(), "an option needing a turned-off dependent is turned off too");
        assertFalse(alreadyOff.isEnabled());
        assertTrue(unrelated.isEnabled());
        assertEquals(Map.of("base", "somemod", "dependent", "somemod", "second", "somemod"), disabledByMod);
    }

    @Test
    void keepsTheModThatTurnedAnOptionOffItself() {
        Option base = new Option("base", "", true);
        Option dependent = new Option("dependent", "", true, base);
        List<Option> options = List.of(base, dependent);
        for (Option option : options) {
            option.set(name -> true);
        }
        Map<String, String> disabledByMod = new HashMap<>(Map.of("base", "first", "dependent", "second"));

        FerriteConfig.applyDisabledOverrides(options, Set.of("base", "dependent"), disabledByMod);

        assertFalse(base.isEnabled());
        assertFalse(dependent.isEnabled());
        assertEquals(Map.of("base", "first", "dependent", "second"), disabledByMod);
    }
}
