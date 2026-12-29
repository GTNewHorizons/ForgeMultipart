package codechicken.microblock;

import static codechicken.multipart.PartMap.edgeAxisMask;
import static codechicken.multipart.PartMap.unpackEdgeBits;

import codechicken.lib.lighting.LightMatrix;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.vec.BlockCoord;
import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.BlockMultipart;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TileMultipart;
import codechicken.multipart.TileMultipartClient;

/** Decides how microblocks and other {@link JMicroShrinkRender} parts trim each other's render bounds. */
public final class MicroOcclusion {

    private MicroOcclusion() {}

    /** Pulls one side of renderBounds in to where bounds starts, if they overlap there. Side -1 does nothing. */
    public static void shrink(Cuboid6 renderBounds, Cuboid6 bounds, int side) {
        switch (side) {
            case -1:
                return;
            case 0:
                if (renderBounds.min.y < bounds.max.y) {
                    renderBounds.min.y = bounds.max.y;
                }
                return;
            case 1:
                if (renderBounds.max.y > bounds.min.y) {
                    renderBounds.max.y = bounds.min.y;
                }
                return;
            case 2:
                if (renderBounds.min.z < bounds.max.z) {
                    renderBounds.min.z = bounds.max.z;
                }
                return;
            case 3:
                if (renderBounds.max.z > bounds.min.z) {
                    renderBounds.max.z = bounds.min.z;
                }
                return;
            case 4:
                if (renderBounds.min.x < bounds.max.x) {
                    renderBounds.min.x = bounds.max.x;
                }
                return;
            case 5:
                if (renderBounds.max.x > bounds.min.x) {
                    renderBounds.max.x = bounds.min.x;
                }
                return;
            default:
                throw new IllegalArgumentException("Invalid side: " + side);
        }
    }

    /**
     * Shrinks renderBounds, the render bounds of part, against one other part.
     *
     * @return the bit of the block face that other hides completely, or 0
     */
    public static int shrinkFrom(JMicroShrinkRender part, JMicroShrinkRender other, Cuboid6 renderBounds) {
        if (shrinkTest(part, other)) {
            shrink(renderBounds, other.getBounds(), shrinkSide(part.getSlot(), other.getSlot()));
        } else if (other.getSlot() < 6 && !other.isTransparent()) {
            boolean coversFace;
            switch (other.getSlot()) {
                case 0:
                    coversFace = renderBounds.min.y <= 0;
                    break;
                case 1:
                    coversFace = renderBounds.max.y >= 1;
                    break;
                case 2:
                    coversFace = renderBounds.min.z <= 0;
                    break;
                case 3:
                    coversFace = renderBounds.max.z >= 1;
                    break;
                case 4:
                    coversFace = renderBounds.min.x <= 0;
                    break;
                case 5:
                    coversFace = renderBounds.max.x >= 1;
                    break;
                default:
                    throw new IllegalArgumentException("Invalid face slot: " + other.getSlot());
            }
            if (coversFace) {
                return 1 << other.getSlot();
            }
        }
        return 0;
    }

    /**
     * Shrinks renderBounds against the parts in the first slots slots of the tile.
     *
     * @return a mask of the block faces that need no rendering
     */
    public static int shrink(JMicroShrinkRender part, Cuboid6 renderBounds, int slots) {
        int renderMask = 0;
        TileMultipart tile = ((TMultiPart) part).tile();
        for (int slot = 0; slot < slots; slot++) {
            if (slot != part.getSlot()) {
                TMultiPart other = tile.partMap(slot);
                if (other instanceof JMicroShrinkRender) {
                    renderMask |= shrinkFrom(part, (JMicroShrinkRender) other, renderBounds);
                }
            }
        }
        return renderMask;
    }

    /** The side of the part in firstSlot that the part in secondSlot cuts into, or -1 for none. */
    public static int shrinkSide(int firstSlot, int secondSlot) {
        if (secondSlot < 6) {
            return secondSlot;
        }
        if (firstSlot < 15) {
            int firstCorner = firstSlot - 7;
            int secondCorner = secondSlot - 7;
            switch (firstCorner ^ secondCorner) {
                case 1:
                    return secondCorner & 1;
                case 2:
                    return 2 | (secondCorner & 2) >> 1;
                case 4:
                    return 4 | (secondCorner & 4) >> 2;
                default:
                    return -1;
            }
        }
        if (secondSlot < 15) {
            int firstEdge = firstSlot - 15;
            int secondCorner = secondSlot - 7;
            int edgeBits = unpackEdgeBits(firstEdge);
            if ((secondCorner & edgeAxisMask(firstEdge)) != edgeBits) {
                return -1;
            }
            return (firstEdge & 0xC) >> 1 | (secondCorner & ~edgeBits) >> (firstEdge >> 2);
        }

        int firstEdge = firstSlot - 15;
        int secondEdge = secondSlot - 15;
        int firstBits = unpackEdgeBits(firstEdge);
        int secondBits = unpackEdgeBits(secondEdge);
        if ((firstEdge & 0xC) == (secondEdge & 0xC)) {
            switch (firstBits ^ secondBits) {
                case 1:
                    return (secondBits & 1) == 0 ? 0 : 1;
                case 2:
                    return (secondBits & 2) == 0 ? 2 : 3;
                case 4:
                    return (secondBits & 4) == 0 ? 4 : 5;
                default:
                    return -1;
            }
        }

        int mask = edgeAxisMask(firstEdge) & edgeAxisMask(secondEdge);
        if ((firstBits & mask) != (secondBits & mask)) {
            return -1;
        }
        switch (firstEdge >> 2) {
            case 0:
                return (secondBits & 1) == 0 ? 0 : 1;
            case 1:
                return (secondBits & 2) == 0 ? 2 : 3;
            case 2:
                return (secondBits & 4) == 0 ? 4 : 5;
            default:
                throw new IllegalArgumentException("Invalid edge slot: " + firstSlot);
        }
    }

    /**
     * Shrinks renderBounds in place against the other parts of the tile. Start from a fresh copy of the part's bounds;
     * the part must be bound to its tile.
     *
     * @return a mask of the block faces that need no rendering
     */
    public static int recalcBounds(JMicroShrinkRender part, Cuboid6 renderBounds) {
        if (part.getSlot() < 6) {
            return shrink(part, renderBounds, 6);
        }
        if (part.getSlot() < 15) {
            return shrink(part, renderBounds, 15);
        }
        return shrink(part, renderBounds, 27);
    }

    /**
     * The faces of part on the block boundary that a microblock of the same material in the next block covers. Only
     * while a world block renders, 0 otherwise.
     *
     * @return a mask of the block faces that need no rendering
     */
    public static int neighbourMask(TMicroOcclusionClient part) {
        return neighbourMask(part.getMaterial(), part.renderBounds());
    }

    /**
     * The faces of bounds on the block boundary that a microblock of the given material in the next block covers. Only
     * while a world block renders, 0 otherwise.
     *
     * @return a mask of the block faces that need no rendering
     */
    public static int neighbourMask(int material, Cuboid6 bounds) {
        LightMatrix lm = CCRenderState.instance().lightMatrix;
        if (lm.access == null) {
            return 0;
        }
        int mask = 0;
        for (int side = 0; side < 6; side++) {
            if (bounds.getSide(side) != (side & 1)) {
                continue;
            }
            BlockCoord pos = lm.pos.copy().offset(side);
            // ChunkCache.getTileEntity does not bounds check y
            if (!(lm.access.getBlock(pos.x, pos.y, pos.z) instanceof BlockMultipart)) {
                continue;
            }
            TileMultipartClient tile = BlockMultipart.getClientTile(lm.access, pos.x, pos.y, pos.z);
            if (tile == null) {
                continue;
            }
            // TileMultipartClient is an interface at runtime, keep the cast
            for (TMultiPart next : TileMultipart.class.cast(tile).jPartList()) {
                if (coversFace(next, material, side ^ 1, bounds)) {
                    mask |= 1 << side;
                    break;
                }
            }
        }
        return mask;
    }

    /** Whether part is a microblock of the given material whose face on side covers that face of bounds. */
    private static boolean coversFace(TMultiPart part, int material, int side, Cuboid6 bounds) {
        if (part instanceof TMicroOcclusionClient) {
            TMicroOcclusionClient cover = (TMicroOcclusionClient) part;
            // The face on a hollow cover's slot side has a hole in it
            if (cover.getMaterial() != material || part instanceof HollowMicroblock && side == cover.getSlot()) {
                return false;
            }
            return coversFace(cover.renderBounds(), side, bounds);
        }
        if (part instanceof PostMicroblockClient && ((Microblock) part).getMaterial() == material) {
            PostMicroblockClient post = (PostMicroblockClient) part;
            Cuboid6 second = post.renderBounds2();
            return coversFace(post.renderBounds1(), side, bounds) || second != null && coversFace(second, side, bounds);
        }
        return false;
    }

    /** Whether the face of other on side lies on the block boundary and covers that face of bounds. */
    private static boolean coversFace(Cuboid6 other, int side, Cuboid6 bounds) {
        if (other.getSide(side) != (side & 1)) {
            return false;
        }
        for (int axis = 0; axis < 3; axis++) {
            if (axis == side >> 1) {
                continue;
            }
            int low = axis << 1, high = low | 1;
            if (other.getSide(low) > bounds.getSide(low) || other.getSide(high) < bounds.getSide(high)) {
                return false;
            }
        }
        return true;
    }

    /** Shape order for shrinking: 2 for faces, 1 for the centre and corners, 0 for edges. Lower shapes shrink. */
    public static int shapePriority(int slot) {
        if (slot < 6) {
            return 2;
        }
        if (slot < 15) {
            return 1;
        }
        return 0;
    }

    /** Whether first shrinks against second, rather than the other way round. */
    public static boolean shrinkTest(JMicroShrinkRender first, JMicroShrinkRender second) {
        if (first.getPriorityClass() != second.getPriorityClass()) {
            return first.getPriorityClass() < second.getPriorityClass();
        }

        int firstShape = shapePriority(first.getSlot());
        int secondShape = shapePriority(second.getSlot());
        if (firstShape != secondShape) {
            return firstShape < secondShape;
        }
        if (first.getSlot() < 6) {
            if (first.isTransparent() != second.isTransparent()) {
                return first.isTransparent();
            }
            if (first.getSize() != second.getSize()) {
                return first.getSize() < second.getSize();
            }
        } else {
            if (first.getSize() != second.getSize()) {
                return first.getSize() < second.getSize();
            }
            if (first.isTransparent() != second.isTransparent()) {
                return first.isTransparent();
            }
        }
        return first.getSlot() < second.getSlot();
    }
}
