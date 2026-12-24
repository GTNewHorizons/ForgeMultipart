package codechicken.microblock;

import net.minecraft.nbt.NBTTagCompound;

import codechicken.lib.data.MCDataInput;
import codechicken.multipart.MultiPartRegistry;
import codechicken.multipart.MultiPartRegistry.IPartFactory2;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Describes one microblock shape and is the part factory for it. */
public abstract class MicroblockClass implements IPartFactory2 {

    private final int baseTraitId;

    @SideOnly(Side.CLIENT)
    private int clientTraitId;

    private volatile boolean clientTraitRegistered;

    /** Registers {@link #baseTrait()}. */
    public MicroblockClass() {
        baseTraitId = MicroblockGenerator.registerTrait(baseTrait());
    }

    /** The part type ID, saved with every part of this shape. */
    public abstract String getName();

    /** Binary name of the Java trait, registered by name so the trait class is never loaded. */
    public abstract String baseTrait();

    /** Binary name of the trait added on the client. Does not exist on a dedicated server. */
    @SideOnly(Side.CLIENT)
    public abstract String clientTrait();

    /** Multiplier on the material's explosion resistance. */
    public abstract float getResistanceFactor();

    /** Generator ID of {@link #baseTrait()}. */
    public int baseTraitId() {
        return baseTraitId;
    }

    /** Generator ID of {@link #clientTrait()}, which is registered on first use. Client only. */
    public int clientTraitId() {
        return clientTraitRegistered ? clientTraitId : registerClientTrait();
    }

    private int registerClientTrait() {
        synchronized (this) {
            if (!clientTraitRegistered) {
                clientTraitId = MicroblockGenerator.registerTrait(clientTrait());
                clientTraitRegistered = true;
            }
            return clientTraitId;
        }
    }

    /** Registers this factory under {@link #getName()}. Call during mod initialization. */
    public void register() {
        MultiPartRegistry.registerParts(this, getName());
    }

    /** Creates an unbound part. See {@link MicroblockGenerator#create}. */
    public Microblock create(boolean client, int material) {
        return MicroblockGenerator.create(this, material, client);
    }

    @Override
    public Microblock createPart(String name, MCDataInput packet) {
        return create(true, MicroMaterialRegistry.readMaterialID(packet));
    }

    @Override
    public Microblock createPart(String name, NBTTagCompound nbt) {
        return create(false, MicroMaterialRegistry.materialID(nbt.getString("material")));
    }

    @Override
    public Microblock createPartForClientPreview(String name, NBTTagCompound nbt) {
        return create(true, MicroMaterialRegistry.materialID(nbt.getString("material")));
    }
}
