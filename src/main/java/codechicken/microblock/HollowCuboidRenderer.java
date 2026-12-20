package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import codechicken.microblock.MicroMaterialRegistry.IMicroMaterial;

/** Draws one cuboid of a hollow cover for {@link HollowMicroblockClient#renderHollow}. */
public interface HollowCuboidRenderer {

    void render(Vector3 pos, IMicroMaterial material, int pass, Cuboid6 bounds, int sideMask);
}
