package ferritealloy.ducks;

import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public interface BlockStateCacheAccess {
    VoxelShape getCollisionShape();

    void setCollisionShape(VoxelShape newShape);

    boolean[] getFaceSturdy();

    void setFaceSturdy(boolean[] newFaceSturdyArray);
}
