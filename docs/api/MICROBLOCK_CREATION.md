# Creating and recreating microblocks

[Java API index](../API.md)

Use `MicroblockGenerator.create(MicroblockClass, int material, boolean client)`.

```java
Microblock part = MicroblockGenerator.create(microClass, materialId, client);
```

`microClass.create(client, materialId)` uses the same generator; note its different parameter order. To find a factory
by part type, use [registered factory lookup](FACTORY_LOOKUP.md) and verify that it is a `MicroblockClass`.

## Construction and ownership

Creation chooses the factory's base trait and, for the client path, its client trait. It then resolves the material
from the active numeric ID map and invokes `IGeneratedMaterial.addTraits` when implemented. Finally it constructs a
fresh instance of the resulting generated class with the material ID as its constructor argument. Generated classes
are cached; part instances are not reused. Trait initializers execute during construction.

The generator does not copy an existing part, assign a requested shape, load NBT, bind the part or install a tile.
Stock face microblocks begin with shape zero, which is not a completed placement shape. Restore shape/NBT before
using geometry or rendering and before [preparing/loading a composite tile](COMPOSITE_GENERATION.md).

Resolve the intended material before construction. A later `part.load(tag)` or `material_$eq` updates stored material
but does not regenerate the class's material traits. For NBT reconstruction, resolve `tag.getString("material")`,
create the correctly sided part with that ID, then call `load(tag)`. Ordinary `MultiPartRegistry.loadPart` selects the
server/NBT path. The complete [client preview helper](CLIENT_PREVIEW.md) selects the registered factory's preview path
and performs the remaining tile reconstruction.

Call after factory/trait registration and material-map initialization, on the initialization/game thread. Numeric IDs
belong to the active map and may change across sessions or a multiplayer handshake; persist material names, not IDs.
See [material enumeration and ownership](MATERIAL_ENUMERATION.md). Invalid/unresolved IDs, null factories, callback
exceptions and constructor failures propagate; there is no new fallback or rollback.

## Material-provided traits

`IGeneratedMaterial.addTraits(BitSet, MicroblockClass, boolean)` receives the exact factory and side supplied by the
caller. Its borrowed mutable bit set already contains the selected base/client traits. Add registered trait IDs;
do not remove required traits. The generator consumes the modified set immediately after the callback.

Do not retain the set or recursively call this generator from the callback: the next creation on that thread clears
and reuses it. On failure, already-performed callback side effects and scratch mutations remain; a later creation
clears scratch again. Thread-local scratch does not make registry changes or the complete generator thread-safe.

To write such a trait, see the [illuminated microblock extension](MICROBLOCK_EXTENSIONS.md).

## Promoting a part to its client variant

Preview reconstruction should use the complete [client preview helper](CLIENT_PREVIEW.md). The direct generator is for
code that specifically needs to create or transform one unbound microblock, as GuideNH does. 2.1.0 removed the
`MicroblockGenerator$` companion; the static method has the same parameters.

GuideNH's promotion recreates the source family and material on the client, then copies the encoded shape byte.
The [compiling Java example](../../src/functionalTest/java/codechicken/multipart/examples/MicroblockCreationExample.java)
implements that core-data policy by copying the raw byte with `shape_$eq(source.shape())`, preserving all eight
shape bits for every microblock family. `shape()` returns the complete byte; `getSize()` is its high nibble and
`getShape()` the stored low nibble. The example leaves source bindings untouched and returns an unbound replacement.
It is not a clone of arbitrary custom-part state or a shape-validity check.

Do not copy a shape with `setShape(getSize(), getShape())`. Its `slot` argument is the absolute `PartMap` slot (the value
`getSlot()` returns), not the stored nibble. Corner and edge microblocks (nooks and strips) override `setShape` to
subtract their slot offset (7 and 15), so that round trip corrupts them. Faces, hollow covers and posts use the base
encoding (posts store an axis index, not a `PartMap` slot), which hides the mistake.

The example captures factory, material and shape before construction. GuideNH reads the source shape after creation;
material callbacks can have side effects, so that ordering can copy a callback-modified value.

`shape_$eq` is the public virtual shape setter. Do not copy the source tile binding to the new part.

## Side limits

Use `client=true` on the physical client for client variants. Unlike generating a client tile container, client
microblock construction cannot run on a dedicated server: Forge strips `MicroblockClass.clientTrait()`.
The side parameter selects traits; it does not infer a world side or bypass Forge's side-only filtering.
