package codechicken.multipart.nei;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.item.ItemStack;

import codechicken.microblock.CommonMicroClass;
import codechicken.microblock.MicroRecipe;

/** The grid of one of FMP's own recipes. {@link MicroRecipe} decides what it makes, if anything. */
final class MicroblockPattern implements MaterialGrid {

    private static final int SAW = -2;
    /** The material's own block, which {@link MicroRecipe} treats as size 8. */
    static final int BLOCK = 8;
    private static final int EMPTY = -1;

    /** Per slot, the item damage of a microblock or one of the constants above. */
    private final int[] slots;
    private final boolean glued;

    private MicroblockPattern(boolean glued, int... filled) {
        this.glued = glued;
        slots = Arrays.copyOf(filled, 9);
        Arrays.fill(slots, filled.length, slots.length, EMPTY);
    }

    /** Every grid worth trying. Some make nothing, such as cutting the thinnest size. */
    static List<MicroblockPattern> all() {
        List<Integer> shapes = shapes();
        List<MicroblockPattern> patterns = new ArrayList<>();
        patterns.add(new MicroblockPattern(false, SAW, EMPTY, EMPTY, BLOCK));
        for (int s : shapes) {
            patterns.add(new MicroblockPattern(false, SAW, EMPTY, EMPTY, s));
        }
        for (int s : shapes) {
            patterns.add(new MicroblockPattern(false, SAW, s));
        }
        for (int s : shapes) {
            // A ring of anything but covers only glues.
            if (s >> 8 == 0) {
                patterns.add(new MicroblockPattern(false, s, s, s, s, EMPTY, s, s, s, s));
            }
        }
        for (int s : shapes) {
            patterns.add(new MicroblockPattern(false, s));
        }
        for (int s : shapes) {
            patterns.add(new MicroblockPattern(true, s, s));
            patterns.add(new MicroblockPattern(true, s, s, EMPTY, s, s));
            // Fills the centre, because a ring makes hollow covers.
            patterns.add(new MicroblockPattern(true, s, s, s, s, s, s, s, s));
        }
        return patterns;
    }

    /** The item damage of every registered shape, thickest first. */
    private static List<Integer> shapes() {
        List<Integer> shapes = new ArrayList<>();
        CommonMicroClass[] classes = CommonMicroClass.classes();
        for (int classId = 0; classId < classes.length; classId++) {
            if (classes[classId] != null) {
                for (int size = 4; size >= 1; size >>= 1) {
                    shapes.add(classId << 8 | size);
                }
            }
        }
        return shapes;
    }

    @Override
    public boolean usesSaw() {
        return slots[0] == SAW;
    }

    @Override
    public boolean isSaw(int slot) {
        return slots[slot] == SAW;
    }

    @Override
    public ItemStack[] fill(ItemStack saw, int material) {
        ItemStack[] grid = new ItemStack[slots.length];
        for (int slot = 0; slot < slots.length; slot++) {
            if (slots[slot] == SAW) {
                grid[slot] = saw.copy();
            } else if (slots[slot] != EMPTY) {
                grid[slot] = MicroRecipe.create(1, slots[slot] >> 8, slots[slot] & 0xFF, material);
            }
        }
        return grid;
    }

    @Override
    public ItemStack craft(ItemStack[] grid) {
        ItemStack result = MicroRecipe.getCraftingResult(MaterialGrid.craftingTable(grid));
        // Gluing more than one at once only repeats a smaller recipe.
        return result != null && glued && result.stackSize > 1 ? null : result;
    }
}
