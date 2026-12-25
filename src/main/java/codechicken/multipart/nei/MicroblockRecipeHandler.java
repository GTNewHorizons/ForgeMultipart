package codechicken.multipart.nei;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import codechicken.microblock.MicroMaterialRegistry;
import codechicken.microblock.MicroRecipe;
import codechicken.microblock.Saw;
import codechicken.microblock.handler.MicroblockProxy;
import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.ShapedRecipeHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Shows how to craft microblocks. Looking up a microblock or block shows its own material. A saw, or the list of all
 * recipes, cycles through the materials.
 */
@SideOnly(Side.CLIENT)
public class MicroblockRecipeHandler extends ShapedRecipeHandler {

    private static final String ALL_RECIPES = "ForgeMicroblock.crafting";
    private static final int TICKS_PER_MATERIAL = 20;

    @Override
    public String getRecipeName() {
        return StatCollector.translateToLocal("microblock.nei.crafting");
    }

    @Override
    public void loadTransferRects() {
        transferRects.add(new RecipeTransferRect(new Rectangle(84, 23, 24, 18), ALL_RECIPES));
    }

    /** Leaves the arrow of the crafting table itself to the normal recipes. */
    @Override
    public List<Class<? extends GuiContainer>> getRecipeTransferRectGuis() {
        return null;
    }

    @Override
    public void loadCraftingRecipes(String outputId, Object... results) {
        if (outputId.equals(ALL_RECIPES)) {
            addCyclingRecipes(MicroblockPattern.all(), allSaws());
        } else {
            super.loadCraftingRecipes(outputId, results);
        }
    }

    /** Skips full blocks, or every block with a material would get this page for gluing it back together. */
    @Override
    public void loadCraftingRecipes(ItemStack result) {
        int material = isMicroblock(result) ? findMaterial(result) : -1;
        if (material < 0) {
            return;
        }
        List<ItemStack> saws = sawsFor(allSaws(), material);
        for (MicroblockPattern pattern : MicroblockPattern.all()) {
            CachedMicroRecipe recipe = createRecipe(pattern, saws, material);
            if (recipe != null && isSameMicroblock(recipe.result.item, result)) {
                arecipes.add(recipe);
            }
        }
    }

    @Override
    public void loadUsageRecipes(ItemStack ingredient) {
        if (ingredient.getItem() instanceof Saw) {
            ItemStack saw = ingredient.copy();
            saw.stackSize = 1;
            addCyclingRecipes(patternsUsing(MicroblockPattern.SAW), Collections.singletonList(saw));
            return;
        }

        int material = findMaterial(ingredient);
        if (material < 0) {
            return;
        }
        List<ItemStack> saws = sawsFor(allSaws(), material);
        int content = isMicroblock(ingredient) ? ingredient.getItemDamage() : MicroblockPattern.BLOCK;
        for (MicroblockPattern pattern : patternsUsing(content)) {
            CachedMicroRecipe recipe = createRecipe(pattern, saws, material);
            if (recipe != null) {
                arecipes.add(recipe);
            }
        }
    }

    /** A recipe for one material with every saw that can cut it, or null if the pattern makes nothing. */
    private CachedMicroRecipe createRecipe(MicroblockPattern pattern, List<ItemStack> saws, int material) {
        if (saws.isEmpty() && pattern.uses(MicroblockPattern.SAW)) {
            return null;
        }
        ItemStack[] grid = pattern.grid(saws.isEmpty() ? null : saws.get(0), material);
        ItemStack result = pattern.craft(grid);
        if (result == null) {
            return null;
        }
        CachedMicroRecipe recipe = new CachedMicroRecipe(result);
        for (int slot = 0; slot < grid.length; slot++) {
            if (grid[slot] != null) {
                Object items = pattern.isSaw(slot) ? saws.toArray(new ItemStack[0]) : grid[slot];
                recipe.ingredients.add(new PositionedStack(items, slotX(slot), slotY(slot), false));
            }
        }
        return recipe;
    }

    private void addCyclingRecipes(List<MicroblockPattern> patterns, List<ItemStack> saws) {
        List<Integer> materials = new ArrayList<>();
        for (int material = 0; material < MicroMaterialRegistry.materialCount(); material++) {
            if (material != MicroMaterialRegistry.getMissingId()
                    && MicroMaterialRegistry.getMaterial(material).getItem().getItem() != null
                    && !sawsFor(saws, material).isEmpty()) {
                materials.add(material);
            }
        }
        if (materials.isEmpty()) {
            return;
        }
        int first = materials.get(0);
        ItemStack saw = sawsFor(saws, first).get(0);
        for (MicroblockPattern pattern : patterns) {
            ItemStack[] grid = pattern.grid(saw, first);
            ItemStack result = pattern.craft(grid);
            if (result != null) {
                arecipes.add(new CyclingMicroRecipe(pattern, grid, result, materials, saws));
            }
        }
    }

    private static List<MicroblockPattern> patternsUsing(int content) {
        List<MicroblockPattern> patterns = MicroblockPattern.all();
        patterns.removeIf(pattern -> !pattern.uses(content));
        return patterns;
    }

    private static boolean isMicroblock(ItemStack stack) {
        return stack.getItem() == MicroblockProxy.itemMicro();
    }

    /** The material ID of a microblock or block, or -1 if it has none. */
    private static int findMaterial(ItemStack stack) {
        if (isMicroblock(stack) && (!stack.hasTagCompound()
                || MicroMaterialRegistry.getMaterial(stack.getTagCompound().getString("mat")) == null)) {
            return -1;
        }
        int material = MicroRecipe.microMaterial(stack);
        return material == MicroMaterialRegistry.getMissingId() ? -1 : material;
    }

    private static boolean isSameMicroblock(ItemStack first, ItemStack second) {
        return first.getItem() == second.getItem() && first.getItemDamage() == second.getItemDamage()
                && MicroRecipe.microMaterial(first) == MicroRecipe.microMaterial(second);
    }

    private static List<ItemStack> allSaws() {
        List<ItemStack> saws = new ArrayList<>();
        for (Object entry : Item.itemRegistry) {
            if (entry instanceof Saw) {
                Item item = (Item) entry;
                item.getSubItems(item, null, saws);
            }
        }
        return saws;
    }

    private static List<ItemStack> sawsFor(List<ItemStack> saws, int material) {
        List<ItemStack> able = new ArrayList<>();
        for (ItemStack saw : saws) {
            if (MicroRecipe.canCut((Saw) saw.getItem(), saw, material)) {
                able.add(saw);
            }
        }
        return able;
    }

    private static int slotX(int slot) {
        return 25 + slot % 3 * 18;
    }

    private static int slotY(int slot) {
        return 6 + slot / 3 * 18;
    }

    @SideOnly(Side.CLIENT)
    private class CachedMicroRecipe extends CachedRecipe {

        final List<PositionedStack> ingredients = new ArrayList<>();
        final PositionedStack result;

        CachedMicroRecipe(ItemStack result) {
            this.result = new PositionedStack(result, 119, 24, false);
        }

        @Override
        public List<PositionedStack> getIngredients() {
            return ingredients;
        }

        @Override
        public PositionedStack getResult() {
            return result;
        }
    }

    /**
     * Shows one material at a time. NEI filters and cycles the alternatives of each input separately, and never those
     * of the result, so every stack holds a single item and they all change together.
     */
    @SideOnly(Side.CLIENT)
    private final class CyclingMicroRecipe extends CachedMicroRecipe {

        private final MicroblockPattern pattern;
        private final List<Integer> materials;
        private final List<ItemStack> saws;
        private int shownStep = -1;

        CyclingMicroRecipe(MicroblockPattern pattern, ItemStack[] grid, ItemStack result, List<Integer> materials,
                List<ItemStack> saws) {
            super(result);
            this.pattern = pattern;
            this.materials = materials;
            this.saws = saws;
            for (int slot = 0; slot < grid.length; slot++) {
                if (grid[slot] != null) {
                    ingredients.add(new CyclingStack(grid[slot], slotX(slot), slotY(slot), this));
                }
            }
            showCurrentMaterial();
        }

        void showCurrentMaterial() {
            int step = Math.floorDiv(cycleticks, TICKS_PER_MATERIAL);
            if (step == shownStep) {
                return;
            }
            shownStep = step;

            int material = materials.get(Math.floorMod(step, materials.size()));
            List<ItemStack> able = sawsFor(saws, material);
            ItemStack[] grid = pattern.grid(able.get(Math.floorMod(step, able.size())), material);
            ItemStack crafted = pattern.craft(grid);
            if (crafted == null) {
                return;
            }
            int ingredient = 0;
            for (ItemStack stack : grid) {
                if (stack != null) {
                    show(ingredients.get(ingredient++), stack);
                }
            }
            show(result, crafted);
        }

        private void show(PositionedStack stack, ItemStack item) {
            stack.items[0] = item;
            stack.item = item.copy();
        }
    }

    /** An input that updates its whole recipe when NEI moves on to the next alternative. */
    @SideOnly(Side.CLIENT)
    private static final class CyclingStack extends PositionedStack {

        private final CyclingMicroRecipe recipe;

        CyclingStack(ItemStack item, int x, int y, CyclingMicroRecipe recipe) {
            super(item, x, y, false);
            this.recipe = recipe;
        }

        @Override
        public void setPermutationToRender(int index) {
            super.setPermutationToRender(index);
            // Null while the superclass constructor runs.
            if (recipe != null) {
                recipe.showCurrentMaterial();
            }
        }
    }
}
