package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import codechicken.microblock.MicroMaterialRegistry.IMicroMaterial;
import codechicken.multipart.TMultiPart;

/** Client behavior behind {@link PostMicroblockClientTrait}. */
final class PostMicroblockClientLogic {

    private PostMicroblockClientLogic() {}

    static void render(PostMicroblockClient part, Vector3 pos, int pass) {
        IMicroMaterial material = ((Microblock) part).getIMaterial();
        if (pass == -1) {
            MicroblockRender.renderCuboid(pos, material, pass, part.getBounds(), 0);
        } else {
            renderSegment(part, pos, material, pass, part.renderBounds1());
            if (part.renderBounds2() != null) {
                renderSegment(part, pos, material, pass, part.renderBounds2());
            }
        }
    }

    private static void renderSegment(PostMicroblockClient part, Vector3 pos, IMicroMaterial material, int pass,
            Cuboid6 bounds) {
        int mask = MicroOcclusion.neighbourMask(((Microblock) part).getMaterial(), bounds);
        MicroblockRender.renderCuboid(pos, material, pass, bounds, mask);
    }

    static void recalcBounds(PostMicroblockClient part) {
        part.renderBounds1_$eq(part.getBounds().copy());
        part.renderBounds2_$eq(null);
        part.shrinkFace(((Microblock) part).getShape() << 1);
        part.shrinkFace(((Microblock) part).getShape() << 1 | 1);
        for (TMultiPart other : ((TMultiPart) part).tile().jPartList()) {
            if (other instanceof PostMicroblock && !other.equals(part)) part.shrinkPost((PostMicroblock) other);
        }
    }

    static void shrinkFace(PostMicroblockClient part, int side) {
        TMultiPart other = ((TMultiPart) part).tile().partMap(side);
        if (other != null && other.getType().equals("mcr_face")) {
            MicroOcclusion.shrink(part.renderBounds1(), ((CommonMicroblock) other).getBounds(), side);
        }
    }

    static void shrinkPost(PostMicroblockClient part, PostMicroblock other) {
        if (other == null ? part == null : other.equals(part)) {
            return;
        }
        if (part.thisShrinks(other)) {
            if (part.renderBounds2() == null) {
                part.renderBounds2_$eq(part.getBounds().copy());
            }
            MicroOcclusion.shrink(part.renderBounds1(), other.getBounds(), ((Microblock) part).getShape() << 1 | 1);
            MicroOcclusion.shrink(part.renderBounds2(), other.getBounds(), ((Microblock) part).getShape() << 1);
        }
    }

    static boolean thisShrinks(PostMicroblockClient part, PostMicroblock other) {
        if (((Microblock) part).getSize() != ((Microblock) other).getSize()) {
            return ((Microblock) part).getSize() < ((Microblock) other).getSize();
        }
        if (((Microblock) part).isTransparent() != ((Microblock) other).isTransparent()) {
            return ((Microblock) part).isTransparent();
        }
        return ((Microblock) part).getShape() > ((Microblock) other).getShape();
    }
}
