# Recipes for every microblock material

[API index](../API.md)

Implement `IMicroMaterialRecipe` for a crafting table recipe that takes any microblock material, such as covers around a
block. One recipe then covers every material, and FMP shows it on its Microblock Crafting page in NEI. Your mod needs no
NEI code for it. Since FMP 2.1.1.

It is an `IRecipe` with one more method, the grid for a given material:

```java
@Override
public ItemStack[] getMaterialGrid(int material) {
    ItemStack[] grid = new ItemStack[9];
    for (int slot = 0; slot < grid.length; slot++) {
        grid[slot] = slot == CENTER ? new ItemStack(Blocks.wool, 1, OreDictionary.WILDCARD_VALUE)
                : ItemMicroPart.create(COVER, material);
    }
    return grid;
}
```

The [compiling example](../../src/functionalTest/java/codechicken/multipart/examples/MaterialRecipeExample.java) is the
whole recipe. Register it like every other recipe, with `GameRegistry.addRecipe` and a `RecipeSorter` entry.

## Contract

- **Grid:** nine slots, row by row, null where empty. Fill the same slots for every material. Return null for a material
  that the recipe does not take. FMP copies the stacks.
- **Result:** `getCraftingResult` must accept the grid, or NEI does not show the recipe for that material. Name the
  material in the result's `mat` string tag, as microblock items do. NEI needs it to find the recipe of an item.
- **Same for every material:** an ingredient that does not change, such as the wool above, may have
  `OreDictionary.WILDCARD_VALUE` as its damage. FMP replaces it with 0 when it asks for the result.
- **Material IDs:** the argument is a numeric ID of the current map, see [material enumeration](MATERIAL_ENUMERATION.md).
  Do not store it, or grids made from it.
- **Threads:** NEI may call both methods outside the client thread. Do not change shared state in them.

## What NEI shows

| Lookup | Recipes |
| --- | --- |
| Recipe of an item with a `mat` tag | The ones that make it, in its material |
| Usage of a microblock, or of a block that is a material | The ones that use it, in its material |
| Usage of an ingredient that is the same for every material | The ones that use it, cycling through the materials |
| The arrow on the page | All of them, cycling through the materials |

## Older FMP versions

The interface does not exist before 2.1.1, and a class that implements it fails to load there. Declare
`ForgeMultipart@[2.1.1,)`, or only load that class after checking the version.
