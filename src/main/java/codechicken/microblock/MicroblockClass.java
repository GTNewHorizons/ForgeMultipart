package codechicken.microblock;

import net.minecraft.nbt.NBTTagCompound;

import codechicken.lib.data.MCDataInput;
import codechicken.multipart.MultiPartRegistry;
import codechicken.multipart.MultiPartRegistry.IPartFactory2;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public abstract class MicroblockClass implements IPartFactory2 {

    private final int baseTraitId;

    @SideOnly(Side.CLIENT)
    private int clientTraitId;

    private volatile boolean clientTraitRegistered;

    public MicroblockClass() {
        baseTraitId = MicroblockGenerator.registerTrait(baseTrait());
    }

    public abstract String getName();

    /** Binary name of the Java trait, registered by name so the trait class is never loaded. */
    public abstract String baseTrait();

    @SideOnly(Side.CLIENT)
    public abstract String clientTrait();

    public abstract float getResistanceFactor();

    public int baseTraitId() {
        return baseTraitId;
    }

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

    public void register() {
        MultiPartRegistry.registerParts(this, getName());
    }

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
