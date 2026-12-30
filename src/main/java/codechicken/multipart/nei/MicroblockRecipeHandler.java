package codechicken.multipart.nei;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.oredict.OreDictionary;

import codechicken.microblock.MicroMaterialRegistry;
import codechicken.microblock.MicroRecipe;
import codechicken.microblock.Saw;
import codechicken.microblock.handler.MicroblockProxy;
import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.ShapedRecipeHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Shows how to craft microblocks, and every registered {@link codechicken.microblock.IMicroMaterialRecipe}. Looking up
 * something with a material shows that one. Anything else, or the list of all recipes, cycles through the materials.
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
            List<ItemStack> saws = allSaws();
            List<Integer> materials = allMaterials();
            List<Integer> cuttable = cuttableMaterials(saws);
            for (MaterialGrid grid : allGrids()) {
                addIfAny(createCyclingRecipe(grid, grid.usesSaw() ? cuttable : materials, saws));
            }
        } else {
            super.loadCraftingRecipes(outputId, results);
        }
    }

    /** Skips full blocks, or every block with a material would get this page for gluing it back together. */
    @Override
    public void loadCraftingRecipes(ItemStack result) {
        int material = MaterialGrid.namedMaterial(result);
        if (material < 0) {
            return;
        }
        List<ItemStack> saws = sawsFor(allSaws(), material);
        for (MaterialGrid grid : allGrids()) {
            CachedMicroRecipe recipe = createRecipe(grid, saws, material);
            if (recipe != null && isSameWithMaterial(recipe.result.item, result)) {
                arecipes.add(recipe);
            }
        }
    }

    @Override
    public void loadUsageRecipes(ItemStack ingredient) {
        if (ingredient.getItem() instanceof Saw) {
            ItemStack saw = ingredient.copy();
            saw.stackSize = 1;
            List<ItemStack> saws = Collections.singletonList(saw);
            List<Integer> cuttable = cuttableMaterials(saws);
            for (MaterialGrid grid : allGrids()) {
                if (grid.usesSaw()) {
                    addIfAny(createCyclingRecipe(grid, cuttable, saws));
                }
            }
        }

        int material = findMaterial(ingredient);
        List<ItemStack> saws = material < 0 ? Collections.emptyList() : sawsFor(allSaws(), material);
        for (MaterialGrid grid : allGrids()) {
            if (grid.isFixedIngredient(ingredient)) {
                CyclingMicroRecipe recipe = createCyclingRecipe(grid, allMaterials(), saws);
                if (recipe != null) {
                    recipe.pin(ingredient);
                }
                addIfAny(recipe);
            } else if (material >= 0) {
                CachedMicroRecipe recipe = createRecipe(grid, saws, material);
                if (recipe != null && recipe.uses(ingredient)) {
                    arecipes.add(recipe);
                }
            }
        }
    }

    private void addIfAny(CachedMicroRecipe recipe) {
        if (recipe != null) {
            arecipes.add(recipe);
        }
    }

    private static List<MaterialGrid> allGrids() {
        List<MaterialGrid> grids = new ArrayList<>();
        // Extra Utilities has its own page for FMP's recipes.
        if (!Loader.isModLoaded("ExtraUtilities")) {
            grids.addAll(MicroblockPattern.all());
        }
        grids.addAll(RegisteredRecipeGrid.all());
        return grids;
    }

    /** A recipe for one material with every saw that can cut it, or null if the grid makes nothing. */
    private CachedMicroRecipe createRecipe(MaterialGrid grid, List<ItemStack> saws, int material) {
        if (saws.isEmpty() && grid.usesSaw()) {
            return null;
        }
        ItemStack[] stacks = grid.fill(saws.isEmpty() ? null : saws.get(0), material);
        ItemStack result = stacks == null ? null : grid.craft(stacks);
        if (result == null) {
            return null;
        }
        CachedMicroRecipe recipe = new CachedMicroRecipe(result);
        for (int slot = 0; slot < stacks.length; slot++) {
            if (stacks[slot] != null) {
                Object items = grid.isSaw(slot) ? saws.toArray(new ItemStack[0]) : stacks[slot];
                recipe.ingredients.add(new PositionedStack(items, slotX(slot), slotY(slot), isWildcard(stacks[slot])));
            }
        }
        return recipe;
    }

    /** A recipe that goes through the materials, or null if none works. The saws only matter if the grid uses one. */
    private CyclingMicroRecipe createCyclingRecipe(MaterialGrid grid, List<Integer> materials, List<ItemStack> saws) {
        for (int material : materials) {
            ItemStack[] stacks = grid.fill(grid.usesSaw() ? sawsFor(saws, material).get(0) : null, material);
            ItemStack result = stacks == null ? null : grid.craft(stacks);
            if (result != null) {
                return new CyclingMicroRecipe(grid, stacks, result, materials, saws);
            }
            if (grid instanceof MicroblockPattern) {
                // Its shapes make nothing, whatever the material.
                return null;
            }
        }
        return null;
    }

    private static List<Integer> allMaterials() {
        List<Integer> materials = new ArrayList<>();
        for (int material = 0; material < MicroMaterialRegistry.materialCount(); material++) {
            if (material != MicroMaterialRegistry.getMissingId()
                    && MicroMaterialRegistry.getMaterial(material).getItem().getItem() != null) {
                materials.add(material);
            }
        }
        return materials;
    }

    private static List<Integer> cuttableMaterials(List<ItemStack> saws) {
        List<Integer> materials = allMaterials();
        materials.removeIf(material -> sawsFor(saws, material).isEmpty());
        return materials;
    }

    /** The material an item names, or the one cut from a block. -1 if it has none. */
    private static int findMaterial(ItemStack stack) {
        int material = MaterialGrid.namedMaterial(stack);
        if (material >= 0 || stack.getItem() == MicroblockProxy.itemMicro()) {
            return material;
        }
        material = MicroRecipe.findMaterial(stack);
        return material == MicroMaterialRegistry.getMissingId() ? -1 : material;
    }

    private static boolean isSameWithMaterial(ItemStack first, ItemStack second) {
        return first.getItem() == second.getItem() && first.getItemDamage() == second.getItemDamage()
                && MaterialGrid.namedMaterial(first) == MaterialGrid.namedMaterial(second);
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

    /** Only an ingredient that is the same for every material may be one. */
    private static boolean isWildcard(ItemStack stack) {
        return stack.getItemDamage() == OreDictionary.WILDCARD_VALUE;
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

        /** Unlike NEI's contains, tells microblocks of different materials apart. */
        boolean uses(ItemStack ingredient) {
            for (PositionedStack stack : ingredients) {
                if (stack.contains(ingredient) && MaterialGrid.fitsMaterial(stack.item, ingredient)) {
                    return true;
                }
            }
            return false;
        }
    }

    /**
     * Shows one material at a time. NEI filters and cycles the alternatives of each input separately, and never those
     * of the result, so everything made of the material holds a single item and they all change together.
     */
    @SideOnly(Side.CLIENT)
    private final class CyclingMicroRecipe extends CachedMicroRecipe {

        private final MaterialGrid grid;
        private final List<Integer> materials;
        private final List<ItemStack> saws;
        /** Per slot, null if it is empty or NEI cycles it by itself. */
        private final PositionedStack[] cycling;
        private int shownStep = -1;

        CyclingMicroRecipe(MaterialGrid grid, ItemStack[] stacks, ItemStack result, List<Integer> materials,
                List<ItemStack> saws) {
            super(result);
            this.grid = grid;
            this.materials = materials;
            this.saws = saws;
            cycling = new PositionedStack[stacks.length];
            for (int slot = 0; slot < stacks.length; slot++) {
                if (stacks[slot] == null) {
                    continue;
                }
                if (isWildcard(stacks[slot])) {
                    ingredients.add(new PositionedStack(stacks[slot], slotX(slot), slotY(slot)));
                } else {
                    cycling[slot] = new CyclingStack(stacks[slot], slotX(slot), slotY(slot), this);
                    ingredients.add(cycling[slot]);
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
            ItemStack saw = null;
            if (grid.usesSaw()) {
                List<ItemStack> able = sawsFor(saws, material);
                saw = able.get(Math.floorMod(step, able.size()));
            }
            ItemStack[] stacks = grid.fill(saw, material);
            ItemStack crafted = stacks == null ? null : grid.craft(stacks);
            if (crafted == null) {
                return;
            }
            for (int slot = 0; slot < stacks.length; slot++) {
                if (stacks[slot] != null && cycling[slot] != null) {
                    show(cycling[slot], stacks[slot]);
                }
            }
            show(result, crafted);
        }

        /** Leaves out the inputs that this recipe cycles, because NEI would give every microblock the same material. */
        void pin(ItemStack ingredient) {
            List<PositionedStack> cycledByNei = new ArrayList<>(ingredients);
            cycledByNei.removeIf(stack -> stack instanceof CyclingStack);
            setIngredientPermutation(cycledByNei, ingredient);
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
