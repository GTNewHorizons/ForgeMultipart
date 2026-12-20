package codechicken.microblock;

import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.util.IIcon;
import net.minecraft.util.MovingObjectPosition;

import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import codechicken.multipart.TIconHitEffects;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Client behaviour shared by every microblock; implemented by {@link MicroblockClientTrait}. */
public interface MicroblockClient extends TIconHitEffects, IMicroMaterialRender {

    @Override
    IIcon getBrokenIcon(int side);

    @Override
    @SideOnly(Side.CLIENT)
    void addHitEffects(MovingObjectPosition hit, EffectRenderer effectRenderer);

    @Override
    @SideOnly(Side.CLIENT)
    void addDestroyEffects(EffectRenderer effectRenderer);

    boolean renderStatic(Vector3 pos, int pass);

    void render(Vector3 pos, int pass);

    @Override
    Cuboid6 getRenderBounds();
}
