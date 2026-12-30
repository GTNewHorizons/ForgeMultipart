# Release notes

For mod authors who depend on ForgeMultipart (FMP).

- [2.1.2](#212---nei-recipe-page): a recipe page in NEI, open to other mods.
- [2.1.0](#210---scala-removed): the Scala-shaped API is gone.
- [2.0.0](#200---the-java-port): the Java port, and what breaks when you rebuild an older integration.

# 2.1.2 - NEI recipe page

- **NEI:** a Microblock Crafting page shows how to cut and glue microblocks. While Extra Utilities is installed, its own
  page shows them instead.
- **`IMicroMaterialRecipe`:** [recipes that take any microblock material](api/MATERIAL_RECIPES.md). FMP's NEI page shows
  those of every mod.

# 2.1.0 - Scala removed

**This release breaks the old Scala binary API, although the version is a minor one.** FMP is now plain Java. The
Scala types, `X$` companion objects and `$class` helpers that 2.0.x kept for old jars are removed.

**If you migrated to the [Java API](API.md) in 2.0.x, there is usually nothing to do.** The exceptions are the static
forwarders and changed types listed below. A jar that still links the old API
fails with `NoSuchMethodError` or `NoClassDefFoundError`.

Who is affected: a scan of the mod jars in GTNH daily `2026-12-21+910` found one mod still linking
Scala types, Extra Utilities 1.2.12. What it needs is [kept for now](#kept-for-extra-utilities). Every
other FMP reference in that pack resolves against 2.1.0, checked on each build by `AbiResolutionTest`. A pack
also needs Schematica `1.13.5-GTNH` or newer, the first release that uses the Java API.

## Removed, and what to use instead

| Removed | Use |
| --- | --- |
| `X$.MODULE$.method(...)` on any companion object | The static method on `X`, for example `MultipartGenerator.generateCompositeTile`, `MicroblockGenerator.create`, `MicroblockProxy.sawStone()`, `MultiPartRegistry.registerConverter` |
| A companion passed as an object, for example `FacePlacement$.MODULE$` or `MissingMicroMaterial$.MODULE$` | `X.INSTANCE`, on the placements, placement grids, shape classes, `MissingMicroMaterial`, `MicroRecipe` and the item renderers |
| Trait helpers such as `TCuboidPart$class`, `TNormalOcclusion$class`, `TFacePart$class` | The interface default, or the forwarders in [trait composition](#2-silent-behavior-changes-recompiled-scala-trait-composition) |
| `MultiPartRegistry.registerParts(IPartFactory2, Seq)` and `registerParts(Function2, Seq)` | [`registerPartFactory(IPartFactory2, String...)`](api/PART_REGISTRATION.md) |
| The private Scala map `MultiPartRegistry$.…$$typeMap` | [`MultiPartRegistry.getPartFactory(String)`](api/FACTORY_LOOKUP.md) |
| `TileMultipart.partList_$eq(Seq)`, `loadParts(scala.collection.Iterable)` | [`setPartList(List)`, `loadPartList(Collection)`](api/PART_LOADING.md) |
| `TileMultipart.operate(Function1)` | [`forEachPart(Consumer)`](api/PART_TRAVERSAL.md), which is now also the hook to override |
| `TileMultipart.occlusionTest(Seq, TMultiPart)` | [`testOcclusion(Collection, TMultiPart)`](api/OCCLUSION.md) to query, `occlusionTest(List, TMultiPart)` to override |
| `TileMultipart.getOrConvertTile2(World, BlockCoord)` | [`getOrConvertTileResult(World, BlockCoord)`](api/TILE_CONVERSION.md) |
| `TileMultipart.renderID()`, `renderID_$eq(int)` | [`getRenderID()`, `setRenderID(int)`](api/RENDER_ID.md) |
| `NormalOcclusionTest.apply(Traversable, Traversable)` | [`NormalOcclusionTest.testBoxes(Iterable, Iterable)`](api/OCCLUSION.md#box-versus-box-queries) |
| `BlockMultipart.reduceMOP(MovingObjectPosition)` | [`BlockMultipart.hitPartIndex(MovingObjectPosition)`](api/HIT_PART.md) |
| `MultipartGenerator$.generateCompositeTile(TileEntity, scala.collection.Iterable, boolean)` | [`MultipartGenerator.generateCompositeTile(TileEntity, Iterable, boolean)`](api/COMPOSITE_GENERATION.md) |
| `BlockMicroMaterial.createAndRegister(Block, Seq)` | A loop over `createAndRegister(block, meta)` |
| `BlockMicroMaterial.createAndRegister(Block, Seq, String oldName)` | A loop over `createAndRegister(block, meta, BlockMicroMaterial.materialKey(block), oldName)`. **Not** the three-argument `int` overload: its last argument is the current name, not the old one, so materials would be saved under the wrong name |
| `BlockMicroMaterial.createAndRegister(Block, Seq, String name, String oldName)` | A loop over `createAndRegister(block, meta, name, oldName)` |
| `ItemMicroPartRenderer.renderItem(ItemRenderType, ItemStack, Seq)`, same on `ItemSawRenderer` | `INSTANCE.renderItem(ItemRenderType, ItemStack, Object...)` |
| `MultipartSaveLoad.loadingWorld_$eq(World)` | `MultipartSaveLoad.setLoadingWorld(World)` |
| `MultipartCompatiblity.canAddPart_$eq(Function4)` | `MultipartCompatiblity.setPlacementCheck(PlacementCheck)` |
| `channel()` and `registryChannel()` on the packet handlers | `MultipartSPH.CHANNEL` and `MicroblockSPH.CHANNEL` |
| Registering a compiled Scala trait with `registerTrait` | A [Java source trait](api/MICROBLOCK_EXTENSIONS.md). FMP rejects a Scala trait with an `IllegalArgumentException` that names it |

Removed without a replacement, because no scanned mod used them:

- `MicroRecipe.getSaw` and `splitMap`, `BlockMicroMaterial.toolClasses` and `TIInventoryTile.slotMap`
- the static setters and lifecycle methods on `MultipartProxy` and `MicroblockProxy`
- the `aBounds`, `occBounds` and `pBoxes` setters on the shape classes
- the static lifecycle methods on `MultipartMod` and `MicroblockMod`
- the classes `MultipartPH` and `MicroblockPH`

The static forwarders to instance methods are gone too. Call these on `INSTANCE` instead:

- the shape classes, for example `FaceMicroClass.getName()`; `getClassId()` and the bounds getters are still static
- `FacePlacement`, `CornerPlacement`, `EdgePlacement` and `HollowPlacement`: everything, for example
  `FacePlacement.opposite(slot, side)`
- `EdgePlacementGrid` and `CornerPlacementGrid`: `render`, `drawLines`, `getHitSlot` and `glTransformFace`
- `FacePlacementGrid`: `drawLines` and `glTransformFace`; `render` and `getHitSlot` are still static
- `MissingMicroMaterial`: everything except `key()`, which is still static
- `MicroRecipe`: `matches`, `getRecipeSize` and `getRecipeOutput`
- `ItemMicroPartRenderer`: everything except `renderHighlight`, which is still static
- `MultipartCPH`, `MultipartSPH`, `MicroblockCPH` and `MicroblockSPH`: `handlePacket`, and `handshakeRecieved` on the two
  `SPH` classes; the other methods are still static
- `MultipartEventHandler` and `MicroblockEventHandler`: everything
- `ItemSawRenderer`: everything, including the saw models from `models`, `handle`, `holder` and `blade`

## Changed types

| Member | Now |
| --- | --- |
| `MicroblockClass.baseTrait()` and `clientTrait()`, for mods that define their own shape | Return the Java trait's class name as a `String`, so that FMP can register it without loading it |
| `MicroblockPlacement.gtile()` | Returns `TileConversionResult` |
| `HollowMicroblockClient.renderHollow(...)` | Takes a `HollowCuboidRenderer` instead of a `Function5` |
| `HollowMicroClass.pBoxes()` | Returns `java.util.List[]` |
| `RedstoneInteractions.fullVanillaBlocks()`, `MultipartSaveLoad.converters()` | Return `java.util.Set` and `java.util.List` |
| `TPartialOcclusionTile.partialOcclusionTest`, `ConfigContent.handleIMC`, `MultipartSPH.onTickEnd` | Take a `java.util.List` |
| `ASMMixinFactory`, `ASMMixinCompiler` and `StackAnalyser` | Java collections, `null` instead of `Option`, varargs instead of `Seq`. `ScalaSignature` and its readers, `ByteCodeReader` and `ByteCodecs` are gone |

## Changed behavior

- **Hit data:** a multipart ray trace stores FMP's own index object in `ExtendedMOP.data` instead of a `Tuple2`. Read
  the index with `hitPartIndex`.
- **Part lists:** `jPartList()` always returns an unmodifiable list. It cannot be backed by a caller's mutable
  sequence any more.
- **Errors:** invalid internal shape and slot values, and unknown packet types, throw `IllegalArgumentException`
  instead of `scala.MatchError`.

## Kept for Extra Utilities

Extra Utilities 1.2.12 is closed source and cannot be migrated. These stay, `@Deprecated`, until it leaves the pack:

- `TileMultipart.partList()`: a Scala view of the current list. Use `jPartList()`.
- `MicroMaterialRegistry.getIdMap()`: a `Tuple2[]` copy of the ID map. Writing to it no longer changes the map; Extra
  Utilities only reads it. Use [`materialCount()`, `materialName(int)` and `getMaterial(int)`](api/MATERIAL_ENUMERATION.md).
- `MultiPartRegistry.registerParts(IPartFactory, String...)`. Use
  [`registerPartFactory(IPartFactory2, String...)`](api/PART_REGISTRATION.md).

The first two are the only code in FMP that needs the Scala library, which Forge 1.7.10 ships. `MaterialRenderHelper$`
also keeps its name for Extra Utilities, but it is an ordinary Java class.

# 2.0.0 - the Java port

FMP's implementation moved from Scala to Java. 2.0.x still linked jars compiled against 1.7.x; 2.1.0 does not. The rest
of this page is for rebuilding an integration written against the Scala version.

Recompiling can break in three ways, in descending order of how badly they fail. The
[consumer migration checklist](api/MIGRATION_CHECKLIST.md) turns them into concrete checks. Smaller behavior differences
are in the [divergence ledger](migration/DIVERGENCES.md).

## 1. Linkage errors: the generated tile traits

Six types were Scala traits, which compile to an interface plus a `$class` helper. They are now concrete Java classes
in the dev jar, and Forge's transformer rewrites them back into interfaces at load time. `javac` and `scalac` see a
class, emit `invokevirtual` or `getfield`, and the JVM then rejects it against the runtime interface.

| Type | Recompiled call fails with |
| --- | --- |
| `scalatraits.TRedstoneTile` | `IncompatibleClassChangeError` |
| `scalatraits.TSlottedTile` | `NoSuchFieldError` on `v_partMap` |
| `scalatraits.TTileChangeTile` | `IncompatibleClassChangeError` |
| `scalatraits.TFluidHandlerTile` | `IncompatibleClassChangeError` |
| `scalatraits.TRandomDisplayTickTile` | `IncompatibleClassChangeError` |
| `TileMultipartClient` | `IncompatibleClassChangeError` |

**Target the stable capability interface instead of the raw dev-jar class.** Note the package: the types that break are
in `codechicken.multipart.scalatraits`, the replacements are not.

| Instead of | Use |
| --- | --- |
| `scalatraits.TRedstoneTile.openConnections(side)` | `codechicken.multipart.IRedstoneTile.openConnections(side)` |
| casting to `scalatraits.TSlottedTile` and writing `v_partMap` | `codechicken.multipart.TileMultipart.refreshPartSlots(part)` |
| reading `scalatraits.TSlottedTile.partMap(slot)` | `codechicken.multipart.TileMultipart.partMap(slot)` |

`refreshPartSlots` clears value-equal entries from the live array and dispatches the bind chain once. Keep your own
validation and state change before the call, and your sound, notification, description and scheduling order after it.
See [stable tile capability access](api/TILE_TRAIT_ACCESS.md) for the full contract and worked examples.

## 2. Silent behavior changes: recompiled Scala trait composition

**This is the dangerous one - it compiles cleanly and does the wrong thing at runtime.**

A Java interface cannot supply a Scala trait's class supertype or its linearization. The traits below now only declare
these methods, and the ones that `TMultiPart` or `Item` already has satisfy them. So recompiling
`extends TMultiPart with TCuboidPart` silently selects `TMultiPart`'s empty methods instead of the cuboid
implementations, and your part loses its collision boxes rather than failing to build. Forward explicitly:

| Trait | What to do when recompiling |
| --- | --- |
| `TCuboidPart` | Extend `JCuboidPart`, or forward subparts, collision boxes and breaking rendering to its statics |
| `TNormalOcclusion` | Combine `NormalOcclusionTest.apply(this, other)` with the intended super chain explicitly. Audit existing `super.occlusionTest` calls: they no longer route through the old trait |
| `TIconHitEffects` | Override `addHitEffects(hit, renderer)` → `IconHitEffects.addHitEffects(this, hit, renderer)` and the two-argument `addDestroyEffects(hit, renderer)` → `IconHitEffects.addDestroyEffects(this, renderer)`. Don't override the deprecated one-argument `addDestroyEffects(renderer)`, even though the old trait did |
| `TItemMultiPart` | Forward `onItemUse` to `JItemMultiPart`; the inherited `Item` method otherwise wins |
| `TRandomUpdateTick` | Implement `onWorldJoin` as `TickScheduler.loadRandomTick(this)` |
| `TScheduledPacketPart` | Forward `read` to `TScheduledPacketPart.readMask(this, packet)` |

`TFacePart`, `TEdgePart`, `TSlottedPart`, `IRedstonePart` and `Saw` need no forwarder: `TMultiPart` and `Item` don't
declare their methods, so the interface defaults apply. Where FMP has a deprecated overload, forward the
non-deprecated one.

## 3. Compile errors: Scala source syntax

These fail loudly at build time, so they are the safe category.

- An FMP `object` used as a value becomes `X.INSTANCE` where there is one. Its methods are static on `X`, or on
  `X.INSTANCE` for the types [listed under 2.1.0](#removed-and-what-to-use-instead).
- Application sugar becomes an explicit `.apply(...)`, e.g. `NormalOcclusionTest.apply(...)`.
- `x.partList(i)` becomes `x.jPartList.get(i)`.
- Scala property assignment needs the Java method, e.g. `part.shape_$eq(...)`, `part.material_$eq(...)`.
- `operate { p => ... }` becomes `forEachPart` with a `java.util.function.Consumer`.
- The Face, Corner, Edge and Post bounds facades are Java static array getters, so they need an extra empty argument
  list before the index: `aBounds()(index)`.
- `IDWriter`'s function properties are ordinary methods: `write(MCDataOutput, int)` and `read(MCDataInput)`.
- `TileCache.map()` is a Java `Map`, `add` and `remove` return nothing, and `apply` returns null instead of `None`.
- `ControlKeyModifer.isClientPressing = x` becomes `setClientPressing(x)`, and `map()` is a Java `Map`.
- `ControlKeyHandler.wasPressed` becomes `ControlKeyHandler.INSTANCE.wasPressed()`.
- The `logger` of the `codechicken.multipart` and `codechicken.microblock` package objects is now
  `MultipartProxy.logger()` and `MicroblockProxy.logger()`.

# Adopting the Java API

You do not have to convert your mod to Java. A Scala mod can call the Java surface directly, and the documented
entry points compile with no Scala on the classpath. Start at the [Java API index](API.md).

Direct typed calls are the intended end state, not reflection. For optional integration, isolate FMP-typed code in a
compatibility class loaded only after mod-presence and version checks, and test both the absent and present cases.

The documented Java surface is what later releases keep: `jPartList`, `forEachPart`, `registerPartFactory`,
`refreshPartSlots`, `IRedstoneTile` and the other entries in the index. A raw dev-jar class such as
`scalatraits.TRedstoneTile` is never the right target, even when a failing rebuild seems to suggest it.
