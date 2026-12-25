package codechicken.multipart.nei;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;

import org.junit.jupiter.api.Test;

import codechicken.microblock.MicroRecipe;
import codechicken.microblock.Saw;
import codechicken.microblock.handler.MicroblockProxy;

/** The recipes come from the registered shapes and materials, so this needs Forge startup. */
class MicroblockPatternFunctionalTest {

    private static final int COVER = 0;
    private static final int HOLLOW = 1 << 8;
    private static final int CORNER = 2 << 8;
    private static final int EDGE = 3 << 8;

    @Test
    void listsEveryRecipeOnce() {
        List<String> expected = new ArrayList<>();
        expected.add("saw + 1x8 = 2x4");
        for (int size = 1; size <= 4; size <<= 1) {
            for (int shape : new int[] { COVER, HOLLOW, CORNER, EDGE }) {
                if (size > 1) {
                    expected.add(cut(shape | size, shape | size / 2));
                }
            }
            expected.add(cut(COVER | size, EDGE | size));
            expected.add(cut(HOLLOW | size, EDGE | size));
            expected.add(cut(EDGE | size, CORNER | size));

            expected.add("8x" + size + " = 8x" + (HOLLOW | size));
            expected.add(glue(1, HOLLOW | size, size));
            expected.add(glue(2, CORNER | size, EDGE | size));
            expected.add(glue(4, CORNER | size, size));
            expected.add(glue(2, EDGE | size, size));
        }
        for (int shape : new int[] { COVER, HOLLOW }) {
            expected.add(glue(2, shape | 1, shape | 2));
            expected.add(glue(4, shape | 1, shape | 4));
            expected.add(glue(2, shape | 2, shape | 4));
            expected.add(glue(8, shape | 1, MicroblockPattern.BLOCK));
            expected.add(glue(4, shape | 2, MicroblockPattern.BLOCK));
            expected.add(glue(2, shape | 4, MicroblockPattern.BLOCK));
        }

        int stone = MicroRecipe.findMaterial(new ItemStack(Blocks.stone));
        List<String> actual = new ArrayList<>();
        for (MicroblockPattern pattern : MicroblockPattern.all()) {
            ItemStack[] grid = pattern.grid(new ItemStack(MicroblockProxy.sawDiamond()), stone);
            ItemStack result = pattern.craft(grid);
            if (result != null) {
                assertEquals(stone, MicroRecipe.microMaterial(result));
                actual.add(describe(grid, result));
            }
        }

        Collections.sort(expected);
        Collections.sort(actual);
        assertEquals(expected, actual);
    }

    private static String cut(int from, int to) {
        return "saw + 1x" + from + " = 2x" + to;
    }

    private static String glue(int count, int from, int to) {
        return count + "x" + from + " = 1x" + to;
    }

    private static String describe(ItemStack[] grid, ItemStack result) {
        String saw = "";
        int pieces = 0;
        int piece = -1;
        for (ItemStack stack : grid) {
            if (stack != null && stack.getItem() instanceof Saw) {
                saw = "saw + ";
            } else if (stack != null) {
                pieces++;
                piece = damage(stack);
            }
        }
        return saw + pieces + "x" + piece + " = " + result.stackSize + "x" + damage(result);
    }

    private static int damage(ItemStack stack) {
        return MicroRecipe.microClass(stack) << 8 | MicroRecipe.microSize(stack);
    }
}
