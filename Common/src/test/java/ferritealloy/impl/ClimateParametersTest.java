package ferritealloy.impl;

import net.minecraft.world.level.biome.Climate;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class ClimateParametersTest {
    @Test
    public void sharesEqualRanges() {
        Climate.Parameter first = ClimateParameters.intern(Climate.Parameter.span(-0.45F, 0.3F));
        Climate.Parameter second = ClimateParameters.intern(Climate.Parameter.span(-0.45F, 0.3F));
        assertNotSame(Climate.Parameter.span(-0.45F, 0.3F), Climate.Parameter.span(-0.45F, 0.3F));
        assertSame(first, second);
        assertNotSame(first, ClimateParameters.intern(Climate.Parameter.span(-0.45F, 0.31F)));
    }

    @Test
    public void internsArraysInPlaceKeepingValues() {
        Climate.Parameter shared = ClimateParameters.intern(Climate.Parameter.point(0.125F));
        Climate.Parameter[] array = {
                Climate.Parameter.point(0.125F), new Climate.Parameter(5, 5), Climate.Parameter.span(-1, 1)
        };
        Climate.Parameter[] copy = array.clone();
        ClimateParameters.internAll(array);
        assertSame(shared, array[0]);
        for (int i = 0; i < array.length; i++) {
            assertEquals(copy[i], array[i]);
        }
        assertSame(array[1], ClimateParameters.intern(new Climate.Parameter(5, 5)));
    }
}
