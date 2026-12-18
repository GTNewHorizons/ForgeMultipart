package codechicken.multipart;

import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.world.IBlockAccess;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public interface ISBRHPart {

    @SideOnly(Side.CLIENT)
    boolean renderWorldBlock(IBlockAccess world, int x, int y, int z, RenderBlocks renderer);
}
