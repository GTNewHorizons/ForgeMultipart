package codechicken.multipart;

import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.util.IIcon;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import codechicken.lib.raytracer.ExtendedMOP;
import codechicken.lib.render.EntityDigIconFX;
import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Static implementations of the functions a part would override on {@link TMultiPart} for standard Minecraft style hit
 * and break particles.
 * <p>
 * Java composition setup. A Java class implements {@link JIconHitEffects}, overrides the functions on
 * {@link TMultiPart}, and calls these statics with 'this' as the first parameter. {@link TIconHitEffects} does the same
 * through interface defaults.
 */
public final class IconHitEffects {

    private IconHitEffects() {}

    /** Adds the particles for hitting the part. The part must be bound to its tile. */
    @SideOnly(Side.CLIENT)
    public static void addHitEffects(JIconHitEffects part, MovingObjectPosition hit, EffectRenderer effectRenderer) {
        TileMultipart tile = ((TMultiPart) part).tile();
        World world = tile.getWorldObj();
        EntityDigIconFX.addBlockHitEffects(
                world,
                part.getBounds().copy().add(Vector3.fromTileEntity(tile)),
                hit.sideHit,
                part.getBreakingIcon(ExtendedMOP.getData(hit), hit.sideHit),
                part.getBreakingColour(
                        ExtendedMOP.getData(hit),
                        hit.sideHit,
                        world,
                        tile.xCoord,
                        tile.yCoord,
                        tile.zCoord),
                effectRenderer);
    }

    /** Adds the particles for breaking the part, spread over its bounds. */
    @SideOnly(Side.CLIENT)
    public static void addDestroyEffects(JIconHitEffects part, EffectRenderer effectRenderer) {
        addDestroyEffects(part, effectRenderer, true);
    }

    /** @param scaleDensity true to spread the particles over the part's bounds, false over the full block */
    @SideOnly(Side.CLIENT)
    public static void addDestroyEffects(JIconHitEffects part, EffectRenderer effectRenderer, boolean scaleDensity) {
        IIcon[] icons = new IIcon[6];
        for (int i = 0; i < 6; i++) {
            icons[i] = part.getBrokenIcon(i);
        }
        Cuboid6 bounds = scaleDensity ? part.getBounds().copy() : Cuboid6.full.copy();
        // The tile is read only here, after the icons and bounds, matching the reference evaluation order.
        TileMultipart tile = ((TMultiPart) part).tile();
        World world = tile.getWorldObj();
        int[] colours = new int[6];
        for (int i = 0; i < 6; i++) {
            colours[i] = part.getBrokenColour(i, world, tile.xCoord, tile.yCoord, tile.zCoord);
        }
        EntityDigIconFX.addBlockDestroyEffects(
                world,
                bounds.add(Vector3.fromTileEntity(tile)),
                icons,
                colours,
                effectRenderer);
    }
}
