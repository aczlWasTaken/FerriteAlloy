package ferritealloy.impl;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class MixinTargetTracker<K> {
    private final Map<K, Set<String>> remaining = new HashMap<>();
    private final Set<K> done = new HashSet<>();

    public boolean transformed(K mixin, Collection<String> allTargets, String target) {
        if (done.contains(mixin)) {
            return false;
        }
        Set<String> left = remaining.get(mixin);
        if (left == null) {
            if (allTargets.isEmpty()) {
                return false;
            }
            left = new HashSet<>();
            for (String name : allTargets) {
                left.add(normalize(name));
            }
            remaining.put(mixin, left);
        }
        left.remove(normalize(target));
        if (left.isEmpty()) {
            remaining.remove(mixin);
            done.add(mixin);
            return true;
        }
        return false;
    }

    public int pending() {
        return remaining.size();
    }

    public int finished() {
        return done.size();
    }

    private static String normalize(String name) {
        return name.replace('/', '.');
    }
}
