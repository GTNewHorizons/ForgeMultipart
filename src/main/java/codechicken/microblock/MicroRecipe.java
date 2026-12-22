package codechicken.microblock;

import java.util.Objects;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;
import net.minecraftforge.oredict.RecipeSorter;

import codechicken.microblock.MicroMaterialRegistry.IMicroMaterial;
import codechicken.microblock.handler.MicroblockProxy;

/** Crafting with saws and microblocks: cutting, thinning, gluing, hollowing and filling. */
public final class MicroRecipe {

    /** The registered recipe. Mods call the statics, which would clash with {@link IRecipe}'s methods on one class. */
    public static final IRecipe INSTANCE = new Recipe();

    private MicroRecipe() {}

    /** The result of the first microblock recipe that matches the grid, or null. */
    public static ItemStack getCraftingResult(InventoryCrafting crafting) {
        ItemStack result = getHollowResult(crafting);
        if (result != null) {
            return result;
        }
        result = getGluingResult(crafting);
        if (result != null) {
            return result;
        }
        result = getThinningResult(crafting);
        if (result != null) {
            return result;
        }
        result = getSplittingResult(crafting);
        return result != null ? result : getHollowFillResult(crafting);
    }

    /**
     * Builds a microblock stack. Size 8 gives the material's own item instead.
     *
     * @param microClass item class ID of the shape
     * @param size       thickness in eighths of a block
     */
    public static ItemStack create(int amount, int microClass, int size, int material) {
        if (size == 8) {
            ItemStack item = MicroMaterialRegistry.getMaterial(material).getItem().copy();
            item.stackSize = amount;
            return item;
        }
        return ItemMicroPart.create(amount, microClass << 8 | size, MicroMaterialRegistry.materialName(material));
    }

    /** The material ID of a microblock item or full block, or -1 if it has none. */
    public static int microMaterial(ItemStack item) {
        return Objects.equals(item.getItem(), MicroblockProxy.itemMicro()) ? ItemMicroPart.getMaterialID(item)
                : findMaterial(item);
    }

    /** The item class ID of a microblock item. Any other item gives 0. */
    public static int microClass(ItemStack item) {
        return Objects.equals(item.getItem(), MicroblockProxy.itemMicro()) ? item.getItemDamage() >> 8 : 0;
    }

    /** The size of a microblock item in eighths. Any other item gives 8, a full block. */
    public static int microSize(ItemStack item) {
        return Objects.equals(item.getItem(), MicroblockProxy.itemMicro()) ? item.getItemDamage() & 0xFF : 8;
    }

    /** Eight equal covers in a ring make eight hollow covers. */
    public static ItemStack getHollowResult(InventoryCrafting crafting) {
        if (crafting.getStackInRowAndColumn(1, 1) != null) {
            return null;
        }

        ItemStack first = crafting.getStackInRowAndColumn(0, 0);
        if (first == null || !Objects.equals(first.getItem(), MicroblockProxy.itemMicro()) || microClass(first) != 0) {
            return null;
        }
        int size = microSize(first);
        int material = microMaterial(first);

        for (int slot = 1; slot <= 8; slot++) {
            if (slot == 4) {
                continue;
            }
            ItemStack item = crafting.getStackInSlot(slot);
            if (item == null || !Objects.equals(item.getItem(), MicroblockProxy.itemMicro())
                    || microMaterial(item) != material
                    || item.getItemDamage() != first.getItemDamage()) {
                return null;
            }
        }
        return create(8, 1, size, material);
    }

    /**
     * Combines pieces of one material: covers into thicker ones or full blocks, nooks into strips, and strips into
     * covers.
     */
    public static ItemStack getGluingResult(InventoryCrafting crafting) {
        int size = 0;
        int count = 0;
        int smallest = 0;
        int microClass = 0;
        int material = 0;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack item = crafting.getStackInSlot(slot);
            if (item == null) {
                continue;
            }
            if (!Objects.equals(item.getItem(), MicroblockProxy.itemMicro())) {
                return null;
            }
            if (count == 0) {
                size = microSize(item);
                microClass = microClass(item);
                material = microMaterial(item);
                count = 1;
                smallest = size;
            } else if (microClass(item) != microClass || microMaterial(item) != material) {
                return null;
            } else if (microClass >= 2 && microSize(item) != smallest) {
                return null;
            } else {
                smallest = Math.min(smallest, microSize(item));
                count++;
                size += microSize(item);
            }
        }

        if (count <= 1) {
            return null;
        }
        switch (microClass) {
            case 3:
                return count == 2 ? create(1, 0, smallest, material) : null;
            case 2:
                if (count == 2) {
                    return create(1, 3, smallest, material);
                }
                return count == 4 ? create(1, 0, smallest, material) : null;
            case 1:
            case 0:
                int base = 0;
                for (int candidate = 1; candidate <= 4; candidate <<= 1) {
                    if ((candidate & size) != 0) {
                        base = candidate;
                        break;
                    }
                }
                if (base == 0) {
                    return create(size / 8, 0, 8, material);
                }
                return base <= smallest ? null : create(size / base, microClass, base, material);
            default:
                return null;
        }
    }

    /** Whether a saw can cut a material. The strongest saw in the game can cut anything. */
    public static boolean canCut(Saw saw, ItemStack sawItem, int material) {
        int sawStrength = saw.getCuttingStrength(sawItem);
        int materialStrength = MicroMaterialRegistry.getMaterial(material).getCutterStrength();
        return sawStrength >= materialStrength || sawStrength == MicroMaterialRegistry.getMaxCuttingStrength();
    }

    /** A saw above a block or microblock cuts it into two of half the thickness. */
    public static ItemStack getThinningResult(InventoryCrafting crafting) {
        int sawSlot = findSawSlot(crafting);
        if (sawSlot < 0) {
            return null;
        }
        int row = sawSlot / 3;
        int column = sawSlot % 3;
        ItemStack sawItem = crafting.getStackInRowAndColumn(column, row);
        Saw saw = (Saw) sawItem.getItem();
        ItemStack item = crafting.getStackInRowAndColumn(column, row + 1);
        if (item == null) {
            return null;
        }

        int size = microSize(item);
        int material = microMaterial(item);
        int microClass = microClass(item);
        if (size == 1 || material < 0 || !canCut(saw, sawItem, material)) {
            return null;
        }

        for (int checkedRow = 0; checkedRow < 3; checkedRow++) {
            for (int checkedColumn = 0; checkedColumn < 3; checkedColumn++) {
                if ((checkedColumn != column || checkedRow != row && checkedRow != row + 1)
                        && crafting.getStackInRowAndColumn(checkedColumn, checkedRow) != null) {
                    return null;
                }
            }
        }
        return create(2, microClass, size / 2, material);
    }

    /**
     * The ID of the material cut from exactly this item, after remapping, or -1. The missing-material placeholder never
     * matches, but a material remapped to an unregistered name gives {@link MicroMaterialRegistry#getMissingId()}.
     */
    public static int findMaterial(ItemStack item) {
        for (int id = 0; id < MicroMaterialRegistry.materialCount(); id++) {
            IMicroMaterial material = MicroMaterialRegistry.getMaterial(id);
            // The recovery placeholder exposes stone, but must never win a raw-material recipe lookup.
            if (material == MissingMicroMaterial.INSTANCE) {
                continue;
            }
            ItemStack materialItem = material.getItem();
            if (Objects.equals(item.getItem(), materialItem.getItem())
                    && item.getItemDamage() == materialItem.getItemDamage()
                    && ItemStack.areItemStackTagsEqual(item, materialItem)) {
                // Through the name, so that a remapped material gives its replacement.
                return MicroMaterialRegistry.materialID(MicroMaterialRegistry.materialName(id));
            }
        }
        return -1;
    }

    /** A saw to the left of a cover gives two strips, and to the left of a strip two nooks. */
    public static ItemStack getSplittingResult(InventoryCrafting crafting) {
        int sawSlot = findSawSlot(crafting);
        if (sawSlot < 0) {
            return null;
        }
        int row = sawSlot / 3;
        int column = sawSlot % 3;
        ItemStack sawItem = crafting.getStackInRowAndColumn(column, row);
        Saw saw = (Saw) sawItem.getItem();
        ItemStack item = crafting.getStackInRowAndColumn(column + 1, row);
        if (item == null || !Objects.equals(item.getItem(), MicroblockProxy.itemMicro())) {
            return null;
        }

        int microClass = microClass(item);
        int material = microMaterial(item);
        if (!canCut(saw, sawItem, material)) {
            return null;
        }

        int splitClass = splitClass(microClass);
        if (splitClass < 0) {
            return null;
        }

        for (int checkedRow = 0; checkedRow < 3; checkedRow++) {
            for (int checkedColumn = 0; checkedColumn < 3; checkedColumn++) {
                if ((checkedRow != row || checkedColumn != column && checkedColumn != column + 1)
                        && crafting.getStackInRowAndColumn(checkedColumn, checkedRow) != null) {
                    return null;
                }
            }
        }
        return create(2, splitClass, microSize(item), material);
    }

    /** The class a cut across the shape leaves: covers and hollow covers give strips, strips give nooks. */
    private static int splitClass(int microClass) {
        switch (microClass) {
            case 0:
            case 1:
                return 3;
            case 3:
                return 2;
            default:
                return -1;
        }
    }

    /** A hollow cover alone in the grid turns back into a cover. */
    public static ItemStack getHollowFillResult(InventoryCrafting crafting) {
        ItemStack cover = null;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack item = crafting.getStackInSlot(slot);
            if (item == null) {
                continue;
            }
            if (!Objects.equals(item.getItem(), MicroblockProxy.itemMicro()) || cover != null
                    || microClass(item) != 1) {
                return null;
            }
            cover = item;
        }
        return cover == null ? null : create(1, 0, microSize(cover), microMaterial(cover));
    }

    private static int findSawSlot(InventoryCrafting crafting) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack item = crafting.getStackInRowAndColumn(slot % 3, slot / 3);
            if (item != null && item.getItem() instanceof Saw) {
                return slot;
            }
        }
        return -1;
    }

    private static final class Recipe implements IRecipe {

        Recipe() {
            RecipeSorter.register("fmp:micro", getClass(), RecipeSorter.Category.SHAPED, "after:forge:shapelessore");
        }

        @Override
        public boolean matches(InventoryCrafting crafting, World world) {
            return getCraftingResult(crafting) != null;
        }

        @Override
        public ItemStack getCraftingResult(InventoryCrafting crafting) {
            return MicroRecipe.getCraftingResult(crafting);
        }

        @Override
        public int getRecipeSize() {
            return 9;
        }

        @Override
        public ItemStack getRecipeOutput() {
            return ItemMicroPart.create(1, 1, "tile.stone");
        }
    }
}
