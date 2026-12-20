package codechicken.microblock;

import java.util.BitSet;

import codechicken.microblock.MicroMaterialRegistry.IMicroMaterial;
import codechicken.multipart.asm.ASMMixinFactory;
import codechicken.multipart.asm.ScratchBitSet;
import scala.Predef$;

public final class MicroblockGenerator$ extends ASMMixinFactory<Microblock> implements ScratchBitSet {

    public static final MicroblockGenerator$ MODULE$ = new MicroblockGenerator$();

    private final ThreadLocal<BitSet> bitSets = new ThreadLocal<>();

    private MicroblockGenerator$() {
        super(Microblock.class, Predef$.MODULE$.wrapRefArray(new Class<?>[] { Integer.TYPE }));
    }

    @Override
    public ThreadLocal<BitSet> bitSets() {
        return bitSets;
    }

    /**
     * Retained companion entry for compiled and reflective consumers. Java callers can use
     * {@link MicroblockGenerator#create(MicroblockClass, int, boolean)} with the same construction contract.
     */
    public Microblock create(MicroblockClass microClass, int materialId, boolean client) {
        BitSet traits = freshBitSet();
        traits.set(microClass.baseTraitId());
        if (client) {
            traits.set(microClass.clientTraitId());
        }

        IMicroMaterial material = MicroMaterialRegistry.getMaterial(materialId);
        if (material instanceof MicroblockGenerator.IGeneratedMaterial) {
            ((MicroblockGenerator.IGeneratedMaterial) material).addTraits(traits, microClass, client);
        }

        return construct(traits, Predef$.MODULE$.wrapRefArray(new Object[] { Integer.valueOf(materialId) }));
    }
}
