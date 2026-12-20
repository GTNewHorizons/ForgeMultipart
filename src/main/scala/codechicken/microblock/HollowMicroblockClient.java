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

    @SideOnly(Side.CLIENT)
    void drawBreaking(RenderBlocks renderBlocks);

    @Override
    void render(Vector3 pos, int pass);

    void renderHollow(Vector3 pos, int pass, Cuboid6 c, int sideMask, boolean face, HollowCuboidRenderer f);

    boolean drawHighlight(MovingObjectPosition hit, EntityPlayer player, float frame);
}
