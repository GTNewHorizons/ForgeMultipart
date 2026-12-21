package codechicken.multipart.test;

import java.lang.reflect.Method;
import java.util.BitSet;

import codechicken.lib.vec.Cuboid6;
import codechicken.microblock.MicroOcclusion;
import codechicken.microblock.Microblock;
import codechicken.microblock.MicroblockClass;
import codechicken.microblock.MicroblockGenerator;
import codechicken.microblock.TMicroOcclusionClient;

/**
 * Builds generated client microblocks on the dedicated test server. MicroblockClass.clientTrait() is stripped there, so
 * the client trait is registered by name; SideOnly(CLIENT) trait members are absent from the result.
 */
final class ClientMicroblocks {

    private ClientMicroblocks() {}

    /** The concrete shape classes keep their overrides, so only the call through MicroblockClass has to be avoided. */
    static String clientTrait(MicroblockClass type) {
        try {
            Method clientTrait = type.getClass().getDeclaredMethod("clientTrait");
            clientTrait.setAccessible(true);
            return (String) clientTrait.invoke(type);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    static Microblock create(MicroblockClass type, String clientTrait, int material) {
        BitSet traits = new BitSet();
        traits.set(type.baseTraitId());
        traits.set(MicroblockGenerator.registerTrait(clientTrait));
        return MicroblockGenerator.construct(traits, material);
    }

    /** TMicroOcclusionClientTrait.recalcBounds alone, without overrides further down the composite. */
    static void baseRecalcBounds(TMicroOcclusionClient part) {
        part.renderBounds_$eq(part.getBounds().copy());
        Cuboid6 bounds = part.renderBounds();
        part.renderMask_$eq(MicroOcclusion.recalcBounds(part, bounds));
    }
}
