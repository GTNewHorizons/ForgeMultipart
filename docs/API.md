# ForgeMultipart Java API

Start here when integrating with ForgeMultipart for **Minecraft 1.7.10 / Forge**. The Java API first shipped in
**FMP 2.0.0**; depend on that release or later (`com.github.GTNewHorizons:ForgeMultipart:2.0.0:dev`) and declare
`ForgeMultipart@[2.0.0,)`. Source Javadocs are packaged with the sources artifact.

FMP is plain Java, and consumers need no Scala types or Scala library to use it. A Scala-authored mod can adopt the
Java API without converting the rest of its code to Java.

Every guide links a compiling example. `./gradlew compileJavaApiExamples` (also run by `check`) compiles all of them
as Java 8 against the packaged dev jar with no `scala-*` library on the classpath, so a documented example that
needs Scala fails the build. Add new documented examples to the test or functional-test `examples` packages.

**Rebuilding a mod written for FMP 1.7.x? Read the [release notes](RELEASE_NOTES.md) first.** 2.1.0 removed the old Scala
API, and recompiling has three classes of break; the trait-composition one compiles cleanly and changes behavior at
runtime. The [consumer migration checklist](api/MIGRATION_CHECKLIST.md) carries a source change through runtime
validation, release and target-pack adoption.

## Direct calls and optional integration

Use direct typed public calls, not reflection or private-field mixins. Reuse existing entry points where they cover
the task. For optional support, isolate FMP-typed code in a compatibility class loaded only after mod-presence and
supported-version checks; test absent and present mod loading.

## Choose a guide

| Task | API and guide |
| --- | --- |
| Define, place, persist, synchronize and remove a custom part | `TMultiPart`, `canPlacePart`, `addPart`, `remPart` - [end-to-end custom-part lifecycle](api/CUSTOM_PARTS.md) |
| Register block converters | `registerConverter(IPartConverter)` - [registration, state ownership and committed lifecycle](api/BLOCK_CONVERTERS.md) |
| Register part factories during mod initialization | `registerPartFactory(IPartFactory2, String...)` - [factory timing, payload ownership and migration](api/PART_REGISTRATION.md) |
| Find the factory registered for a part type | `getPartFactory(String)` - [lookup ownership and Schematica reflection migration](api/FACTORY_LOOKUP.md) |
| Enumerate microblock materials by numeric ID | `materialCount()`, `materialName(int)`, `getMaterial(int)` - [material enumeration](api/MATERIAL_ENUMERATION.md) |
| Read a microblock material's block and metadata | `BlockMicroMaterial.block()`, `meta()` - [typed GuideNH query, identity and overrides](api/MATERIAL_ACCESS.md) |
| Create a microblock with the requested material and side | `MicroblockGenerator.create(MicroblockClass, int, boolean)` - [construction, material traits and GuideNH migration](api/MICROBLOCK_CREATION.md) |
| Call generated tile capabilities from Java | `TileMultipart`, `IRedstoneTile` and ordinary interfaces - [safe compilation and raw-trait pitfalls](api/TILE_TRAIT_ACCESS.md) |
| Add aggregate or lifecycle behavior to generated multipart tiles | `registerTrait(marker, trait)` - [custom Java tile traits, stable capabilities and transformer constraints](api/CUSTOM_TILE_TRAITS.md) |
| Refresh slots after a stored part changes shape | `refreshPartSlots(TMultiPart)` - [ownership, equality and notification responsibilities](api/TILE_TRAIT_ACCESS.md#refreshing-a-changed-slot-mask) |
| Refresh the tile inventory after a stored part changes its inventory size | `refreshInventorySlots()` - [mapping, scope and AE2 migration](api/TILE_TRAIT_ACCESS.md#refreshing-inventory-slots) |
| Add material-specific behavior to generated microblocks | `registerTrait(String)` and `IGeneratedMaterial` - [illuminated Java extension, compilation and side contracts](api/MICROBLOCK_EXTENSIONS.md) |
| Access built-in saws and change their cutting strength | `MicroblockProxy.sawStone()` and `ItemSaw.setHarvestLevel(int)` - [state, rendering and Iguana migration](api/SAW_STRENGTH.md) |
| Read/index/search a tile's parts | `jPartList()` - [part collection ownership and order](api/PART_TRAVERSAL.md#collection-ownership-and-ordering) |
| Run callbacks only on parts still owned by the tile | `forEachPart(Consumer)` - [callback and override behavior](api/PART_TRAVERSAL.md#callback-behavior) |
| Rebuild parts on an already prepared composite tile | `loadPartList(Collection)` - [part loading](api/PART_LOADING.md) |
| Select client/server tile capabilities before preparing state and loading | `MultipartGenerator.generateCompositeTile(TileEntity, Iterable, boolean)` - [staged generation and reflection migration](api/COMPOSITE_GENERATION.md) |
| Build and render an uninstalled client tile from saved multipart NBT | `MultipartHelper.createPreviewTileFromNBT(World, NBTTagCompound)` - [client preview lifecycle and reflection migration](api/CLIENT_PREVIEW.md) |
| Assign stored parts during reconstruction, without binding or notifications | `setPartList(List)` - [storage assignment](api/PART_LOADING.md#storage-assignment) |
| Test a candidate against a selected collection of parts | `testOcclusion(Collection, candidate)` - [occlusion queries and generated hooks](api/OCCLUSION.md) |
| Test two groups of bounding boxes directly | `NormalOcclusionTest.testBoxes(Iterable, Iterable)` - [box-versus-box queries](api/OCCLUSION.md#box-versus-box-queries) |
| Read FMP's global render registration ID | `TileMultipart.getRenderID()` - [render-ID meaning, lifecycle and setter](api/RENDER_ID.md) |
| Find which part a ray-trace hit struck | `BlockMultipart.hitPartIndex(MovingObjectPosition)` - [index meaning, staleness and GT5U migration](api/HIT_PART.md) |
| Inspect an existing tile or converted placeholder with a named result | `getOrConvertTileResult(World, BlockCoord)` - [conversion outcomes and placement lifecycle](api/TILE_CONVERSION.md) |
| Add or remap multipart button attachment orientations | `ButtonPart.setOrientation(int, ForgeDirection)` - [metadata, face mapping and Et Futurum migration](api/BUTTON_ORIENTATIONS.md) |
| Read a custom button's orientation metadata from its attachment face | `ButtonPart.metaForSide(int)` - [live inverse lookup and ProjectRed migration](api/BUTTON_ORIENTATIONS.md#reading-orientation-metadata) |

Each guide explains ownership, lifecycle, replacements for removed members and limitations. The loading/setter APIs are
advanced reconstruction operations; ordinary placement and removal should use the existing world APIs below.

## Existing Java entry points

These have no guide of their own. The links lead to their source and Javadocs.

| Area | Starting points |
| --- | --- |
| Construct a server composite tile from parts, or restore saved multipart NBT | [MultipartHelper](../src/main/java/codechicken/multipart/MultipartHelper.java): `createTileFromParts(Iterable)`, `createTileFromNBT(World, NBTTagCompound)` |
| Register microblock materials | [MicroMaterialRegistry](../src/main/java/codechicken/microblock/MicroMaterialRegistry.java) and [BlockMicroMaterial](../src/main/java/codechicken/microblock/BlockMicroMaterial.java) |
| Register generated tile traits or pass-through interfaces | [MultipartGenerator](../src/main/java/codechicken/multipart/MultipartGenerator.java) (`registerPassThroughInterface(String)` for an interface a part implements that the tile should expose, e.g. WR-CBE's wireless interfaces); see [custom tile-trait authoring](api/CUSTOM_TILE_TRAITS.md) and [safe capability access](api/TILE_TRAIT_ACCESS.md) |
| Register a block/metadata microblock material under its default or an explicit name | [BlockMicroMaterial](../src/main/java/codechicken/microblock/BlockMicroMaterial.java): `createAndRegister(Block, int)`, `createAndRegister(Block, int, String)`. The name is the saved material ID: keep it stable, or existing microblocks lose their material |
| Read a block material's icons for custom client rendering | [BlockMicroMaterial](../src/main/java/codechicken/microblock/BlockMicroMaterial.java): `icont()` returns the per-side `MultiIconTransformation`; [GrassMicroMaterial](../src/main/java/codechicken/microblock/GrassMicroMaterial.java): `sideIconT()` returns the tinted grass side overlay. Client-only: both are filled by `loadIcons()` during the texture stitch. On a dedicated server `sideIconT()` returns null, but `icont()` and `icont_$eq` throw `NoSuchFieldError` because Forge strips their client-only backing fields. The first `icont()` read after a stitch re-resolves the block's icons; icons assigned with `icont_$eq` are kept as-is (UtilitiesInExcess's sphere renderer) |
| Restore a server tile from saved multipart NBT without touching the loading world | [TileMultipart](../src/main/java/codechicken/multipart/TileMultipart.java): `createFromNBT(NBTTagCompound)`. Same as `MultipartHelper.createTileFromNBT(World, tag)` except that the helper also sets `MultipartSaveLoad.loadingWorld` first; use the helper when parts read that world in `load` |
| Read the world whose multipart NBT is being loaded, from a part's `load(NBTTagCompound)` | [MultipartSaveLoad](../src/main/java/codechicken/multipart/handler/MultipartSaveLoad.java): static `loadingWorld()`. FMP sets it before loading a chunk's multipart tiles and in `createTileFromNBT`; the part isn't bound to a tile yet. It isn't cleared afterwards, so read it only during FMP-driven loading (ProjectRed's gate timers) |
| Get FMP's block and microblock item | [MultipartProxy](../src/main/java/codechicken/multipart/handler/MultipartProxy.java): static `block()`; [MicroblockProxy](../src/main/java/codechicken/microblock/handler/MicroblockProxy.java): static `itemMicro()` (saws: see [saw strength](api/SAW_STRENGTH.md)) |
| Pick and highlight a face-placement slot for a custom face part | [FacePlacementGrid](../src/main/java/codechicken/microblock/FacePlacementGrid.java): static `getHitSlot(Vector3, int)` and client-only `render(Vector3, int)` (ProjectBlue's control panel) |
| Build a cuboid part, or a vanilla-style metadata part | Extend [JCuboidPart](../src/main/java/codechicken/multipart/JCuboidPart.java) (subparts, collision boxes and breaking render from `getBounds`), or [McMetaPart](../src/main/java/codechicken/multipart/minecraft/McMetaPart.java) / [McSidedMetaPart](../src/main/java/codechicken/multipart/minecraft/McSidedMetaPart.java) |
| Make a custom multipart torch | Extend [TorchPart](../src/main/java/codechicken/multipart/minecraft/TorchPart.java) through its no-argument (factory) and `(int meta)` (placement/conversion) constructors; override `getType()` (and `getBlock()` if it isn't the vanilla torch) and register your own factory for that ID. Metadata save/load and description bytes come from `McMetaPart`; write your own fields after calling `super`. Read the public `TorchPart.sideMetaMap` (attachment face → metadata, use `side ^ 1` for a clicked face) to pick the placement metadata, as FMP's own `TorchPart.placement` does; treat it as read-only because FMP shares it (Chisel's torches) |
| Shrink a part's render bounds around neighbouring microblocks | Implement [JMicroShrinkRender](../src/main/java/codechicken/microblock/JMicroShrinkRender.java) (`getPriorityClass`, `getSlot`, `getSize`, `isTransparent`, `getBounds`) and call the static [MicroOcclusion](../src/main/java/codechicken/microblock/MicroOcclusion.java)`.recalcBounds(part, renderBounds)` when neighbours change, with the part bound to its tile; it shrinks `renderBounds` in place against the microblocks in the tile's slots and returns the shrink mask (WR-CBE's base plates) |
| Read the standard bounds of a microblock shape | Static [FaceMicroClass](../src/main/java/codechicken/microblock/FaceMicroClass.java)`.aBounds()` and the matching getters on `CornerMicroClass`, `EdgeMicroClass` and `PostMicroClass`; call the getter, then index the array (`aBounds()[0x10 \| side]`) |
| Query redstone power and connections through a part's side | Static [RedstoneInteractions](../src/main/java/codechicken/multipart/RedstoneInteractions.java)`.getPowerTo(TMultiPart, int)` / `getPowerTo(World, x, y, z, side, mask)` and `connectionMask(TMultiPart, int)` (ProjectRed, WR-CBE) |
| Emit display particles, or expose masked redstone connections | Implement [IRandomDisplayTick](../src/main/java/codechicken/multipart/IRandomDisplayTick.java) or [IMaskedRedstonePart](../src/main/java/codechicken/multipart/IMaskedRedstonePart.java) on the part |
| Test whether a part is a microblock | `instanceof` [Microblock](../src/main/java/codechicken/microblock/Microblock.java), which every built-in shape extends. Prefer it to the [CommonMicroblock](../src/main/java/codechicken/microblock/CommonMicroblock.java) interface unless you need `getSlot()`; post microblocks do not implement that one |

API examples use only Java 8 language and library features, so any consumer can copy them.

## Supported API and internal hooks

Public visibility alone does not make a method a consumer entry point. Source Javadocs mark the following audited implementation hooks **Internal FMP**; keep
consumer code on the public operations in the right column. Trait callbacks and generated overrides still run.

| Internal hooks | Consumer operation or responsibility |
| --- | --- |
| `TileMultipart.addPart_impl`, `addPart_do`, `writeAddPart` | Place through `TileMultipart.addPart(world, pos, part)`; use [part loading](api/PART_LOADING.md) for prepared reconstruction |
| `TileMultipart.remPart_impl` | Remove through `tile.remPart(part)` on the server and retain the returned tile |
| `TileMultipart.partAdded`, `partRemoved` | Lifecycle callbacks for trait overrides; callers use placement/removal APIs |
| `TileMultipart.from`, `copyFrom`, `loadFrom`, `setValid` | FMP composite transitions; use [staged generation](api/COMPOSITE_GENERATION.md) and [loading](api/PART_LOADING.md) for consumer reconstruction |
| `MicroMaterialRegistry.setupIDMap`, `calcMaxCuttingStrength` | FMP initializes IDs and cutting strength; register materials at initialization and read the resulting values |
| `MicroMaterialRegistry.loadIcons` | FMP dispatches client texture callbacks; override the supported `IMicroMaterial.loadIcons()` material callback |
| `MicroMaterialRegistry.writeIDMap`, `readIDMap` | FMP's whole-map handshake; part packets use `writeMaterialID` / `readMaterialID` for individual IDs |

This is a bounded consumer audit, not a claim that every other public member is a supported API. See
[TileMultipart's Javadocs](../src/main/java/codechicken/multipart/TileMultipart.java)
and [registry Javadocs](../src/main/java/codechicken/microblock/MicroMaterialRegistry.java) for method-specific details.

Four advanced methods remain supported because consumers use them directly:

- **`bindPart(part)`** updates capability caches through generated overrides. It does not insert the part, change
  its tile binding or perform placement/notifications. A repeated call does not clear obsolete slots
  and may append entries in other trait caches. Use `refreshPartSlots` after a slot-mask change; full reconstruction
  uses `loadPartList`.
- **`refreshPartSlots(part)`** updates the slots of a stored part whose mask changed (OpenComputers' prints). Generated
  slotted tiles clear equal cached entries and invoke the virtual bind chain once; base tiles do nothing. It leaves
  ownership, storage, validation and notifications to the caller. See the [slot-refresh
  contract](api/TILE_TRAIT_ACCESS.md#refreshing-a-changed-slot-mask).
- **`refreshInventorySlots()`** follows a stored part's inventory size change (AE2's cable parts). Generated inventory
  tiles recompute their flattened slot mapping from the inventories they already track; other tiles do nothing. It
  does not bind parts or notify. See [refreshing inventory slots](api/TILE_TRAIT_ACCESS.md#refreshing-inventory-slots).
- **`internalPartChange(part)`** sends local `onPartChanged` callbacks through `forEachPart`. The base
  traversal captures list order, visits only parts still bound to the receiving tile, and excludes parts equal to the
  changed part using `part.equals(p)`. Null broadcasts to all eligible parts. Detached or transferred parts are skipped.
  Callback failures stop traversal and propagate. ProjectRed deliberately handles dirty state,
  packets and external neighbors separately; this method does none of those. `notifyPartChange` also performs world
  update/neighbor/lighting notifications when needed.

The [consumer audit](migration/COMPATIBILITY.md#api-boundary-audit) records the checked source calls.

## Project status

| Need | Document |
| --- | --- |
| What was removed, and what replaces it? | [Release notes](RELEASE_NOTES.md) |
| What comes next? | [Migration status](migration/README.md) |
| Which mod adopted which replacement? | [Consumer adoption ledger](migration/COMPATIBILITY.md#java-api-adoption-ledger) |
| Which binary names, reflective lookups and runtime contracts must survive? | [ABI inventory and consumer audit](migration/COMPATIBILITY.md) |
| What has been tested and what still needs a client/pack run? | [Migration status](migration/README.md), [manual release checks](migration/MANUAL_CHECKS.md) |
| What limits FMP's own source and generated traits? | [Build boundaries](migration/MAINTAINERS.md#build-and-runtime-boundaries), [mixin compiler constraints](migration/MAINTAINERS.md#mixin-compiler-constraints) |
