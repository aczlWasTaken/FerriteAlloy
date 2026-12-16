package ferritealloy.ducks;

import ferritealloy.fastmap.FastMap;

public interface FastMapStateHolder<S> {
    void ferritealloy_setStateMap(FastMap<S> stateMap, int tableIndex);
}
