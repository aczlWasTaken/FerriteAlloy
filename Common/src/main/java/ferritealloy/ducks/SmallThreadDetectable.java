package ferritealloy.ducks;

import ferritealloy.util.LockTokens;
import net.minecraft.util.ThreadingDetector;

public interface SmallThreadDetectable {
    byte UNLOCKED = 0;
    byte LOCKED = 1;
    byte CRASHING = 2;

    ThreadingDetector ferritealloy$getLockToken();

    void ferritealloy$setLockToken(ThreadingDetector token);

    default byte ferritealloy$getState() {
        return LockTokens.state(ferritealloy$getLockToken());
    }

    default Thread ferritealloy$getOwner() {
        return LockTokens.owner(ferritealloy$getLockToken());
    }
}
