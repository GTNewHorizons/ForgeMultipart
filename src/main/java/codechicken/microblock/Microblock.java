package codechicken.microblock;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.IBlockAccess;

import codechicken.lib.data.MCDataInput;
import codechicken.lib.data.MCDataOutput;
import codechicken.lib.raytracer.IndexedCuboid6;
import codechicken.lib.render.EntityDigIconFX;
import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.JCuboidPart;
import codechicken.multipart.TCuboidPart;
import codechicken.multipart.TMultiPart;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Base class of every microblock part. FMP generates the concrete classes; create them with
 * {@link MicroblockGenerator#create}.
 * <p>
 * The shape byte holds the size in eighths of a block in its high four bits, and the slot or axis in its low four.
 */
public abstract class Microblock extends TMultiPart implements TCuboidPart {

    private int material;
    private byte shape;

    /** @param material numeric ID in the active material map */
    public Microblock(int material) {
        this.material = material;
    }

    /** The numeric material ID. It is valid for this run only; save the material name instead. */
    public int material() {
        return material;
    }

    /** Sets the material ID. The part keeps the traits its original material added. */
    public void material_$eq(int value) {
        material = value;
    }

    /** The complete shape byte: size in the high four bits, slot or axis in the low four. */
    public byte shape() {
        return shape;
    }

    /** Sets the complete shape byte without notifying anything. */
    public void shape_$eq(byte value) {
        shape = value;
    }

    @Override
    public Iterable<IndexedCuboid6> getSubParts() {
        return JCuboidPart.subParts(this);
    }

    @Override
    public Iterable<Cuboid6> getCollisionBoxes() {
        return JCuboidPart.collisionBoxes(this);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawBreaking(RenderBlocks renderBlocks) {
        JCuboidPart.renderBreaking(this, renderBlocks);
    }

    /** The factory for this shape. */
    public abstract MicroblockClass microClass();

    @Override
    public String getType() {
        return microClass().getName();
    }

    @Override
    public float getStrength(MovingObjectPosition hit, EntityPlayer player) {
        MicroMaterialRegistry.IMicroMaterial microMaterial = getIMaterial();
        return microMaterial == null ? super.getStrength(hit, player) : microMaterial.getStrength(player);
    }

    @Override
    public boolean doesTick() {
        return false;
    }

    /** Thickness in eighths of a block. */
    public int getSize() {
        return shape() >> 4;
    }

    /** The low four bits of the shape: a slot relative to the shape's first slot, or the axis of a post. */
    public int getShape() {
        return shape() & 0xF;
    }

    /** Sets the size and slot. Corners and edges take the absolute slot, so do not pass them {@link #getShape()}. */
    public void setShape(int size, int slot) {
        shape_$eq((byte) (size << 4 | slot));
    }

    /** Same as {@link #material()}. */
    public int getMaterial() {
        return material();
    }

    /** The material instance for {@link #material()}. */
    public MicroMaterialRegistry.IMicroMaterial getIMaterial() {
        return MicroMaterialRegistry.getMaterial(material());
    }

    /**
     * Satisfies {@link codechicken.multipart.JIconHitEffects#getBrokenColour} for every microblock, pairing with the
     * icon {@link MicroblockClient} resolves for the same side.
     * <p>
     * Declared on this class rather than on the MicroblockClient interface on purpose: a new interface member would be
     * abstract for mixins built against older FMP, which would fail with AbstractMethodError. A concrete method here is
     * inherited by those classes instead.
     */
    @SideOnly(Side.CLIENT)
    public int getBrokenColour(int side, IBlockAccess world, int x, int y, int z) {
        MicroMaterialRegistry.IMicroMaterial material = getIMaterial();
        return material == null ? EntityDigIconFX.NO_TINT : material.getBreakingColour(side, world, x, y, z);
    }

    /** The class ID stored in the damage value of the dropped items. */
    public abstract int itemClassID();

    @Override
    public List<ItemStack> getDrops() {
        int remaining = getSize();
        List<ItemStack> items = new ArrayList<>(3);
        for (int size = 4; size > 0; size /= 2) {
            int amount = remaining / size;
            remaining -= amount * size;
            if (amount > 0) {
                items.add(
                        ItemMicroPart.create(
                                amount,
                                size | itemClassID() << 8,
                                MicroMaterialRegistry.materialName(material())));
            }
        }
        return items;
    }

    @Override
    public ItemStack pickItem(MovingObjectPosition hit) {
        int size = getSize();
        for (int itemSize = 4; itemSize > 0; itemSize /= 2) {
            if (size % itemSize == 0 && size / itemSize >= 1) {
                return ItemMicroPart
                        .create(itemSize | itemClassID() << 8, MicroMaterialRegistry.materialName(material()));
            }
        }
        return null;
    }

    @Override
    public void writeDesc(MCDataOutput packet) {
        MicroMaterialRegistry.writeMaterialID(packet, material());
        packet.writeByte(shape());
    }

    @Override
    public void readDesc(MCDataInput packet) {
        shape_$eq(packet.readByte());
    }

    /** Sends the current shape to clients watching the tile. */
    public void sendShapeUpdate() {
        getWriteStream().writeByte(shape());
    }

    @Override
    public void read(MCDataInput packet) {
        super.read(packet);
        tile().notifyPartChange(this);
    }

    @Override
    public void save(NBTTagCompound tag) {
        tag.setByte("shape", shape());
        tag.setString("material", MicroMaterialRegistry.materialName(material()));
    }

    @Override
    public void load(NBTTagCompound tag) {
        shape_$eq(tag.getByte("shape"));
        material_$eq(MicroMaterialRegistry.materialID(tag.getString("material")));
    }

    /** Whether the material is not opaque. */
    public boolean isTransparent() {
        return getIMaterial().isTransparent();
    }

    @Override
    public int getLightValue() {
        return getIMaterial().getLightValue();
    }

    @Override
    public float explosionResistance(Entity entity) {
        return getIMaterial().explosionResistance(entity) * microClass().getResistanceFactor();
    }
}
