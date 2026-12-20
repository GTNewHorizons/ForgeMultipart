package codechicken.microblock;

import java.util.List;

import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MovingObjectPosition;

import codechicken.lib.raytracer.IndexedCuboid6;
import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Java mixin trait behind {@link HollowMicroblockClient}. Registered by name; never load this class directly. */
public abstract class HollowMicroblockClientTrait extends CommonMicroblockClientTrait
        implements HollowMicroblockClient {

    public HollowMicroblockClientTrait() {
        HollowMicroblockClientLogic.initRenderMask(this);
    }

    // Narrowed by HollowMicroblock; HollowMicroblockTrait implements them in the composite.
    @Override
    public abstract List<Cuboid6> getCollisionBoxes();

    @Override
    public abstract List<IndexedCuboid6> getSubParts();

    @Override
    public void recalcBounds() {
        super.recalcBounds();
        HollowMicroblockClientLogic.updateRenderMask(this);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawBreaking(RenderBlocks renderBlocks) {
        HollowMicroblockClientLogic.drawBreaking(this, renderBlocks);
    }

    @Override
    public void render(Vector3 pos, int pass) {
        HollowMicroblockClientLogic.render(this, pos, pass);
    }

    @Override
    public void renderHollow(Vector3 pos, int pass, Cuboid6 c, int sideMask, boolean face, HollowCuboidRenderer f) {
        HollowMicroblockClientLogic.renderHollow(this, pos, pass, c, sideMask, face, f);
    }

    @Override
    public boolean drawHighlight(MovingObjectPosition hit, EntityPlayer player, float frame) {
        return HollowMicroblockClientLogic.drawHighlight(this, hit, player, frame);
    }
}
