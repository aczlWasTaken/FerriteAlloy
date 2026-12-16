package ferritealloy.impl;

import com.google.common.collect.Interner;
import com.google.common.collect.Interners;
import net.minecraft.world.level.biome.Climate;

import java.util.concurrent.atomic.LongAdder;

public final class ClimateParameters {
    private static final Interner<Climate.Parameter> INTERNER = Interners.newWeakInterner();
    private static final LongAdder CALLS = new LongAdder();

    private ClimateParameters() {}

    public static Climate.Parameter intern(Climate.Parameter parameter) {
        CALLS.increment();
        return INTERNER.intern(parameter);
    }

    public static void internAll(Climate.Parameter[] parameters) {
        for (int i = 0; i < parameters.length; i++) {
            parameters[i] = intern(parameters[i]);
        }
    }

    public static long calls() {
        return CALLS.sum();
    }
}
