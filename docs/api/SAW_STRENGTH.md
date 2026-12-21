# Saw cutting strength

[Java API index](../API.md)

`ItemSaw.setHarvestLevel(int)` changes an existing FMP saw's cutting strength without reflection. The value is read
by `harvestLevel()`, `getCuttingStrength(ItemStack)` and `getMaxCuttingStrength()`, so recipes and FMP's 3D saw
renderer observe the same updated tier.

IguanaTweaksTConstruct remaps saws this way:

```java
ItemSaw saw = (ItemSaw) item;
int oldStrength = saw.harvestLevel();
int updatedStrength = HarvestLevelTweaks.getUpdatedHarvestLevel(oldStrength);
saw.setHarvestLevel(updatedStrength);
```

The [compiling example](../../src/test/java/codechicken/microblock/examples/SawStrengthExample.java) contains the
setter call.

The three built-in saws and the renderer mode are static on `MicroblockProxy`:

```java
Item stoneSaw = MicroblockProxy.sawStone();
Item ironSaw = MicroblockProxy.sawIron();
Item diamondSaw = MicroblockProxy.sawDiamond();
if (!MicroblockProxy.useSawIcons()) {
    // Register the existing 3D saw renderers.
}
```

## State and lifecycle

The setter changes only cutting strength. It does not recalculate the saw's durability or alter existing item-stack
damage. The integer is intentionally unrestricted, like the constructor; the consumer owns its tier mapping.

FMP calculates `MicroMaterialRegistry.getMaxCuttingStrength()` during ForgeMicroblock post-initialization and, since
FMP 2.0.1, again on `FMLLoadCompleteEvent`, after every mod's post-init. With 2.0.1 or later, startup integrations that
add or relevel saws only have to finish within their own post-init (Iguana's `after:*` post-init qualifies); depend on
`ForgeMultipart@[2.0.1,)` when relying on this. FMP 2.0.0 calculates it only in its own post-init. Don't add
`before:ForgeMicroblock` for this: combined with `after:*` it makes FML's mod sorter fail with a
`ModSortingException`. `MicroRecipe.canCut` is the only reader of the cached maximum and only runs when crafting. Call
the setter on the main initialization thread, before recipes can be used.

The method is specific to `ItemSaw`. Other `Saw` implementations may derive strength from each `ItemStack` and do
not promise mutable global strength.

## Private field

The private `harvestLevel: int` field stays for older Iguana releases that write it by reflection. The setter and that
reflection update the same storage. Use the public getter and setter.
