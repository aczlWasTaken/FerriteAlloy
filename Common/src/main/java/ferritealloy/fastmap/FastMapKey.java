package ferritealloy.fastmap;

public interface FastMapKey {
    int replaceIn(int mapIndex, int valueIndex);

    int toPartialMapIndex(int valueIndex);

    int getFactorToNext();

    int getIndexIn(int mapIndex);
}
