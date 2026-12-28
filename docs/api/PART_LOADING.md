# Loading and assigning multipart parts from Java

[API index](../API.md)

`TileMultipart.loadPartList(Collection<TMultiPart>)` and `setPartList(List<TMultiPart>)` are reconstruction operations,
not normal placement/removal. Use `TileMultipart.addPart` / `remPart` for world
changes. Use `MultipartHelper.createTileFromParts(Iterable<TMultiPart>)` to construct a new server composite tile; the
loader itself does not choose traits, promote a tile or install it in the world.

For separate client/server generation before world/NBT setup and loading, use the
[staged composite-generation API](COMPOSITE_GENERATION.md).
For an uninstalled client tile reconstructed from saved multipart NBT, use the complete
[client preview helper](CLIENT_PREVIEW.md) instead of assembling these steps.

## Loading a prepared tile

To rebuild a tile using its existing parts, capture them before the loader clears the tile:

```java
public static void reloadParts(TileMultipart tile) {
    List<TMultiPart> parts = new ArrayList<>(tile.jPartList());
    tile.loadPartList(parts);
}
```

For a supplied collection, call `preparedTile.loadPartList(parts)`. The tile must already have all capabilities required
by those parts. An arbitrary `new TileMultipart()` does not acquire slot, inventory or other generated traits by loading.

The default implementation:

1. Calls the virtual `clearParts()` hook to clear stored parts and trait caches that implement that hook.
2. Reads the supplied collection in its iteration order. For each part, appends it to stored state, calls `bindPart`,
   then `part.bind(tile)`, and enables ticking if needed. It retains the existing 250-part limit.
3. With a client world, visits bound parts through `forEachPart` to call `onWorldJoin`.
4. With either kind of world, calls `notifyPartChange(null)`, which notifies parts, marks the block for update,
   notifies neighboring blocks and recalculates lighting. Without a world, neither world step runs.

Loading does not call `onAdded`, call old parts' removal/separation callbacks, unbind old parts, reset an already-set
ticking flag, check occlusion/duplicates, or send a complete multipart description packet. It is not a general live-tile
replacement transaction. Reconstruction callers remain responsible for their world/position setup, render updates,
tile notifications and any full description synchronization required by their existing flow.

The Java collection is viewed during the call, not copied first. Its iterator determines the order and mutation
behavior; do not structurally modify it from callbacks. Replacing a pending list entry during a binding callback can
change which part is loaded next. After loading, the stored list does not track later edits
to the input collection. Part objects remain shared.

Call on the game thread. Failures propagate without rollback: clearing happens before iteration, and each part is
published before binding. A null collection fails after clearing; a null part can remain in partially loaded storage
before binding fails. A callback exception likewise leaves changes already performed. Supply valid parts rather than
using these failures to validate a proposed live-world change.

## Storage assignment

`preparedTile.setPartList(parts)` stores a shallow, unmodifiable copy of the list. It preserves order,
duplicates, null entries and object identities. Editing the original list later does not alter the stored one; parts
themselves are not copied.

The setter performs storage assignment only. It does not bind parts, rebuild slot/inventory/render caches, update
ticking, validate parts or notify anything. Use it only where a
reconstruction flow specifically needs to stage stored state before its separate loading/binding step.

A null list leaves the tile without one. The generated client render-cache code handles that; most ordinary part
queries do not. Use an empty list for ordinary empty storage.

Both operations appear in the [compiling Java example](../../src/test/java/codechicken/multipart/examples/PartLoadingExample.java).
Its staging method illustrates assignment only, not a complete tile-promotion procedure.

## Overrides

Both methods are virtual, and `loadPartList` is what FMP's own reconstruction calls. Preview integrations should use the
[client preview helper](CLIENT_PREVIEW.md) instead of these steps.
