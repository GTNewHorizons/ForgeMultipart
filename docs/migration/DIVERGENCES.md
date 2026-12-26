# Java migration divergences

Intentional differences from the `1.7.12` Scala reference. Upstream `master` fixes merged since then
(through `1.8.0`) are ported; rows naming an upstream PR record whether the Java fix matches it.
This is a compatibility ledger, not a port diary.

**The binary surface sections below describe 2.0.x.** 2.1.0 went further and removed the rest of the Scala-shaped API,
including bridges that a row here still calls retained: the [release notes](../RELEASE_NOTES.md) list what went and what
replaces it. The runtime and error behavior rows apply to both, except where 2.1.0 is named. An unchanged implementation
needs no entry. Client gaps belong in the [manual release checks](MANUAL_CHECKS.md). Superseded decisions and per-port
narratives remain in git history.

“No audited consumer” means that no mod in the scanned GTNH packs used the member. Other mods still might.

## Runtime and error behavior

The multipart block intentionally retains the pre-PR #54 unlocalized name `tile.multipart`.
PR #54 (`2d050bd`) renamed it to `tile.codechicken/multipart`; `cb3bef7` reverted that part to preserve
the established name. The block registry ID remains `ForgeMultipart:block`. This is an intentional rollback
of the later upstream rename, not a divergence from the `1.7.12` reference.

| Area | Difference and consequence |
| --- | --- |
| Raw microblock recipe material lookup | Skips `MissingMicroMaterial`, whose recovery item is stone, so sawing stone selects the real stone material. Existing missing-material microblocks retain their recovery behavior. This fixes a pre-existing Scala bug, also fixed upstream in PR #61. |
| `BlockMicroMaterial.icont()` after a texture stitch | `loadIcons` still builds icons eagerly, then marks them stale; the first `icont()` read after the stitch re-reads the block's icons once. Icons that another mod finishes in a later `TextureStitchEvent.Post` handler (connected-texture submaps, for example) are picked up instead of rendering as missing or previous-stitch textures. Icons assigned through `icont_$eq` are kept. Upstream PR #63 targets the same bug by lowering the stitch handler to `EventPriority.LOW`; this port does not need that ordering. |
| Client part additions | Reuses an existing multipart tile or creates one without converting the stale client block. Conversion and its outgoing packets remain server-side, avoiding duplicate parts and client disconnects. Matches upstream PR #62. |
| `BlockMicroMaterial.createAndRegister(Block, Seq, String)` (removed in 2.1.0) | Registers every supplied metadata value instead of only zero, including dark-oak logs and leaves and their legacy-name remaps. This fixes a pre-existing Scala bug; material IDs are rebuilt through the existing registry mapping. |
| Chunk scheduled-tick restoration | Reactivates chunks with restored scheduled ticks so their callbacks resume at the saved deadlines. The Scala implementation restored entries without activating their chunk. NBT layout and duplicate-scheduling behavior are unchanged. |
| Scheduled ticks of moved tiles | `TileMultipart.onMoved` hands its parts' pending scheduled and random ticks to the chunk that now contains the tile, keeping their deadlines; moves requested from a tick callback apply after that tick's processing. The Scala implementation left them in the source chunk, so they were lost if it unloaded first, and were saved at the wrong position. Same-world moves only. This fixes a pre-existing Scala bug. |
| World scheduler clock loading | Retains successfully loaded `schedTime` instead of overwriting it with total world time. Missing or unreadable files still fall back to world time. This fixes a pre-existing Scala bug and preserves the clock used by saved absolute tick deadlines; the file format is unchanged. |
| Converted tile loading | Copies the source tile coordinates to a replacement produced by `MultipartSaveLoad.loadTiles` before assigning its world and validating it. The Scala implementation left converted replacements at their default coordinates. |
| Maximum saw strength | ForgeMicroblock recalculates `MicroMaterialRegistry.getMaxCuttingStrength()` on `FMLLoadCompleteEvent` as well as in its post-init. Saws added or re-tiered in a later post-init now count, so `MicroRecipe.canCut`'s cut-anything exemption goes to the actual strongest saw instead of a stale maximum. This fixes a pre-existing Scala bug; `canCut` is the only reader and runs only when crafting. |
| Placement-modifier player lifecycle | Removes cached control-key state when a player logs out and transfers it from the old player object to its replacement on clone. The Scala implementation retained entries until server shutdown. |
| `IDWriter` before `setMax` | `read`/`write` throw `IllegalStateException` instead of `NullPointerException`. Uninitialized use is unsupported. |
| `PacketScheduler` invalid `maskWidth` | Throws `IllegalArgumentException` instead of `scala.MatchError`. Valid widths remain 1, 2, 4 and 8. |
| `NormalOcclusionTest.apply(Traversable, Traversable)`, now `testBoxes` | Materializes both inputs into Java lists before testing instead of nested Scala `forall`. Finite, side-effect-free collections give the same result; eager traversal can change side effects, failure timing and termination for unusual inputs. |
| `MultipartRenderer` dynamic-part guard | Uses short-circuit `\|\|` instead of `\|`; the second getter is no longer evaluated when the first operand succeeds. Ordinary getters give the same render decision. |
| `ControlKeyModifer.map()` | The exposed Java map has no Scala default-value wrapper: an absent key returns null from `get`, not false from Scala `apply`. Use `isControlDown` for the unchanged absent-means-false behavior. |
| `registerJavaTrait` abstract inputs | Abstract Java classes are accepted instead of throwing `IllegalArgumentException`. Declared abstract methods become generated-interface contracts without helper bodies; a later mixin must implement them before those members can be invoked. A no-argument abstract-mixin constructor may call an argument-taking superclass constructor; registration discards that direct call and its argument evaluation because the composite invokes the real base constructor first. This enables Java microblock mixins without changing existing concrete registrations. |
| Client-typed members on server-loadable classes | Every member whose signature names a client-only type is `@SideOnly(CLIENT)`, so Forge strips it on a dedicated server and `getDeclaredMethods`/`getMethods` no longer fail with `NoClassDefFoundError`. The port had added an unannotated `TileMultipart.renderStatic(IBlockAccess, Vector3, RenderBlocks)` stub, which broke some server-side `TileMultipart.getDeclaredMethod` (GTNH modpack issue 27893); the reference already left `BlockMultipart` icon/effect overrides, `ItemMicroPart.registerIcons`, `IconHitEffects` and the client packet handlers unannotated. Calling a stripped member on a server now fails with `NoSuchMethodError`; each needs a client type to be useful anyway. `ServerReflectionSafetyFunctionalTest` reflects over every server-loadable FMP class. FMP now requires CodeChickenCore 1.5.3 (ForgeMicroblock declares `CodeChickenCore@[1.5.3,)`, so Forge rejects older versions), which strips the inherited `IClientPacketHandler.handlePacket` on a server; with an older CCC, `getMethods()` on the three client packet handlers still fails there. The consumer that hit this is not a GTNH modpack mod, so matching its exact lookups is best effort; the test guards server-side reflection in general. |
| `registerJavaTrait` members annotated `@SideOnly` | The old Java path ignored the annotation. It now omits opposite-side fields and methods from generated metadata and output, matching Forge and the Scala-trait path; visible and invisible annotation tables are both accepted. If the no-argument constructor is absent, including after Forge has already stripped it, an empty `$init$` preserves the generated initializer contract without running its body. Current-side members are unchanged. No audited Java registration relied on the old retention. |
| Mixin instructions the stack analyser does not support, including primitive `NEWARRAY` (2.1.0) | Still rejected, but with an `IllegalArgumentException` instead of `scala.MatchError`. |
| Unknown packet types in `MultipartSPH` and `MultipartCPH` (2.1.0) | Still rejected, but with an `IllegalArgumentException` instead of `scala.MatchError`. |
| Failed MCPC placement calls in `MCPCCompatModule` (2.1.0) | The reflection exception is wrapped in a `RuntimeException` instead of thrown as is. |
| `MicroMaterialRegistry.getIdMap()` (2.1.0) | Returns a cached copy, rebuilt with the ID map. Writes to it are ignored; they changed the live map before. |
| `ExtendedMOP.data` of a multipart hit (2.1.0) | Holds an FMP-internal object instead of a `Tuple2`. Read the index with `BlockMultipart.hitPartIndex`. |
| `TileMultipart.jPartList()` (2.1.0) | Always unmodifiable. The Scala setter could store a caller's mutable sequence. |
| Hit effects on a block that just became a multipart (2.1.0) | `BlockMultipart.addHitEffects` ignores a hit without a part index. The Scala implementation read part -1, which crashed the client. This fixes a pre-existing Scala bug. |
| `long` and `double` fields in mixin traits (2.1.0) | Work like any other field. Their generated getter and `copyFrom` reserved one stack slot too few, so the composite class failed with a `VerifyError`. This fixes a pre-existing Scala bug. |
| Tile traits with fields that extend another trait or `TileMultipartClient` (2.1.0) | Their generated `copyFrom` calls the direct parent. It called `TileMultipart` before, which failed with a `VerifyError`. This fixes a pre-existing Scala bug. |
| Trait `super` calls with `long` or `double` arguments (2.1.0) | Dispatched like any other super call. They were not recognized before and stayed untransformed. This fixes a pre-existing Scala bug. |
| Converters and callers that supply parts as a one-shot iterable (2.1.0) | `MultipartSaveLoad.loadTiles` and `MultipartHelper.createTileFromParts` read the parts once. They read them several times before, so conversion could fail or lose parts. This fixes a pre-existing Scala bug. |

Concrete collection implementations also change without changing the declared `java.lang.Iterable`/`List` contracts:

| Return path | Reference → Java |
| --- | --- |
| `JCuboidPart.getSubParts` / `getCollisionBoxes` | Scala `Seq` adapter → immutable `Collections.singletonList` |
| `MultipartHelper.IPartTileConverter.convertMulti` default | Scala `Seq` adapter → `Collections.emptyList` / `singletonList` |
| `Microblock.getDrops` | Java view of Scala `ListBuffer` → mutable `ArrayList` |

Code depending on concrete collection classes or their exact mutation failure behavior must adapt.

## Removed or changed binary surface in 2.0.x

These removals were accepted because neither audit identified a consumer of the removed surface. This does not
authorize removing other members of the same type.

| Area | Removed or changed surface |
| --- | --- |
| `IDWriter` | Removed `write()`, `write_$eq(Function2)`, `read()` and `read_$eq(Function1)`. Use the Java methods listed below. |
| Both registries | `MicroMaterialRegistry.readIDMap` and `MultiPartRegistry$.readIDMap` return `java.util.List<String>` instead of `scala.collection.Seq<String>`; the return descriptor changes. |
| Registry compiler accessors | Removed `MicroMaterialRegistry`'s public mangled `$$idMap()`, `$$typeMap()` and `$$nameMap()` accessors, and the five `codechicken$multipart$MultiPartRegistry$$...()` accessors. The separate private `MultiPartRegistry$.$$typeMap` field stayed until 2.1.0. |
| `NormallyOccludedPart` | Removed the inferred `getType(): scala.runtime.Null$` overload; the `String` method remains. |
| `MissingMicroMaterial` | Removed static `canRenderInPass(int)` and `isSolid()` forwarders. The companion no longer declares these methods but inherits the interface defaults. |
| `TileMultipart` | Removed compiler accessor `protected$worldObj(TileMultipart)`. |
| `BlockMultipart` | Removed `hasTileEntity$default$1()`; source callers must supply metadata explicitly. |
| `TileCache` | `map()` now returns Java `Map`; `add`/`remove` return `void` instead of Scala `Option`; `apply(BlockCoord)` returns a nullable `FlaggedTile` instead of `Option`. |
| `TileCache.FlaggedTile` | Dropped Scala case-class `copy`, copy-default getters, `canEqual`, value `equals`/`hashCode`/`toString`, product methods, and `scala.Product`/`scala.Serializable`. It now has ordinary object identity semantics; `t()` and `removed()` remain. |
| `ControlKeyModifer` | Replaced `isClientPressing_$eq(boolean)` with `setClientPressing(boolean)`; `map()` returns Java `Map<EntityPlayer, Boolean>` instead of Scala mutable `Map`; removed `playerControlValue(EntityPlayer)` and its implicit wrapper type. |
| `ControlKeyHandler` | Former static facade is now a `KeyBinding` subclass with `INSTANCE`. `wasPressed`/`tick` are instance methods, and the twelve inherited-KeyBinding static forwarders disappear. Initializing this client-only class now initializes its binding. |
| `MultipartRenderer` | Removed inherited-TESR static forwarders `func_147498_b`, `func_147496_a` and `func_147497_a`. |

Removed named helpers and companions (besides private compiler artifacts covered below):

- `JPartialOcclusion$class`, including `allowCompleteOcclusion` and `$init$`.
- `MicroMaterialRegistry$IMicroMaterial$class` and its four statics.
- `TRandomUpdateTick$class`, including `onWorldJoin` and `$init$`.
- `TScheduledPacketPart$class` and `PacketScheduler$`.
- `IconHitEffects$`.
- `TileCache$` and `TileCache$FlaggedTile$`.
- `ControlKeyModifer$`, `ControlKeyModifer$ControlKeyValue` and `ControlKeyHandler$`.
- `codechicken.multipart.package` / `package$` and `codechicken.microblock.package` / `package$`.
  Their logger aliases are replaced by the corresponding proxy's `logger()`.

Generated-tile helpers removed only from the **raw artifact** are listed separately below; Forge recreates them.
Other retained `$class` bridges and `MODULE$` companions are not covered by this removal decision.

## Additions and default-method changes

| Area | Additive Java entry points |
| --- | --- |
| `IDWriter` | `write(MCDataOutput, int)` and `read(MCDataInput)` |
| `JCuboidPart` | Static `subParts`, `collisionBoxes` and `renderBreaking` implementations for explicit forwarding |
| `JItemMultiPart` | Static `hitDepth` and `onItemUse(part, ...)` implementations |
| `MicroMaterialRegistry` | Static `setupIDMap`, `calcMaxCuttingStrength` and `loadIcons` forwarders |
| `PacketScheduler` / `TScheduledPacketPart` | Static `sendScheduled()` on the facade and `readMask(part, packet)` on the interface |
| `TileMultipart` | `hasDynamicParts` (false by default), `renderStatic`, `renderDynamic` and `randomDisplayTick` hooks for dispatching generated overrides through a stable superclass |
| `MultipartMixinFactory` | Four additional static forwarders: `onCompiled`, `autoCompleteJavaTrait` and the two mangled `ASMMixinFactory` parent helpers. Scala emitted them when the base became Java with its original public JVM access; the Java facade retains them. Existing facade entries are unchanged. |
| `MultipartEventHandler` / `MultipartEventHandler$` | Public `playerLoggedOut(PlayerLoggedOutEvent)` and `playerCloned(PlayerEvent.Clone)` event handlers for placement-modifier state cleanup and transfer |
| `MultipartHelper` | `createPreviewTileFromNBT(World, NBTTagCompound)` builds an uninstalled client composite directly from saved multipart NBT and rejects unsupported parts as a whole; with a null world it only loads and binds parts and recalculates stock microblock render bounds (2.0.0 also broadcast `onPartChanged`, which crashed parts that assume a world) |

Previously abstract JVM interface methods now have Java defaults, allowing inheritance without Scala forwarders:

| Interface | Default methods |
| --- | --- |
| `JPartialOcclusion` | `allowCompleteOcclusion` |
| `TFacePart` | `solid`, `redstoneConductionMap` |
| `JIconHitEffects` | `getBreakingIcon` |
| `TItemMultiPart` | `getHitDepth` |
| `TEdgePart` | `conductsRedstone` |
| `Saw` | `getMaxCuttingStrength` |
| `MicroMaterialRegistry.IMicroMaterial` | `loadIcons`, `canRenderInPass`, `isSolid` |
| `TScheduledPacketPart` | `writeScheduled`, `readScheduled` |
| `PlacementGrid` | `render`, `drawLines`, `glTransformFace` |
| `MultiPartRegistry.IPartFactory2` | `createPartForClientPreview`; defaults to unsupported, while legacy Boolean/function adapters and built-in microblock factories construct their client variant |

`ItemSaw` consequently no longer declares `getMaxCuttingStrength`; ordinary calls still resolve to the default,
but declared-member reflection differs. The same distinction applies to the two `MissingMicroMaterial$` methods above.

The `TNormalOcclusion` super accessor
`codechicken$multipart$TNormalOcclusion$$super$occlusionTest(TMultiPart)` additionally loses `ACC_SYNTHETIC` and
becomes a default returning true, so javac can see and implement it. `NormallyOccludedPart` inherits it rather than
declaring its own. Existing Scala binaries retain their explicit super-chain overrides.

## Recompiling Scala consumers

The [release notes](../RELEASE_NOTES.md#2-silent-behavior-changes-recompiled-scala-trait-composition) list the forwarders a
recompiled Scala part needs and the source syntax that changes. Remaining classfile-level notes:

- `MultiPartRegistry.registerParts(IPartFactory, String[])` and the `IPartFactory2` array overload gain Java varargs
  flags. `BlockMultipart.addCollisionBoxesToList` uses raw `List` rather than `List<?>` to override vanilla. Neither
  changes its raw JVM descriptor.

## Generated tile traits: raw artifact versus Forge runtime

These ports replace Scala interfaces/helpers with concrete Java mixin inputs. Forge rewrites the inputs back into
interfaces and generates implementation helpers. Existing binaries retain the runtime interface calls, but code
recompiled against the **untransformed dev jar** may emit `invokevirtual` or `getfield` against a type that becomes
an interface, causing verification/linkage failures. A transformed compile stub or explicit source guidance is
required before claiming source-compatible downstream rebuilds.

| Raw artifact change | Affected types |
| --- | --- |
| Interface + `$class` → concrete `TileMultipart` subclass | `TSlottedTile`, `TRedstoneTile`, `TTileChangeTile`, `TFluidHandlerTile`, `TileMultipartClient` |
| Interface + `$class` → concrete child mixin input | `TRandomDisplayTickTile` (extends the registered `TileMultipartClient` input) |
| Removed raw `TIInventoryTile$class`; moved implementation into `JInventoryTile` input | `TIInventoryTile` itself remains a Java interface. Source consumers should target it, not the transformed `JInventoryTile` class. |

Inherited/foreign-field and callback workarounds add package-private access shims for redstone, tile-change,
fluid, inventory and both client traits; they are not new consumer APIs. Transformer constraints and shim recipes
are documented in the [maintainer guide](MAINTAINERS.md#trait-and-dispatch-rules).

The client-trait port also deliberately extends the Java-trait transformer:

- Registered Java traits may extend an already registered Java trait; the parent runtime interface participates in
  hierarchy and linearization. A child's `super` call dispatches to the parent trait's implementation, or to the
  base class when the parent trait does not override that method.
- Explicit field accessors are recognized rather than duplicated.
- Transient input fields are excluded from automatic `copyFrom`. Client render caches use this opt-out; their
  generated runtime fields remain ordinary private fields.

## Shared classfile differences

These are accepted once for the migration, not repeated for every otherwise equivalent port:

- Java-authored types lose Scala signature/marker attributes and use Java source-file/debug metadata. Static facades
  and helper classes gain private constructors where Scala emitted none. Java class initializers lack Scala's
  `ACC_PUBLIC`, and singleton publication follows Java initialization rather than Scala's constructor assignment.
- Unreferenced Scala `$$anonfun$`/anonymous implementation classes and private compiler accessors disappear or are
  replaced by Java helpers/lambdas. Their names are not supported API. This does **not** include named compatibility
  bridges or reflective fields: audit those individually. Retained Scala traits still emit their required helpers.
- The `Object[]` renderer bridges on `ItemMicroPartRenderer$` and `ItemSawRenderer$` are ordinary Java methods rather
  than synthetic Scala methods; signatures and dispatch remain available.
- The private scratch `ThreadLocal` fields on `MicroblockGenerator$` and `MultipartGenerator$` lose `ACC_FINAL` so
  their public Scala-trait setters can still replace storage.
- The private `ItemSaw.harvestLevel` field loses `ACC_FINAL` so `setHarvestLevel(int)` can update the same storage as
  the retained getter and existing reflection. Its name, type and visibility remain unchanged.
- TickScheduler's private Scala scheduler types become package-private static nested Java classes, retaining their
  binary names.

## Updating this ledger

Add only a new effective runtime, binary, source or classfile difference, with its consequence and reason for
acceptance. Amend an existing row when a later change supersedes it. Do not add passing test counts, unchanged
behavior, build observations, performance claims or a “no divergence” section for each new port.
