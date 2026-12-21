# Downstream compatibility: ABI inventory and consumer audit

What the mods of the GTNH pack link in ForgeMultipart, and what behavior they expect from it. Read this before changing
a public member, saved data or packets.

- **Part 1, the ABI inventory**, answers "what must still link?" It comes from a scan of every mod jar in a real pack.
- **Part 2, the consumer audit**, answers "what do real consumers expect after they have linked?" It comes from their
  source.

The migration from the Scala API is closed: 2.1.0 removed it. The inventory of the old Scala surface (`$class` helpers,
`MODULE$` companions, Scala-typed descriptors and older GuideNH reflection) is in this file's history; see it at tag
`2.0.3`. Removed members and their replacements are in the [release notes](../RELEASE_NOTES.md), behavior differences
in the [divergence ledger](DIVERGENCES.md).

# Part 1 - Downstream ABI inventory

Method: constant-pool scan of every mod jar in a real pack, not a source search. Bytecode is the only oracle that
covers reflection strings, closed-source consumers, and mods whose published source does not match their release jar.

Current scan: GTNH daily `2026-12-19+899`, 243 mod jars, FMP itself excluded, with Schematica replaced by a build of its
merged but unreleased migration. Reproduce with:

```
java tools/AbiScan.java <instance>/.minecraft/mods ForgeMultipart
```

`AbiResolutionTest` resolves every row of the frozen result, `src/test/fixtures/abi/gtnh-daily-899-consumers.txt`,
against the compiled classes on each build. The older `2.9.0-RC-2` and `+678` files are kept for row history.

## Totals

| Category | `+678` | `2.9.0-RC-2` | `+899` |
| --- | ---: | ---: | ---: |
| Consumer jars | 27 | 28 | 26 |
| Types extended or implemented downstream | 35 | 35 | 36 |
| Referenced members with exact descriptors | 255 | 268 | 230 |
| Other referenced types | 76 | 80 | 62 |
| Reflective string constants | 20 | 9 | 3 |

## Consumers by weight

Ranked by number of classes in the jar that touch `codechicken/multipart` or `codechicken/microblock`.

| Classes | Jar |
| ---: | --- |
| 146 | ProjRed-4.13.6-GTNH |
| 38 | extrautilities-1.2.12 |
| 18 | OpenComputers-1.13.5-GTNH, ProjectBlue-1.3.3-GTNH |
| 9 | appliedenergistics2-1.0.27 |
| 7 | buildcraft-compat-7.2.0 |
| 6 | ForgeRelocationFMP-0.3.1 |
| 5 | gregtech-5.09.55.88 |
| 4 | Schematica (migrated build), ThaumicTinkerer-2.13.8, WR-CBE-1.8.4, chisel-2.18.6-GTNH |
| 3 | IguanaTweaksTConstruct-2.8.1, WitchingGadgets-1.9.7-GTNH, guidenh-1.4.16 |
| 2 | BloodArsenal-1.6.0, Botania-1.14.5-GTNH, Galacticraft-3.5.7-GTNH, Waila-1.20.4, etfuturum-2.7.10-GTNH, matter-manipulator-0.2.12-GTNH |
| 1 | BiomesOPlenty, BloodMagic-1.10.6, Natura-2.9.2, TConstruct-1.15.10-GTNH, endercore-0.6.1 |

## Scala-shaped references

Extra Utilities 1.2.12 is the only jar with any:

| Reference | Kept as |
| --- | --- |
| `TileMultipart.partList()Lscala/collection/Seq;` | Deprecated bridge, a view of the current list |
| `MicroMaterialRegistry.getIdMap()[Lscala/Tuple2;` | Deprecated bridge, a copy of the ID map. Extra Utilities only reads it |
| `MaterialRenderHelper$` and its `blockColour`, `lighting` and `render` | An ordinary Java class with the old name |

## Reflective consumers

These fail at runtime, not at link time, so the scan cannot prove them safe. Three class names appear as strings:

- `codechicken.multipart.TileMultipart`: Galacticraft (rejects it as an energy receiver) and AE2 (Waila providers).
- `codechicken.multipart.BlockMultipart`: Waila.
- `codechicken.multipart.minecraft.ButtonPart`: Et Futurum, which reflects on `metaSideMap` and `sideMetaMap` only when
  FMP is older than 2.0.0 and calls `setOrientation` otherwise.

`ConsumerReflectionCompatibilityTest` pins the member shapes that older releases reflect on: the `ButtonPart` arrays,
`ItemSaw.harvestLevel`, the `BlockMicroMaterial` fields, and a single public `registerMaterial`.

## Retention rules

1. Every row of the current scan keeps linking. Remove one only when no supported release needs it, and record it in
   the `REMOVED` allowlist of `AbiResolutionTest` with the reason.
2. The two Scala bridges stay until Extra Utilities leaves the pack. `ScalaReferenceTest` keeps them the only ones.
3. Check reflective member lookups in consumer source separately; strings do not show which members are selected.
4. Absence from the scan is evidence about this pack only, not about every mod.

# Part 2 - Source-level consumer audit

**This part describes the consumers as they were on 2026-10-16, before they moved to the Java API.** The behavior they
rely on still holds and is what to preserve. Where a section names Scala types, `$class` helpers, `MODULE$` companions
or `v_partMap`, that call is gone from the current releases; the [closed ledger](#java-api-adoption-ledger) shows what
replaced it.

## Bottom line

Downstream code depends on four connected contracts:

1. **The generated composite tile architecture.** Parts cause `TileMultipart` subclasses to acquire Java traits and
   arbitrary pass-through interfaces. AE2, ProjectRed, Extra Utilities, WR-CBE, WitchingGadgets, ForgeRelocationFMP
   and UtilitiesInExcess all exercise this architecture.
2. **Multipart state and lifecycle.** Consumers do more than add parts. They inspect `partMap`, rebuild slot maps, move
   the live tile object, call `onMoved`, remove and reload parts, trigger part/tile notifications, and make deliberate
   choices about description packets.
3. **World, NBT, and packet formats.** The container `parts` list, each part's `id`, core microblock fields and part
   type strings are an interchange format used by builders, schematic tools, movers, HUD mods, and save/load code.
   Material numeric IDs and their packet encoding are also shared outside FMP.
4. **Names that are not in ordinary linkage.** Several mods load FMP classes by string. A clean ABI diff alone misses
   these.

## Coverage and method

The audit covers active consumer binaries, including Extra Utilities, and the supplied source checkouts. It records
required types/members, reflection contracts, factories, converters, part subclasses, tile access, registry access, NBT,
packets, rendering, occlusion, redstone and movement behavior.
Where source checkouts are available, important call sites were traced through the owning code instead of counting imports.

The 2026-10-16 refresh rescanned GTNH `2.9.0-RC-2` and traced every new or changed row to consumer source.
The new consumer, ThaumicEnergistics, was read at `83c405d0bee3` (`1.7.66-GTNH`). Its only FMP reference
appeared in `1.7.62-GTNH`, and `ModuleWaila.java` is unchanged since the installed `1.7.64-GTNH` tag.

This gives full coverage of the current pack's known source and binary consumers. It does not claim that an arbitrary
future mod, a runtime-generated script, or an unpublished patched JAR cannot contain another reflective use. The ABI
scanner should remain a release gate for exactly that reason.

`ForgeRelocation` itself is not the source of `ForgeRelocationFMP`; both repositories are needed and both are now
present. Only the plugin is one of the FMP consumers.

### Current source references (2026-10-16)

Diffed every Java/Scala file that references FMP at either end, between the 2026-09-21 heads and the current
heads. Only three consumers changed such files:

- **GT5U**: `gregtech/api/util/ColoredBlockContainer.java` gained `ProjectRedWireContainer` (details in the
  [GT5U row](#narrow-consumers-still-real-contracts)).
- **ProjectRed**: `transmission/redwires.scala` and `bundledwires.scala` add `recolour(int)` to insulated wires and
  bundled cables, plus part-update key `11`. It uses only FMP members ProjectRed already linked: `markDirty`, the
  part write stream, `notifyPartChange` and `markRender`. This is the target of GT5U's recoloring.
- **ProjectBlue**: `ControlPanelRenderer.java` changed label spacing only; its FMP use is unchanged.

All other changed checkouts touched no FMP-referencing file. The September note that only GuideNH and AE2 had
changed still holds for that window. Extra Utilities is the unchanged non-Git 1.2.12. No physical-client run was
performed.

| Checkout | Inspected HEAD | 2026-09-21 HEAD |
| --- | --- | --- |
| AE2FluidCraft-Rework | `c7ec5b0c8b5f` | `6e8dd013bd4e` |
| Applied-Energistics-2-Unofficial (deprecated after 2.9.x; AE2-NH is the target) | `c690fbc273be` | `fdedc3a8f023` |
| BiomesOPlenty | `fc7f1f6392a1` | same |
| BloodArsenal | `890824be106a` | same |
| BloodMagic | `10a36f6413b8` | `6776676ef209` |
| Botania | `3f62d4b8fe7c` | `c802a448e4f4` |
| BuildCraftCompat | `79e02803be32` | same |
| Chisel | `d08e48b73ba5` | `3d3260cd71b8` |
| EnderCore | `1998218128c7` | same |
| Et-Futurum-Requiem | `1944927eecd1` | `65407a439b57` |
| ForgeRelocation | `21da7aae0e6e` | same |
| ForgeRelocationFMP | `49a810b8c63b` | same |
| Galacticraft | `ff4c5c87ba21` | `fbdc41b97e81` |
| GT5-Unofficial | `1a9469a13228` | `fe3606a12547` |
| GuideNH | `99785342eff2` | `16f142417df1` |
| IguanaTweaksTConstruct | `2bc09889d3e2` | same |
| MatterManipulator | `dbc15f55a031` | `4d9bc003f193` |
| Natura | `4f88c0665928` | same |
| OpenComputers | `1e4559ff5f24` | `a3ac18595179` |
| ProjectBlue | `28abef1385cb` | `c01a5e769643` |
| ProjectRed | `b29f404eaa05` | `e173952e96a4` |
| Schematica | `3b03ee937953` | same |
| ThaumicEnergistics | `83c405d0bee3` | new |
| ThaumicTinkerer | `e4c8acdd4fa9` | same |
| TinkersConstruct | `644373000cdc` | `8f6e2496f792` |
| UtilitiesInExcess | `3e107a1fe9bc` | same |
| waila | `f998f9ebfe09` | same |
| WirelessRedstone-CBE | `9dfb913b4880` | same |
| WitchingGadgets | `adf174f552f9` | `663bad20ac24` |

## Cross-cutting compatibility map

| Contract | Consumers that make it load-bearing | What must survive |
| --- | --- | --- |
| Part factory/converter registration | ProjectRed, Extra Utilities, OpenComputers, AE2, BuildCraftCompat, ForgeRelocationFMP, Chisel, ThaumicTinkerer (unreachable since 2023), WR-CBE, WitchingGadgets, ProjectBlue, UtilitiesInExcess | Java `IPartFactory`/`IPartFactory2`, converters, stable type strings, client/server construction |
| Dynamic composite tiles | ProjectRed, Extra Utilities, AE2, ForgeRelocationFMP, WR-CBE, WitchingGadgets, UtilitiesInExcess; GuideNH and Schematica reconstruct them | Trait-bit selection, generated subclass caching, pass-through interfaces, client/server selection, promotion of an existing tile |
| External microblock traits | ProjectRed illuminated microblocks | `MicroblockGenerator.registerTrait(String)`, `IGeneratedMaterial`, correct trait initialization and dispatch |
| Tile collections and slot state | ProjectRed, Extra Utilities, OpenComputers, AE2, ProjectBlue, GT5U, BuildCraftCompat, WitchingGadgets, MatterManipulator, GuideNH | `jPartList(): List`, ordering, `partMap(int)`, `bindPart`, `refreshPartSlots`, `refreshInventorySlots`; `partList(): Seq` for Extra Utilities |
| Capability-cache refresh | OpenComputers `PrintPart.toggleState` | Supported `TileMultipart.bindPart` dispatch, caller-cleared old slot entries, no implicit list insertion or part binding |
| Local part-change notification | ProjectRed `RedstoneGatePart.onOutputChange` | Supported `TileMultipart.internalPartChange`, equality filtering and `forEachPart` dispatch; caller retains packet/dirty/external-neighbor policy |
| Placement/removal/replacement | Most custom-part mods | `getTile`/`getOrConvertTile`, `canPlacePart`, `canAddPart`, `canReplacePart`, `addPart`, `remPart`, binding and notifications in their current order |
| Move lifecycle | ForgeRelocationFMP, MatterManipulator | A live `TileMultipart` can be detached/reinserted, coordinates rewritten, then `onMoved`; render, dirty, lighting, and description synchronization remain coherent |
| Occlusion and geometry | ProjectRed, Extra Utilities, OpenComputers, AE2, ForgeRelocationFMP, Chisel, WR-CBE, WitchingGadgets, UtilitiesInExcess | Normal and partial occlusion, collision/subpart boxes, `PartMap` numbering, Java iterable adapters |
| Redstone and connectivity | ProjectRed, Extra Utilities, OpenComputers, ProjectBlue, AE2, WR-CBE | `IRedstonePart` family, `TRedstoneTile`, `RedstoneInteractions`, face/edge/center maps, neighbor and part-change propagation |
| Micro-material registry | Extra Utilities, ProjectRed, ProjectBlue, AE2, BuildCraftCompat, Chisel, material-only integrations, UtilitiesInExcess | Stable material names, integer IDs, remapping, packet ID encoding, ID-based enumeration, `getIdMap(): Tuple2[]` for Extra Utilities, block/meta access, material behavior hooks |
| Multipart save/load | Extra Utilities, ProjectRed, OpenComputers, BuildCraftCompat, MatterManipulator, GuideNH, Schematica, Waila, UtilitiesInExcess | Tile `parts` list, per-part `id`, factory lookup, `save`/`load` ordering, microblock fields, unknown/invalid-part behavior |
| Description/update packets | Every substantial custom part integration | `writeDesc`/`readDesc`, keyed part packets, `sendDescUpdate`, `sendDescPacket`, material packet IDs, render and neighbor notification behavior |
| Hit-to-part reduction | GT5U `ColoredBlockContainer`, ProjectRed | `BlockMultipart.hitPartIndex` matching `jPartList()` order for an `ExtendedMOP` from `RayTracer.retraceBlock` |
| Reflection | Galacticraft, Waila, AE2 | Exact class names and a single public `registerMaterial` |

## Consumer findings

### ProjectRed - deepest current consumer

ProjectRed is not merely an optional integration. Wires, framed wires, bundled wires, gates, lamps, buttons, pipes,
solar panels, and fabricated gates are FMP parts. Its 141 touching classes dominate the installed binary surface.

- Its parts mix `TMultiPart` with `TCuboidPart`, `TFacePart`, `TSlottedPart`, `TNormalOcclusion`,
  `TIconHitEffects`, redstone interfaces, and microblock hollow-connect interfaces. The emitted classes directly call
  Scala trait `$class` helpers.
- Item placement uses `TItemMultiPart`; registries use both `IPartFactory` and `IPartFactory2`, including the
  Scala-`Seq` registration descriptor.
- Connectivity is built on exact `PartMap` face/edge/center numbering and repeated `partMap` queries across the same
  and neighboring tiles. Redstone propagation uses `RedstoneInteractions` and casts generated tiles to
  `scalatraits.TRedstoneTile` for `openConnections`.
- Parts rely on lifecycle callbacks and their ordering: `onAdded`, `onRemoved`, `onPartChanged`,
  `onNeighborChanged`, `onChunkLoad`, `onWorldJoin`, scheduled ticks, `notifyPartChange`, `markDirty`, and
  `markRender`.
- Framed wires persist material names and use `materialID`, `materialName`, `getMaterial`, packet material IDs, and
  `ItemMicroPart.create`. Their fit calculation temporarily changes their own occlusion bounds and calls
  `tile.canReplacePart(this, this)`.
- Part-owned NBT and packet fields include `connMap`, `side`, `orient`, `shape`, `mat`, and type-specific data. FMP
  must keep treating these tags as opaque and must continue calling part save/load and packet hooks exactly once in
  the established order.
- `LightMicroMaterial` implements `MicroblockGenerator.IGeneratedMaterial` and registers the third-party Scala trait
  `LightMicroblock` with `MicroblockGenerator.registerTrait`. Generated microblocks must actually acquire that trait;
  it supplies dynamic halo rendering and computes light from `tile.partList`.
- ProjectRed also uses `MultipartSaveLoad.loadingWorld`, `MultipartProxy.block`, vanilla multipart part classes,
  microblock class companions, saw traits, and the material highlight renderer extension.

**Migration consequence:** ProjectRed is the acceptance test for the complete architecture: external traits,
tile and microblock code generation, redstone tile traits, core lifecycle, rendering, packets,
and the micro-material system. A launch-only smoke test is inadequate; illuminated microblocks, gates, face/framed
wires, and routed pipes need functional fixtures.

### Extra Utilities 1.2.12 - closed source, still in the pack

Extra Utilities cannot be patched; UtilitiesInExcess is to replace it. Keep the APIs and saved-data behavior below until
Extra Utilities and Hodgepodge's Extra Utilities mixins are gone from the pack.

Required compatibility spans several FMP subsystems:

- It registers generated-tile pass-through interfaces for `IAntiMobTorch`, pipe/cosmetic/filter pipe interfaces,
  node, inventory, liquid, and energy node interfaces, plus CoFH `IEnergyHandler`. Composite tiles must expose these
  interfaces and dispatch to the correct part.
- Transfer pipes and nodes are multipart factories/converters. They use face/slot traits, neighbor-tile callbacks,
  hollow connections, `TRedstoneTile`, `RedstoneInteractions`, part lists/maps, and part-change notifications.
- Custom parts include the magnum torch, fence, wall, sphere, pipe jackets, and several microblock-derived shapes.
  They exercise normal/partial occlusion, icon hit effects, `PartMetaAccess`, `MicroblockRender`, and client/server
  factories.
- Connected-texture and colored/full-bright micro-materials subclass `BlockMicroMaterial` and participate in
  material rendering. Fences and walls add their own pass-through interfaces.
- NEI recipes and item enumeration consume `MicroMaterialRegistry.getIdMap()` as `scala.Tuple2[]`, use
  `MicroRecipe`, saw cutting strength, material names, and `ItemMicroPart` creation.
- Some paths use `jPartList`; others use `partList().toIterator()`. Both collection views and stable ordering are
  required even though the mod's implementation language is Java.

The jar is sufficient to establish behavior, while the exact JAR's constant pool remains the authority for
names and descriptors. Obfuscated Minecraft method names should not be treated as source-quality naming evidence.

**Migration consequence:** Extra Utilities covers almost every Java-facing extension seam and is the strongest test
that Java wrappers still compose into the same generated tile. The burden ends when the old mod is out of the target
pack; UtilitiesInExcess's world conversion carries existing Extra Utilities parts and material names forward.

### OpenComputers - generated slot state is part of the effective API

OpenComputers converts its cable and 3D print blocks to parts and registers `oc` cable/print factories.

- `CablePart` mixes cuboid, slotted, hollow-connect, normal-occlusion, icon-effect, and OC network-environment
  behavior. Network join/separate is driven from part lifecycle callbacks.
- Network traversal locates cable parts through `TileMultipart.partList`. Connection checks combine FMP normal
  occlusion boxes, solid face parts, and exact `PartMap.face(...).mask` values.
- `PrintPart` mixes cuboid, edge, face, slotted, normal occlusion, and redstone traits. Its shape and slot mask change
  at runtime.
- When a print toggles shape, it casts the generated tile to `scalatraits.TSlottedTile`, directly clears every
  matching entry in `v_partMap`, and calls `tile.bindPart(this)` to rebuild its slots. `v_partMap` field shape and
  `bindPart` behavior are therefore externally load-bearing, not private implementation details in practice.
- Placement uses `getOrConvertTile`, `canAddPart`, and `addPart`; complexity limits are calculated across the Scala
  `partList`. Print redstone input also folds over that list.

**Migration consequence:** `refreshPartSlots` replaces the direct array write. Test a print whose on/off shapes occupy
different slots next to a cable and a face part.

### ProjectBlue - Java parts built on Scala shim bases

ProjectBlue defines tiny Scala bridge bases (`JFacePart`, `JCuboidFacePart`, `JCenterPart`) so most of its FMP code
can be Java. Its active multipart is the bundled-redstone control panel.

- The bridge bases inherit `TFacePart`, `TCuboidPart`, and `TSlottedPart`, so their generated `$class` calls remain
  binary dependencies.
- Control panels register an `IPartFactory`, place through `canPlacePart`/`addPart`, remove through `remPart`, and
  send part description updates.
- Bundled/redwire connectivity repeatedly queries `partMap` using exact face, edge, and center indices and uses
  `RedstoneInteractions` for vanilla/FMP power.
- The panel resolves its cover material by stable micro-material name and item representation. Its own persistent
  fields are opaque part data.
- Its edit network identifies a target part by world coordinates plus index in `jPartList`; list order is therefore
  observable over the network.

**Migration consequence:** preserve trait defaults, part ordering, `PartMap`, redstone semantics, and stable material
name lookup. A control-panel edit packet is a useful ordering regression test.

### Applied Energistics 2

AE2's cable bus is a full multipart integration, not just visual compatibility.

- `CableBusPart` is a Java cuboid part with normal occlusion, masked redstone, and `AEMultiTile`; AE2 dynamically
  registers `AEMultiTile` and layer interfaces as pass-through interfaces.
- `PartRegistry` constructs registered AE2 parts through AE2's combined-instance helper. The FMP integration acts as
  both part factory and block converter.
- Placement/conversion uses `getOrConvertTile`, `canAddPart`, and `addPart`. Code traverses the Scala `partList`
  iterator.
- Occlusion is checked both directly with `NormalOcclusionTest` and by asking `tile.canAddPart` with an AE2
  `NormallyOccludedPart` probe.
- When a generated tile implements `TIInventoryTile`, AE2 calls `rebuildSlotMap()` from `notifyNeighbors()`, after
  its cable bus inventory size may have changed. `TileMultipart.refreshInventorySlots()` is the supported replacement.
- AE2's Waila path and AE2 Fluid Craft load `TileMultipart` by name to register multipart HUD providers.
- Since `4548d13f0` (2026-09-12), `CableBusPart.bind(TileMultipart)` calls `super.bind` then refreshes hosted
  parts through `CableBusContainer.updatePartHostInfo`. Host changes and world join also refresh those references.
  Loading and composite expansion/reduction must dispatch through the virtual `bind` hook, with the new tile already
  visible through `tile()`, without restarting the parts during replacement. The port retains this behavior;
  `TileMultipartLoadingTest` covers consumer host refresh through successive replacements.
- That commit also makes `CableBusPart.addPart` reject placement when `canAddPart` fails, using the existing FMP
  occlusion path. No new FMP entry point is required; the Scala part-list dependency remains.

**Migration consequence:** preserve dynamic pass-through interfaces and generated tile inventory traits, not only
the `CableBusPart` class ABI. Test a cable bus sharing a block with an inventory-bearing part and an occluding cover.

### BuildCraftCompat

BuildCraftCompat serializes multipart blocks for builders and reconstructs them later.

- It identifies `MultipartProxy.block`, walks `jPartList`, calls each part's `save`, and records the part type.
- Restore calls `MultiPartRegistry.loadPart(type, tag)`, then uses `canPlacePart`/`addPart`.
- Its microblock schematic validates the saved material name through `MicroMaterialRegistry.getMaterial`.
- It understands and rotates FMP's own saved type IDs for face, corner, edge, post, hollow, torch, lever, button,
  and redstone-torch parts.

**Migration consequence:** registry lookup, part `save`/`load`, core type IDs, material names, and placement validation
are a world-data contract. A builder round trip containing every built-in Minecraft part and microblock shape should
be a golden test.

### ForgeRelocationFMP

The plugin registers `rfmp_frame`, a frame-block converter, an `IFrame` pass-through interface, and an FMP tile
mover.

- `FramePart` mixes `TCuboidPart`, `TNormalOcclusion`, and `TIconHitEffects`. Its special fit test temporarily exposes
  one face occlusion box, calls `canReplacePart(this, this)`, and combines another part's normal boxes, partial boxes,
  and collision boxes through the Scala `NormalOcclusionTest` overload.
- Frame placement requires an existing multipart tile and uses `canPlacePart`/`addPart`.
- The mover removes the live `TileMultipart`, moves the original block and tile object, rewrites `xCoord/yCoord/zCoord`,
  reinserts it, and calls `onMoved()` in the post-move hook.

**Migration consequence:** this is a direct test of mixed occlusion, pass-through interfaces, and live tile movement. `onMoved` must reestablish every coordinate-sensitive/generated-tile
invariant without replacing the tile object.

### Chisel

Chisel registers its blocks as micro-materials and adds a `chisel_torch` factory/converter. `PartChiselTorch`
subclasses FMP's `TorchPart`, including its constructors, load/read/write behavior and static side mapping. Placement
uses tile conversion, fit checks, and `addPart`; Chisel also supplies a full-bright material implementation.

**Migration consequence:** the Minecraft-part classes are extension bases, not internal examples. Keep protected
state, constructors, packet/NBT hooks, and static orientation tables source- and binary-compatible.

### ThaumicTinkerer

ThaumicTinkerer's only live FMP use is block micro-material registration: `new BlockMicroMaterial(block, meta)` plus
`MicroMaterialRegistry.registerMaterial(material, name)`, with names `<unlocalizedName>` for meta 0 and
`<unlocalizedName>_<meta>` otherwise. Its candle and nitor parts (`RegisterBlockPart`, `PartCandle`, `PartNitor`, which
extend `McMetaPart`) are still in the jar, so the binary inventory lists their `IPartFactory`/`IPartConverter` and
`McMetaPart` references. But nothing has registered them since ThaumicTinkerer `acbc864d` (2023), so they are dead code.

**Migration consequence:** keep material names stable. The part classes never run, so they need no runtime
compatibility; the migrated release still moved them to `IPartFactory2`.

### Wireless Redstone CBE

WR-CBE registers transmitter, receiver, and jammer parts and pass-through interfaces for wireless tile APIs.

- Its Java parts use `JItemMultiPart`, `JCuboidPart`, face/redstone, normal/partial occlusion, icon effects, and
  micro-shrink rendering interfaces.
- It uses `partMap`, `RedstoneInteractions`, `IRedstonePart`, `NormalOcclusionTest`, `MicroOcclusion.recalcBounds`,
  `onPartChanged`, `remPart`, and tile item drops.

**Migration consequence:** Java compatibility bases must retain the same trait defaults and generated composite
behavior. Test wireless interface dispatch through a composite tile, not just direct calls on the part.

### WitchingGadgets

WitchingGadgets registers multipart essentia tubes and buffers, with block converters and factories.

- Parts extend `McMetaPart`; the tube is slotted, and parts implement Thaumcraft transport/wand interfaces.
- Those external APIs are registered as pass-through interfaces, including the overload carrying client/server
  generation flags.
- Connection logic walks `jPartList` and directly consumes other parts' normal and partial occlusion boxes.
- Rendering goes through `PartMetaAccess`; placement uses `canAddPart`/`addPart`.

**Migration consequence:** preserve flag-sensitive pass-through registration, Java occlusion iterables, slotted part
semantics, and `PartMetaAccess` behavior.

### MatterManipulator

MatterManipulator is the broadest external editor of multipart state.

- Analysis records each part's `getType`, calls `save` into NBT containing `id`, and captures `getDrops`.
- Application removes current parts with `remPart`, sorts microblocks before other parts, reconstructs through
  `MultiPartRegistry.loadPart(type, nbt)`, calls `part.load(nbt)`, and adds through `TileMultipart.addPart`.
- It interprets core microblock type prefixes and NBT fields `material`, `shape`, `side`, `orient`, and `connMap`, and
  transforms exact `PartMap` edge/corner numbering.
- Its mover detaches and reinserts the same tile object, rewrites coordinates, validates it, calls `onMoved`, then
  performs dirty, render, block-update, lighting, and description-packet synchronization.
- Its apply path intentionally does **not** send a redundant description packet: rebuilding the tile a second time
  previously produced null bounds. Packet timing and reconstruction side effects therefore matter.

**Migration consequence:** add capture/apply/move golden tests. This consumer will expose changes in part ordering,
factory semantics, core NBT, movement lifecycle, and over-eager network synchronization.

### GuideNH

GuideNH reconstructs and renders multipart tiles for guide scenes and exports part statistics. At `16f142417df1`,
the FMP integration uses direct calls guarded by mod-presence checks and Forge `@Optional.Method` annotations.
Commit `4a0cd02e` (2026-09-16, included in tags `1.3.33` onward) removed its FMP reflection and
`AccessorBlockMicroMaterial` mixin. The dependency is FMP `1.7.14`; this is not adoption of the unreleased Java API.
This upstream cleanup uses existing APIs and is not work performed by this migration project.

- Reconstruction still starts with `MultipartHelper.createTileFromNBT`, promotes client microblocks and tiles,
  loads/binds parts, then calls `notifyTileChange` and `markRender`. Rendering calls `MultipartRenderer` directly.
- It directly invokes `MultipartGenerator$.MODULE$.generateCompositeTile` with a Scala iterable and
  `MicroblockGenerator$.MODULE$.create`, then copies shape through `shape_$eq(byte)`.
- Preview paths retain `partList(): Seq`, Scala iteration/`ListBuffer`, and `loadParts(scala.collection.Iterable)`.
  `Ae2ForgeMultipartBridge` also retains Scala part traversal. The old `partList_$eq` call is gone.
- Material export uses `jPartList`, `Microblock.material`, registry lookup and public `BlockMicroMaterial.block()` /
  `meta()` getters. Statistics use `jPartList` and direct `getDrops`. Material lookup failures are logged and skipped;
  getter failures propagate. See the [material guide](../api/MATERIAL_ACCESS.md) for differences from the example.
- `createPreviewTileFromNBT` and the Java generator/collection replacements have not been adopted.

**Migration consequence:** GuideNH kept its own staged reconstruction on the static Java entries. Part order, NBT state
and the raw `shape_$eq` copy must keep working.

### Schematica

Schematica's optional integration reconstructs multipart tiles from schematic NBT, especially on the client. It is
more invasive than its small binary footprint suggests.

- It reflects `MultiPartRegistry$.MODULE$` and the **private Scala-mangled field**
  `codechicken$multipart$MultiPartRegistry$$typeMap`, casting it to `scala.collection.mutable.Map`.
- It resolves material IDs, obtains the registered microblock class from that map, and invokes
  `MicroblockClass.create(boolean, int)`.
- It reflects part `load`, `onPartChanged`, `TileMultipart.loadParts`, `TileMultipart.createFromNBT`, and
  `MultipartGenerator$.generateCompositeTile(TileEntity, scala.collection.Iterable, boolean)`.
- It parses tile NBT `parts`, each part's `id`, and microblock `material`; it rejects a preview if any part fails to
  reconstruct.

**Migration consequence:** the whole chain is replaced by `MultipartHelper.createPreviewTileFromNBT`. The private map
field is gone in 2.1.0, so an unmigrated Schematica disables its multipart previews.

### UtilitiesInExcess - future replacement, already a substantial consumer

UtilitiesInExcess is not in the `2.9.0-RC-2` JAR scan but is in scope because it is intended to replace Extra Utilities.

- `Content` implements `IPartFactory2` for `ue_fence`, `ue_wall`, and `ue_sphere`, with legacy Extra Utilities type
  aliases when the old mod is absent.
- Parts extend `TMultiPart`, implement Java icon/normal-occlusion interfaces, call the normal occlusion protocol, and
  render through microblock material helpers.
- Placement and connectivity use `canPlacePart`, `addPart`, `BlockMultipart`, neighboring `TileMultipart` instances,
  `jPartList`, and part sub-boxes.
- Recipes and item enumeration consume `MicroMaterialRegistry.getIdMap()` as `scala.Tuple2[]` and use microblock
  class IDs plus `ItemMicroPart.create`.
- Materials use name/ID lookup, packet material ID helpers, remapping, sounds, icons, drops, and rendering. Legacy
  Extra Utilities material names are explicitly remapped for world conversion.
- At audited HEAD, the server factory reads NBT key `material` while `MaterialBasedPart.save` writes `mat`. That is a
  UtilitiesInExcess-side inconsistency to resolve before relying on save/load round trips; FMP should not special-case
  it.

**Migration consequence:** keep `IPartFactory2`, legacy material remapping and the Java part/occlusion bridges. Fix the
NBT key inconsistency in UtilitiesInExcess, not in FMP.

## Narrow consumers, still real contracts

| Consumer | Actual use | Compatibility requirement |
| --- | --- | --- |
| BloodArsenal | Registers decorative blocks/metas as `BlockMicroMaterial` instances | Constructor and `registerMaterial`; stable chosen names |
| Botania | Registers decorative blocks/metas as micro-materials | Same material registration API and block/meta behavior |
| Biomes O' Plenty | Registers historical BOP block/metas as micro-materials | Constructor, registry, and its dot-separated material names |
| Natura | Registers single/ranged block metas, using both `createAndRegister` and direct registration | Static helper plus registry API and generated material keys |
| TConstruct | Optional init plugin registers many smeltery/metal/glass blocks with `createAndRegister` | Helper availability and init-time registration behavior |
| Galacticraft | Reflectively constructs `BlockMicroMaterial` and chooses the first public method named `registerMaterial`; separately rejects `TileMultipart` as an energy receiver | Exact class/constructor names; compatible public registration method; tile class identity. Avoid incompatible same-name overloads because it does not check the signature |
| BloodMagic | Teleposer reconstructs multipart tiles with `MultipartHelper.createTileFromNBT` and sends a description packet after placement | NBT reconstruction, placement lifecycle, and `sendDescPacket` |
| Waila | Reflects `BlockMultipart`, reads tile NBT `parts`, then dispatches providers using each part tag's `id` | Block class name and tile/part NBT layout |
| AE2 Fluid Craft | Reflects `TileMultipart` and registers Waila part providers | Tile class name and `jPartList`/provider behavior reached by AE2 |
| GT5U | Detects `TileMultipart`, iterates `jPartList`, and finds a ProjectRed `GatePart` to expose its screwdriver slot. Since `5.09.54.205`, spray cans recolor ProjectRed insulated wires and bundled cables: retrace the block, take the struck part's `jPartList` index, take the slot from `TSlottedPart.getSlotMask()`, then follow chained blocks through `partMap(slot)` and equal `getType()` | Tile identity, Java list view/order, part instance identity; `hitPartIndex`; ray-trace index agreeing with `jPartList` order; `partMap` slot numbering; stable type strings |
| ThaumicEnergistics | Loads `TileMultipart` with `Class.forName` and registers Waila body/NBT providers on it, so vis-link info still shows after a cover moves its AE2 parts into a multipart tile. Parts are found through AE2's `Platform.getPartFromTE`, not FMP. Added by `f6422d7` (2026-10-02, tags `1.7.62-GTNH` onward); no FMP compile dependency | Exact `codechicken.multipart.TileMultipart` class name; AE2 part-host pass-through on generated tiles |
| EnderCore | Tests items with `instanceof ItemSaw` for durability display | `ItemSaw` class identity and inheritance |
| IguanaTweaksTConstruct | Creates saws through `MicroblockProxy`, reads saw methods and raises the cutting strength | Static proxy methods, `Saw`/`ItemSaw` identity, `setHarvestLevel(int)` |
| Et Futurum Requiem | Adds floor and ceiling button orientation | `ButtonPart.setOrientation` |

## Source-only hazards

The scan identifies reflective class names, but source inspection adds exact member-level requirements:

| Consumer | Hidden requirement | Likely symptom if broken |
| --- | --- | --- |
| Galacticraft | Reflection by method name only for `registerMaterial` | Galacticraft micro-material registration is skipped after a caught exception |
| Waila | `BlockMultipart` string plus tile NBT `parts`/part `id` | No multipart HUD data |

`ConsumerReflectionCompatibilityTest` freezes these and the shapes older releases used. The manual client checks remain
necessary for end-to-end integration behavior.

## Data and ordering contracts

### Core NBT and identity

The following are read by code outside FMP and must be treated as serialized API:

- the tile's `parts` compound list;
- the `id` string in every part compound;
- built-in multipart type strings and registry lookup behavior;
- microblock `material`, `shape`, and orientation fields used by schematic/editor code;
- material names and remapping, including legacy Extra Utilities names;
- invalid/unknown part handling during `loadPart`, tile creation, and preview reconstruction.

Consumer-specific fields such as ProjectRed's `connMap` and UtilitiesInExcess's `mat` belong to their parts. FMP's
obligation is to invoke each part's hooks with the same tag and ordering, not to interpret or rewrite those fields.

### Observable part order

Part list order is not an internal detail:

- ProjectBlue identifies an edited part by its `jPartList` index;
- rendering code in ProjectRed and Extra Utilities indexes `partList` from hit data;
- MatterManipulator deliberately sorts placement, with microblocks first;
- GuideNH and Schematica build an ordered list before generating/loading a composite tile;
- Waila preserves tile NBT order when dispatching part providers.

The Java port may add faster indexed storage, but all published views, serialization, binding, ray-hit indices, and
packet consumers must observe one consistent order.

Current-branch verification: `MultipartHelperFunctionalTest` freezes ordered two-part NBT reconstruction and slot
rebinding plus the exact logical chunk-description framing and part payload. `TileMultipartLifecycleFunctionalTest`
freezes add/remove callbacks and the MatterManipulator-shaped live move, including ordered `onWorldSeparate` before
ordered `onMoved`/`onWorldJoin`, without replacing the generated tile.

### Material IDs and packets

Numeric material IDs are runtime registry identities used in descriptions and custom-part packets. Names are the
persistent identity. Preserve:

- deterministic name-to-ID lookup for one runtime;
- remap behavior for renamed materials;
- `writeMaterialID`/`readMaterialID` wire agreement;
- `materialName`/`materialID` round trips;
- the legacy `getIdMap(): scala.Tuple2[]` view until Extra Utilities is out of the target pack.

## Java API adoption ledger

Closed on 2026-12-21. "Adopted in" is the jar in daily `+899` that no longer links the old contract.

| Removed contract | Consumer | Replacement | Adopted in |
| --- | --- | --- | --- |
| `$class` trait helpers | ProjectRed, OpenComputers, ProjectBlue, ForgeRelocationFMP | Interface defaults and explicit [forwarders](../RELEASE_NOTES.md#2-silent-behavior-changes-recompiled-scala-trait-composition) | `4.13.6`, `1.13.5`, `1.3.3`, `0.3.1` |
| External Scala trait `LightMicroblock` | ProjectRed | [Java source trait](../api/MICROBLOCK_EXTENSIONS.md) | `4.13.6` |
| `TRedstoneTile.openConnections` on the raw trait | ProjectRed | [`IRedstoneTile.openConnections`](../api/TILE_TRAIT_ACCESS.md) | `4.13.6` |
| `TSlottedTile.v_partMap` | OpenComputers | [`refreshPartSlots`](../api/TILE_TRAIT_ACCESS.md#refreshing-a-changed-slot-mask) | `1.13.5` |
| `TIInventoryTile.rebuildSlotMap` | AE2 | [`refreshInventorySlots`](../api/TILE_TRAIT_ACCESS.md#refreshing-inventory-slots) | `1.0.27` |
| `registerParts(IPartFactory2, Seq)`, `registerParts(Function2, Seq)` | ProjectRed, ForgeRelocationFMP | [`registerPartFactory`](../api/PART_REGISTRATION.md) | `4.13.6`, `0.3.1` |
| `partList(): Seq` | ProjectRed, OpenComputers, AE2, GuideNH | [`jPartList`](../api/PART_TRAVERSAL.md) | `4.13.6`, `1.13.5`, `1.0.27`, `1.4.16` |
| `NormalOcclusionTest$.apply(Traversable, Traversable)` | OpenComputers, ForgeRelocationFMP | [`testBoxes`](../api/OCCLUSION.md#box-versus-box-queries) | `1.13.5`, `0.3.1` |
| `BlockMultipart.reduceMOP` | GT5U | [`hitPartIndex`](../api/HIT_PART.md) | `5.09.55.88` |
| Companion generators, `loadParts(Iterable)` | GuideNH | [Static `generateCompositeTile`](../api/COMPOSITE_GENERATION.md), [`loadPartList`](../api/PART_LOADING.md), [static `create`](../api/MICROBLOCK_CREATION.md) | `1.4.16` |
| Private registry `typeMap`, companion generator, `loadParts(Iterable)` | Schematica | [`createPreviewTileFromNBT`](../api/CLIENT_PREVIEW.md) | Merged, **not released**: first tag after `1.13.4-GTNH` |
| `MicroblockProxy$` saws, `ItemSaw.harvestLevel` | Iguana | [Static saw accessors, `setHarvestLevel`](../api/SAW_STRENGTH.md) | `2.8.1` |
| `ButtonPart.metaSideMap` / `sideMetaMap` writes | Et Futurum | [`setOrientation`](../api/BUTTON_ORIENTATIONS.md) | `2.7.10`. The arrays stay public |
| `partList(): Seq`, `getIdMap(): Tuple2[]` | Extra Utilities | None: closed source, replaced by UtilitiesInExcess | Bridges kept |

UtilitiesInExcess is not in the daily. Its `master` uses the ID-based material API on FMP 2.0.0 and later.

## Consumer-specific traps

- Galacticraft selects the first public `MicroMaterialRegistry.registerMaterial` method by name without checking its
  parameters. Keep exactly one compatible public method with that name; the reflection compatibility test pins this.
- AE2's `FMPPlacementHelper.getPart` scans the whole part list and retains the last matching `CableBusPart`. A
  first-match helper changes behavior.
- MatterManipulator and ForgeRelocationFMP both move the same live `TileMultipart`, but they own different validation,
  render, lighting and packet policies. `TileMultipart.onMoved()` is the per-tile callback. Add a common move
  coordinator, in `MultipartHelper`, only when both can express their existing policy through it.
- Waila and AE2 (which now contains ThaumicEnergistics) use `Class.forName` as an optional-mod loading boundary. That
  lookup is intentional; a direct FMP type would make their optional integration load eagerly.
- `forEachPart` filters detached/rebound parts and must not replace arbitrary read/query loops. Lifecycle callbacks go
  through it, so an override affects both. See [traversal](../api/PART_TRAVERSAL.md).
- `canAddPart`/`canReplacePart` call `occlusionTest(List, TMultiPart)` directly. Generated tiles override that method;
  overriding `testOcclusion` does not affect placement.
- Iguana applies [saw strength](../api/SAW_STRENGTH.md) in its `after:*` post-init. ForgeMicroblock recalculates the
  maximum on `FMLLoadCompleteEvent`, so no `before:ForgeMicroblock` ordering is needed (it would cycle with `after:*`).
- Hodgepodge mixes into two Extra Utilities material classes. They go away together with Extra Utilities.

## API boundary audit

Rechecked 2026-09-05 across 28 source checkouts, active Extra Utilities compatibility and the installed `+719`
constant-pool inventory. No external calls were found to the 15 tile/material-registry implementation hooks listed
in the [API boundary table](../API.md#supported-api-and-internal-hooks). Searches covered FMP-importing Java/Scala,
method names and reflective strings; historical GuideNH comments avoiding `from`/`copyFrom` and WR-CBE's unrelated
`RenderWireless.loadIcons` were excluded. This is evidence about the audited references, not every possible mod.

Supported exceptions are OpenComputers `2c00f79be24b`, `PrintPart.scala:171`, clearing slots before
`tile.bindPart(this)`, and ProjectRed `e173952e96a4`, `gatepartrs.scala:74`, calling `internalPartChange(this)`
between packet/dirty work and selective neighbor notification. Cache binding neither places nor rebinds a part
and is not universally idempotent. Local part notification does not perform world updates. Internal markers change
no descriptor and authorize no removal.

## Extension and converter migration

- The [illuminated Java microblock example](../api/MICROBLOCK_EXTENSIONS.md) uses name-based registration and
  `IGeneratedMaterial`. Register before input-class loading; keep inherited access in an ordinary helper with
  `Object` parameters and dispatch through the stable base. It preserves metadata 16–31, cutter metadata modulo
  16, all-shape selection, strict sibling filtering, light rounding/capping, pass-zero halos and hollow trimmed strips,
  without new part NBT/packet fields. Headless client-body probes do not replace physical-client construction,
  configuration and halo integration.
- `IPartConverter`/`registerConverter` are unchanged. Preserve separate factories, IDs, Chisel metadata selection,
  ForgeRelocationFMP frame construction, OpenComputers original-tile lookup, AE2 state copying and consumer-specific
  cleanup. The [converter guide](../api/BLOCK_CONVERTERS.md) covers lifecycle; actual inventory/network transfers need
  integration checks.
- Raw trait classes become interfaces at runtime, so consumers call `IRedstoneTile`, `refreshPartSlots` and
  `refreshInventorySlots` instead. See [stable tile access](../api/TILE_TRAIT_ACCESS.md).
- The [custom tile-trait guide](../api/CUSTOM_TILE_TRAITS.md) covers a top-level Java input, separate marker/capability
  interfaces and ordinary helpers. Stateful extensions still own copy, persistence, synchronization and lifecycle
  behavior. No direct custom multipart tile-trait registration was found in supplied consumer source; built-in traits,
  pass-through interfaces and ProjectRed's microblock registration are distinct paths. Example coverage does not
  authorize retirement of any existing consumer contract.
