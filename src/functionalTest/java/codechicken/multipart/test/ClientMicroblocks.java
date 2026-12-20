package codechicken.multipart.test;

import java.util.BitSet;

import codechicken.lib.vec.Cuboid6;
import codechicken.microblock.MicroOcclusion;
import codechicken.microblock.Microblock;
import codechicken.microblock.MicroblockClass;
import codechicken.microblock.MicroblockGenerator$;
import codechicken.microblock.TMicroOcclusionClient;
import scala.Predef$;

/**
 * Builds generated client microblocks on the dedicated test server. MicroblockClass.clientTrait() is stripped there, so
 * the client trait is registered by name; SideOnly(CLIENT) trait members are absent from the result.
 */
final class ClientMicroblocks {

    private ClientMicroblocks() {}

    static Microblock create(MicroblockClass type, String clientTrait, int material) {
        MicroblockGenerator$ generator = MicroblockGenerator$.MODULE$;
        BitSet traits = new BitSet();
        traits.set(type.baseTraitId());
        traits.set(generator.registerTrait(clientTrait));
        return generator.construct(traits, Predef$.MODULE$.wrapRefArray(new Object[] { material }));
    }

    /** TMicroOcclusionClientTrait.recalcBounds alone, without overrides further down the composite. */
    static void baseRecalcBounds(TMicroOcclusionClient part) {
        part.renderBounds_$eq(part.getBounds().copy());
        Cuboid6 bounds = part.renderBounds();
        part.renderMask_$eq(MicroOcclusion.recalcBounds(part, bounds));
    }
}
