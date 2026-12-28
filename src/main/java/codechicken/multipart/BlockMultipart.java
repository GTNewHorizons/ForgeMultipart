package codechicken.multipart;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import codechicken.lib.raytracer.ExtendedMOP;
import codechicken.lib.raytracer.RayTracer;
import codechicken.lib.render.TextureUtils;
import codechicken.lib.vec.Cuboid6;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Block class for all multiparts, should be internal use only. */
public class BlockMultipart extends Block {

    public BlockMultipart() {
        super(new Material(MapColor.stoneColor));
    }

    /** The multipart tile at these coordinates, or null if there is none or it is empty. */
    public static TileMultipart getTile(IBlockAccess world, int x, int y, int z) {
        net.minecraft.tileentity.TileEntity t = world.getTileEntity(x, y, z);
        if (t instanceof TileMultipart && !((TileMultipart) t).jPartList().isEmpty()) {
            return (TileMultipart) t;
        }
        return null;
    }

    /** The client multipart tile at these coordinates, or null if there is none or it is empty. */
    public static TileMultipartClient getClientTile(IBlockAccess world, int x, int y, int z) {
        net.minecraft.tileentity.TileEntity t = world.getTileEntity(x, y, z);
        if (t instanceof TileMultipartClient && !((TileMultipart) t).jPartList().isEmpty()) {
            return (TileMultipartClient) t;
        }
        return null;
    }

    /**
     * Returns the index of the part struck by a multipart ray-trace hit, or -1 if the hit carries no part index.
     *
     * <p>
     * The index is the struck part's position in {@link TileMultipart#jPartList()} when the trace ran, as recorded by
     * {@link TileMultipart#rayTraceAll}. It goes stale if parts are added or removed after the trace. This method does
     * not check the hit's coordinates or look up a tile; callers should bounds-check the index against the tile they
     * retrieve.
     *
     * @param hit a hit from {@link TileMultipart#collisionRayTrace} or a block ray trace through a multipart block
     */
    public static int hitPartIndex(MovingObjectPosition hit) {
        if (hit instanceof ExtendedMOP && ((ExtendedMOP) hit).data instanceof PartHitData)
            return ((PartHitData) ((ExtendedMOP) hit).data).index;
        return -1;
    }

    /** The hit rebased onto the struck part's own data, as the part produced it. */
    private static ExtendedMOP partHit(MovingObjectPosition hit) {
        ExtendedMOP ehit = (ExtendedMOP) hit;
        PartHitData data = (PartHitData) ehit.data;
        return new ExtendedMOP(ehit, data.data, ehit.dist);
    }

    private static TMultiPart hitPart(TileMultipart tile, MovingObjectPosition hit) {
        return tile.jPartList().get(((PartHitData) ((ExtendedMOP) hit).data).index);
    }

    public static boolean drawHighlight(World world, EntityPlayer player, MovingObjectPosition hit, float frame) {
        TileMultipart tile = getTile(world, hit.blockX, hit.blockY, hit.blockZ);
        if (tile == null) {
            return false;
        }

        TMultiPart part = hitPart(tile, hit);
        if (part.drawHighlight(partHit(hit), player, frame)) {
            return true;
        }

        part.collisionRayTrace(RayTracer.getStartVec(player), RayTracer.getEndVec(player));
        return false;
    }

    @Override
    public boolean hasTileEntity(int meta) {
        return true;
    }

    @Override
    public boolean isBlockSolid(IBlockAccess world, int x, int y, int z, int side) {
        TileMultipart tile = getTile(world, x, y, z);
        return tile != null && tile.isSolid(side);
    }

    @Override
    public boolean isSideSolid(IBlockAccess world, int x, int y, int z, ForgeDirection side) {
        return isBlockSolid(world, x, y, z, side.ordinal());
    }

    @Override
    public boolean canPlaceTorchOnTop(World world, int x, int y, int z) {
        TileMultipart tile = getTile(world, x, y, z);
        return tile != null && tile.canPlaceTorchOnTop();
    }

    @Override
    public void onNeighborBlockChange(World world, int x, int y, int z, Block block) {
        TileMultipart tile = getTile(world, x, y, z);
        if (tile != null) {
            tile.onNeighborBlockChange();
        }
    }

    @Override
    public ExtendedMOP collisionRayTrace(World world, int x, int y, int z, Vec3 start, Vec3 end) {
        TileMultipart tile = getTile(world, x, y, z);
        return tile == null ? null : tile.collisionRayTrace(start, end);
    }

    public Iterable<ExtendedMOP> rayTraceAll(World world, int x, int y, int z, Vec3 start, Vec3 end) {
        TileMultipart tile = getTile(world, x, y, z);
        return tile == null ? java.util.Collections.<ExtendedMOP>emptyList() : tile.rayTraceAll(start, end);
    }

    @Override
    public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z) {
        MovingObjectPosition hit = RayTracer.retraceBlock(world, player, x, y, z);
        TileMultipart tile = getTile(world, x, y, z);

        if (hit == null || tile == null) {
            dropAndDestroy(world, x, y, z);
            return true;
        }

        int index = hitPartIndex(hit);
        ExtendedMOP reduced = partHit(hit);
        if (world.isRemote) {
            tile.jPartList().get(index).addDestroyEffects(reduced, Minecraft.getMinecraft().effectRenderer);
            return true;
        }

        tile.harvestPart(index, reduced, player);
        return world.getTileEntity(x, y, z) == null;
    }

    public void dropAndDestroy(World world, int x, int y, int z) {
        TileMultipart tile = getTile(world, x, y, z);
        if (tile != null && !world.isRemote) {
            tile.dropItems(getDrops(world, x, y, z, 0, 0));
        }

        world.setBlockToAir(x, y, z);
    }

    @Override
    public int quantityDropped(int meta, int fortune, Random random) {
        return 0;
    }

    @Override
    public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int meta, int fortune) {
        ArrayList<ItemStack> ai = new ArrayList<>();
        if (world.isRemote) {
            return ai;
        }

        TileMultipart tile = getTile(world, x, y, z);
        if (tile != null) {
            for (TMultiPart part : tile.jPartList()) {
                for (ItemStack item : part.getDrops()) {
                    ai.add(item);
                }
            }
        }

        return ai;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void addCollisionBoxesToList(World world, int x, int y, int z, AxisAlignedBB ebb, List list$,
            Entity entity) {
        List<AxisAlignedBB> list = list$;
        TileMultipart tile = getTile(world, x, y, z);
        if (tile != null) {
            for (TMultiPart part : tile.jPartList()) {
                for (Cuboid6 c : part.getCollisionBoxes()) {
                    AxisAlignedBB aabb = c.toAABB().offset(x, y, z);
                    if (aabb.intersectsWith(ebb)) {
                        list.add(aabb);
                    }
                }
            }
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean addHitEffects(World world, MovingObjectPosition hit, EffectRenderer effectRenderer) {
        TileMultipartClient tile = getClientTile(world, hit.blockX, hit.blockY, hit.blockZ);
        if (tile != null) {
            // The mixin transformer turns TileMultipartClient into an interface at runtime, so retain the cast in
            // bytecode even though the Java source model extends TileMultipart.
            TileMultipart parts = TileMultipart.class.cast(tile);
            int index = hitPartIndex(hit);
            // The block may have become a multipart, or lost parts, since the client traced this hit.
            if (index >= 0 && index < parts.jPartList().size()) {
                parts.jPartList().get(index).addHitEffects(partHit(hit), effectRenderer);
            }
        }

        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean addDestroyEffects(World world, int x, int y, int z, int s, EffectRenderer effectRenderer) {
        return true;
    }

    @Override
    public boolean renderAsNormalBlock() {
        return false;
    }

    @Override
    public boolean isOpaqueCube() {
        return false;
    }

    @Override
    public int getRenderType() {
        return TileMultipart.getRenderID();
    }

    @Override
    public boolean isAir(IBlockAccess world, int x, int y, int z) {
        TileMultipart tile = getTile(world, x, y, z);
        return tile == null || tile.jPartList().isEmpty();
    }

    @Override
    public boolean isReplaceable(IBlockAccess world, int x, int y, int z) {
        return isAir(world, x, y, z);
    }

    @Override
    public int getRenderBlockPass() {
        return 1;
    }

    @Override
    public boolean canRenderInPass(int pass) {
        return true;
    }

    @Override
    public ItemStack getPickBlock(MovingObjectPosition hit, World world, int x, int y, int z) {
        TileMultipart tile = getTile(world, x, y, z);
        if (tile != null) {
            if (!(hit instanceof ExtendedMOP)) {
                return null;
            }
            return hitPart(tile, hit).pickItem(partHit(hit));
        }
        return null;
    }

    @Override
    public float getPlayerRelativeBlockHardness(EntityPlayer player, World world, int x, int y, int z) {
        MovingObjectPosition hit = RayTracer.retraceBlock(world, player, x, y, z);
        TileMultipart tile = getTile(world, x, y, z);
        if (hit != null && tile != null) {
            return hitPart(tile, hit).getStrength(partHit(hit), player) / 30f;
        }

        return 1 / 100f;
    }

    /** Kludge to set PROTECTED blockIcon to a blank icon. */
    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        net.minecraft.util.IIcon icon = TextureUtils.getBlankIcon(16, register);
        setBlockTextureName(icon.getIconName());
        super.registerBlockIcons(register);
    }

    @Override
    public int getLightValue(IBlockAccess world, int x, int y, int z) {
        TileMultipart tile = getTile(world, x, y, z);
        return tile == null ? 0 : tile.getLightValue();
    }

    @Override
    public void randomDisplayTick(World world, int x, int y, int z, Random random) {
        TileMultipartClient tile = getClientTile(world, x, y, z);
        if (tile != null) {
            TileMultipart.class.cast(tile).randomDisplayTick(random);
        }
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
            float hitY, float hitZ) {
        MovingObjectPosition hit = RayTracer.retraceBlock(world, player, x, y, z);
        if (hit == null) {
            return false;
        }

        TileMultipart tile = getTile(world, x, y, z);
        if (tile == null) {
            return false;
        }

        return hitPart(tile, hit).activate(player, partHit(hit), player.getHeldItem());
    }

    @Override
    public void onBlockClicked(World world, int x, int y, int z, EntityPlayer player) {
        MovingObjectPosition hit = RayTracer.retraceBlock(world, player, x, y, z);
        if (hit == null) {
            return;
        }

        TileMultipart tile = getTile(world, x, y, z);
        if (tile == null) {
            return;
        }

        hitPart(tile, hit).click(player, partHit(hit), player.getHeldItem());
    }

    @Override
    public int isProvidingStrongPower(IBlockAccess world, int x, int y, int z, int side) {
        TileMultipart tile = getTile(world, x, y, z);
        return tile == null ? 0 : tile.strongPowerLevel(side ^ 1);
    }

    @Override
    public int isProvidingWeakPower(IBlockAccess world, int x, int y, int z, int side) {
        TileMultipart tile = getTile(world, x, y, z);
        return tile == null ? 0 : tile.weakPowerLevel(side ^ 1);
    }

    @Override
    public boolean canConnectRedstone(IBlockAccess world, int x, int y, int z, int side) {
        TileMultipart tile = getTile(world, x, y, z);
        return tile != null && tile.canConnectRedstone(side);
    }

    @Override
    public void onEntityCollidedWithBlock(World world, int x, int y, int z, Entity entity) {
        TileMultipart tile = getTile(world, x, y, z);
        if (tile != null) {
            tile.onEntityCollision(entity);
        }
    }

    @Override
    public void onNeighborChange(IBlockAccess world, int x, int y, int z, int tileX, int tileY, int tileZ) {
        TileMultipart tile = getTile(world, x, y, z);
        if (tile != null) {
            tile.onNeighborTileChange(tileX, tileY, tileZ);
        }
    }

    @Override
    public float getExplosionResistance(Entity entity, World world, int x, int y, int z, double explosionX,
            double explosionY, double explosionZ) {
        TileMultipart tile = getTile(world, x, y, z);
        return tile == null ? 0 : tile.getExplosionResistance(entity);
    }

    @Override
    public boolean getWeakChanges(IBlockAccess world, int x, int y, int z) {
        TileMultipart tile = getTile(world, x, y, z);
        return tile != null && tile.getWeakChanges();
    }

    @Override
    public boolean canProvidePower() {
        return true;
    }
}
