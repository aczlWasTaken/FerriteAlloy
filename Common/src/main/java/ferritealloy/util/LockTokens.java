package ferritealloy.util;

import ferritealloy.ducks.SmallThreadDetectable;
import net.minecraft.util.ThreadingDetector;

public final class LockTokens {
    public static final class Token extends ThreadingDetector {
        private final Thread owner;

        private Token(Thread owner) {
            super("FerriteAlloy lock token");
            this.owner = owner;
        }
    }

    public static final Token CRASHING = new Token(null);
    private static final ThreadLocal<Token> CURRENT = ThreadLocal.withInitial(() -> new Token(Thread.currentThread()));

    private LockTokens() {}

    public static Token lockedByCurrentThread() {
        return CURRENT.get();
    }

    public static byte state(ThreadingDetector token) {
        if (token == null) return SmallThreadDetectable.UNLOCKED;
        if (token == CRASHING) return SmallThreadDetectable.CRASHING;
        return SmallThreadDetectable.LOCKED;
    }

    public static Thread owner(ThreadingDetector token) {
        return token instanceof Token t ? t.owner : null;
    }
}
