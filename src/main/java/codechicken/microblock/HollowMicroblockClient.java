package codechicken.microblock;

import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MovingObjectPosition;

import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Client side of {@link HollowMicroblock}; implemented by {@link HollowMicroblockClientTrait}. */
public interface HollowMicroblockClient extends HollowMicroblock, CommonMicroblockClient {

    @Override
    void recalcBounds();

    /** Draws the breaking overlay around the hole. */
    @SideOnly(Side.CLIENT)
    void drawBreaking(RenderBlocks renderBlocks);

    @Override
    void render(Vector3 pos, int pass);

    /**
     * Splits a cover into the cuboids around its hole and passes each to the renderer.
     * 
     * @param c        the outer bounds
     * @param sideMask outer faces to skip, one bit per side
     * @param face     true to skip the faces along the thickness of the cover, leaving the two flat ones
     * @param f        draws each cuboid
     */
    void renderHollow(Vector3 pos, int pass, Cuboid6 c, int sideMask, boolean face, HollowCuboidRenderer f);

    /**
     * Draws the selection outline of the cover and its hole.
     * 
     * @return true, to replace the default outline
     */
    boolean drawHighlight(MovingObjectPosition hit, EntityPlayer player, float frame);
}
