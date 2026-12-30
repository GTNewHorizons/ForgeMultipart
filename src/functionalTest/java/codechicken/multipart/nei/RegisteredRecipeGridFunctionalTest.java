package codechicken.multipart.nei;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.IntPredicate;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;

import org.junit.jupiter.api.Test;

import codechicken.microblock.IMicroMaterialRecipe;
import codechicken.microblock.ItemMicroPart;
import codechicken.microblock.MicroMaterialRegistry;
import codechicken.microblock.MicroRecipe;
import codechicken.multipart.examples.MaterialRecipeExample;

/** The example recipe puts eight covers around any wool. */
class RegisteredRecipeGridFunctionalTest {

    private static final int CENTER = 4;

    private final IMicroMaterialRecipe example = new MaterialRecipeExample(Items.stick);

    @Test
    @SuppressWarnings("unchecked")
    void findsRegisteredRecipes() {
        List<Object> recipes = CraftingManager.getInstance().getRecipeList();
        assertEquals(0, RegisteredRecipeGrid.all().size());
        recipes.add(example);
        try {
            assertEquals(1, RegisteredRecipeGrid.all().size());
        } finally {
            recipes.remove(example);
        }
    }

    @Test
    void craftsEveryMaterial() {
        RegisteredRecipeGrid grid = new RegisteredRecipeGrid(example);
        for (int material = 0; material < MicroMaterialRegistry.materialCount(); material++) {
            ItemStack[] stacks = grid.fill(null, material);
            ItemStack result = grid.craft(stacks);
            assertEquals(8, result.stackSize);
            assertEquals(MicroMaterialRegistry.materialName(material), result.getTagCompound().getString("mat"));
            // Crafting needs a real item, but NEI should still show every wool.
            assertEquals(OreDictionary.WILDCARD_VALUE, stacks[CENTER].getItemDamage());
        }
    }

    @Test
    void onlyTheWoolIsFixed() {
        assertOnlyWoolIsFixed(new RegisteredRecipeGrid(example));

        // White wool is a material too, so its own covers must not make the centre look like one.
        int wool = MicroRecipe.findMaterial(new ItemStack(Blocks.wool));
        assertTrue(wool >= 0);
        assertOnlyWoolIsFixed(new RegisteredRecipeGrid(new Limited(material -> material >= wool)));
    }

    private static void assertOnlyWoolIsFixed(RegisteredRecipeGrid grid) {
        assertTrue(grid.isFixedIngredient(new ItemStack(Blocks.wool, 1, 14)));
        assertFalse(grid.isFixedIngredient(new ItemStack(Blocks.stone)));
        assertFalse(grid.isFixedIngredient(ItemMicroPart.create(1, 0)));
    }

    @Test
    void skipsMaterialsTheRecipeDoesNotTake() {
        int stone = MicroRecipe.findMaterial(new ItemStack(Blocks.stone));
        RegisteredRecipeGrid grid = new RegisteredRecipeGrid(new Limited(material -> material == stone));
        assertNotNull(grid.fill(null, stone));
        assertNull(grid.fill(null, stone + 1));
        assertTrue(grid.isFixedIngredient(new ItemStack(Blocks.wool)));
        assertFalse(grid.isFixedIngredient(new ItemStack(Blocks.stone)));

        RegisteredRecipeGrid none = new RegisteredRecipeGrid(new Limited(material -> false));
        assertFalse(none.isFixedIngredient(new ItemStack(Blocks.wool)));
    }

    @Test
    void anIngredientThatDiffersForOneMaterialIsNotFixed() {
        int last = MicroMaterialRegistry.materialCount() - 1;
        assertTrue(last > 2 && last != MicroMaterialRegistry.getMissingId());
        RegisteredRecipeGrid grid = new RegisteredRecipeGrid(new Limited(material -> true) {

            @Override
            public ItemStack[] getMaterialGrid(int material) {
                ItemStack[] stacks = super.getMaterialGrid(material);
                if (material == last) {
                    stacks[CENTER] = new ItemStack(Blocks.sponge);
                }
                return stacks;
            }
        });
        assertFalse(grid.isFixedIngredient(new ItemStack(Blocks.wool)));
    }

    @Test
    void aFixedMicroblockIsOfOneMaterial() {
        ItemStack stoneCover = ItemMicroPart.create(1, MicroRecipe.findMaterial(new ItemStack(Blocks.stone)));
        ItemStack dirtCover = ItemMicroPart.create(1, MicroRecipe.findMaterial(new ItemStack(Blocks.dirt)));
        RegisteredRecipeGrid grid = new RegisteredRecipeGrid(new Limited(material -> true) {

            @Override
            public ItemStack[] getMaterialGrid(int material) {
                ItemStack[] stacks = super.getMaterialGrid(material);
                stacks[CENTER] = stoneCover;
                return stacks;
            }
        });
        assertTrue(grid.isFixedIngredient(stoneCover));
        assertFalse(grid.isFixedIngredient(dirtCover));

        ItemStack renamed = stoneCover.copy();
        renamed.setStackDisplayName("Renamed");
        assertTrue(grid.isFixedIngredient(renamed));
    }

    @Test
    void asksForOneMaterialToRuleOutAnUnrelatedItem() {
        int[] asked = new int[1];
        RegisteredRecipeGrid grid = new RegisteredRecipeGrid(new Limited(material -> {
            asked[0]++;
            return true;
        }));
        assertFalse(grid.isFixedIngredient(new ItemStack(Blocks.stone)));
        assertEquals(1, asked[0]);
    }

    /** The example recipe for some materials only. */
    private class Limited implements IMicroMaterialRecipe {

        private final IntPredicate takes;

        Limited(IntPredicate takes) {
            this.takes = takes;
        }

        @Override
        public ItemStack[] getMaterialGrid(int material) {
            return takes.test(material) ? example.getMaterialGrid(material) : null;
        }

        @Override
        public ItemStack getCraftingResult(InventoryCrafting table) {
            return example.getCraftingResult(table);
        }

        @Override
        public boolean matches(InventoryCrafting table, World world) {
            return example.matches(table, world);
        }

        @Override
        public int getRecipeSize() {
            return example.getRecipeSize();
        }

        @Override
        public ItemStack getRecipeOutput() {
            return example.getRecipeOutput();
        }
    }
}
