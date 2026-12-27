# Java migration divergences

Intentional differences from the `1.7.12` Scala reference. Upstream `master` fixes merged since then
(through `1.8.0`) are ported; rows naming an upstream PR record whether the Java fix matches it.
The API that was removed or changed is in the [release notes](../RELEASE_NOTES.md), and checks that need a client are in
the [manual release checks](MANUAL_CHECKS.md).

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
| Chunk scheduled-tick restoration | Reactivates chunks with restored scheduled ticks so their callbacks resume at the saved deadlines. The Scala implementation restored entries without activating their chunk. NBT layout and duplicate-scheduling behavior are unchanged. |
| Scheduled ticks of moved tiles | `TileMultipart.onMoved` hands its parts' pending scheduled and random ticks to the chunk that now contains the tile, keeping their deadlines; moves requested from a tick callback apply after that tick's processing. The Scala implementation left them in the source chunk, so they were lost if it unloaded first, and were saved at the wrong position. Since 2.1.0 they are also kept if the source chunk unloads during the same callback, and a random tick keeps its deadline when a callback moves the tile. Same-world moves only. This fixes a pre-existing Scala bug. |
| Chunks that load or unload during a tick callback (2.1.0) | A chunk loaded by a callback keeps its saved ticks, and a chunk that unloads itself stops ticking. Before, the first could lose its ticks until it was loaded again, and the second kept ticking. This fixes a pre-existing Scala bug. |
| World scheduler clock loading | Retains successfully loaded `schedTime` instead of overwriting it with total world time. Missing or unreadable files still fall back to world time. This fixes a pre-existing Scala bug and preserves the clock used by saved absolute tick deadlines; the file format is unchanged. |
| Converted tile loading | Copies the source tile coordinates to a replacement produced by `MultipartSaveLoad.loadTiles` before assigning its world and validating it. The Scala implementation left converted replacements at their default coordinates. |
| Maximum saw strength | ForgeMicroblock recalculates `MicroMaterialRegistry.getMaxCuttingStrength()` on `FMLLoadCompleteEvent` as well as in its post-init. Saws added or re-tiered in a later post-init now count, so `MicroRecipe.canCut`'s cut-anything exemption goes to the actual strongest saw instead of a stale maximum. This fixes a pre-existing Scala bug; `canCut` is the only reader and runs only when crafting. |
| Placement-modifier player lifecycle | Removes cached control-key state when a player logs out and transfers it from the old player object to its replacement on clone. The Scala implementation retained entries until server shutdown. |
| `IDWriter` before `setMax` | `read`/`write` throw `IllegalStateException` instead of `NullPointerException`. Uninitialized use is unsupported. |
| `PacketScheduler` invalid `maskWidth` | Throws `IllegalArgumentException` instead of `scala.MatchError`. Valid widths remain 1, 2, 4 and 8. |
| `ControlKeyModifer.map()` | The exposed Java map has no Scala default-value wrapper: an absent key returns null from `get`, not false from Scala `apply`. Use `isControlDown` for the unchanged absent-means-false behavior. |
| `registerJavaTrait` abstract inputs | Abstract Java classes are accepted instead of throwing `IllegalArgumentException`. Declared abstract methods become generated-interface contracts without helper bodies; a later mixin must implement them before those members can be invoked. A no-argument abstract-mixin constructor may call an argument-taking superclass constructor; registration discards that direct call and its argument evaluation because the composite invokes the real base constructor first. This enables Java microblock mixins without changing existing concrete registrations. |
| Client-typed members on server-loadable classes | Every member whose signature names a client-only type is `@SideOnly(CLIENT)`, so Forge strips it on a dedicated server and `getDeclaredMethods`/`getMethods` no longer fail with `NoClassDefFoundError`. The port had added an unannotated `TileMultipart.renderStatic(IBlockAccess, Vector3, RenderBlocks)` stub, which broke some server-side `TileMultipart.getDeclaredMethod` (GTNH modpack issue 27893); the reference already left `BlockMultipart` icon/effect overrides, `ItemMicroPart.registerIcons`, `IconHitEffects` and the client packet handlers unannotated. Calling a stripped member on a server now fails with `NoSuchMethodError`; each needs a client type to be useful anyway. `ServerReflectionSafetyFunctionalTest` reflects over every server-loadable FMP class. FMP now requires CodeChickenCore 1.5.3 (ForgeMicroblock declares `CodeChickenCore@[1.5.3,)`, so Forge rejects older versions), which strips the inherited `IClientPacketHandler.handlePacket` on a server; with an older CCC, `getMethods()` on the three client packet handlers still fails there. The consumer that hit this is not a GTNH modpack mod, so matching its exact lookups is best effort; the test guards server-side reflection in general. |
| `registerJavaTrait` members annotated `@SideOnly` | The old Java path ignored the annotation. It now omits opposite-side fields and methods from generated metadata and output, matching Forge and the Scala-trait path; visible and invisible annotation tables are both accepted. If the no-argument constructor is absent, including after Forge has already stripped it, an empty `$init$` preserves the generated initializer contract without running its body. Current-side members are unchanged. |
| Mixin instructions the stack analyser does not support, including primitive `NEWARRAY` (2.1.0) | Still rejected, but with an `IllegalArgumentException` instead of `scala.MatchError`. |
| Unknown packet types in `MultipartSPH` and `MultipartCPH` (2.1.0) | Still rejected, but with an `IllegalArgumentException` instead of `scala.MatchError`. |
| Failed MCPC placement calls in `MCPCCompatModule` (2.1.0) | The reflection exception is wrapped in a `RuntimeException` instead of thrown as is. |
| `MicroMaterialRegistry.getIdMap()` (2.1.0) | Returns a cached copy, rebuilt with the ID map. Writes to it are ignored; they changed the live map before. |
| `ExtendedMOP.data` of a multipart hit (2.1.0) | Holds an FMP-internal object instead of a `Tuple2`. Read the index with `BlockMultipart.hitPartIndex`. |
| `TileMultipart.jPartList()` (2.1.0) | Always unmodifiable. The Scala setter could store a caller's mutable sequence. |
| Hit effects on a block that just became a multipart (2.1.0) | `BlockMultipart.addHitEffects` ignores a hit without a part index. The Scala implementation read part -1, which crashed the client. This fixes a pre-existing Scala bug. |
| `long` and `double` fields in mixin traits (2.1.0) | Work like any other field. Their generated getter and `copyFrom` reserved one stack slot too few, so the composite class failed with a `VerifyError`. This fixes a pre-existing Scala bug. |
| Tile traits with fields that extend another trait or `TileMultipartClient` (2.1.0) | Their generated `copyFrom` calls the direct parent. In 2.0.x it called `TileMultipart`, which failed with a `VerifyError`. The Scala version did not support such Java traits. |
| Trait `super` calls with `long` or `double` arguments (2.1.0) | Dispatched like any other super call. They were not recognized before and stayed untransformed. This fixes a pre-existing Scala bug. |
| Converters and callers that supply parts as a one-shot iterable (2.1.0) | `MultipartSaveLoad.loadTiles` and `MultipartHelper.createTileFromParts` read the parts once. They read them several times before, so conversion could fail or lose parts. This fixes a pre-existing Scala bug. |

## Updating this ledger

Add only a new difference in runtime or error behavior, with its consequence and reason. Amend an existing row when a
later change supersedes it. Removed or changed API goes in the release notes.
