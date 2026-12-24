package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import codechicken.microblock.MicroMaterialRegistry.IMicroMaterial;

/** Draws one cuboid of a hollow cover for {@link HollowMicroblockClient#renderHollow}. */
public interface HollowCuboidRenderer {

    /**
     * @param pos      position of the block, or null for the breaking overlay
     * @param pass     render pass, -1 for inventory rendering
     * @param sideMask faces to skip, one bit per side
     */
    void render(Vector3 pos, IMicroMaterial material, int pass, Cuboid6 bounds, int sideMask);
}
