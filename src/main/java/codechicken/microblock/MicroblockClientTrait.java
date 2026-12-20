package codechicken.microblock;

import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.util.IIcon;
import net.minecraft.util.MovingObjectPosition;

import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import codechicken.multipart.IconHitEffects;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Java mixin trait behind {@link MicroblockClient}. Registered by name; never load this class directly. */
public abstract class MicroblockClientTrait extends Microblock implements MicroblockClient {

    public MicroblockClientTrait() {
        super(0);
    }

    @Override
    public IIcon getBrokenIcon(int side) {
        return MicroblockTraitLogic.getBrokenIcon(this, side);
    }

    // TIconHitEffects is an interface, so these must be declared here or TMultiPart's empty versions win.
    @Override
    @SideOnly(Side.CLIENT)
    public void addHitEffects(MovingObjectPosition hit, EffectRenderer effectRenderer) {
        IconHitEffects.addHitEffects(this, hit, effectRenderer);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addDestroyEffects(EffectRenderer effectRenderer) {
        IconHitEffects.addDestroyEffects(this, effectRenderer);
    }

    @Override
    public boolean renderStatic(Vector3 pos, int pass) {
        return MicroblockTraitLogic.renderStatic(this, pos, pass);
    }

    @Override
    public Cuboid6 getRenderBounds() {
        return MicroblockTraitLogic.getRenderBounds(this);
    }
}
