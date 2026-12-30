# ForgeMultipart maintainer constraints

These constraints explain the build and runtime machinery. The supported API is in the [Java API index](../API.md),
differences from the Scala version are in [DIVERGENCES.md](DIVERGENCES.md), and release checks are in
[MANUAL_CHECKS.md](MANUAL_CHECKS.md). Keep this guide about current mechanisms, not port history.

## Remaining work

1. **Validate 2.1.0 in game.** The automated suites run headless. Rendering, client startup, old worlds and multiplayer
   need the [manual checks](MANUAL_CHECKS.md) on a client and a dedicated server.
2. **Remove the Extra Utilities bridges** once Extra Utilities 1.2.12 leaves the pack: delete
   `TileMultipart.partList()` and `MicroMaterialRegistry.getIdMap()`, empty the expected set in `ScalaReferenceTest`, and
   list their rows in the `REMOVED` allowlist of `AbiResolutionTest`. `MaterialRenderHelper$` can be folded into
   `MaterialRenderHelper`, and the deprecated `registerParts(IPartFactory, ...)` removed, at the same time. Drop the
   Extra Utilities check in `MicroblockRecipeHandler` too: it hides FMP's own recipes while their page exists.
3. **Measure performance** with the [protocol below](#performance-validation).

## Build and runtime boundaries

- Preserve a Java 8 artifact with equivalent startup, gameplay, serialization and network behavior. The target
  modern-runtime policy spans Java 17–26; validate packaged releases on the selected supported runtime. Equal
  throughput across Java versions is not required. The deobfuscated Forge test runner uses Java 8; the current
  modern dedicated-server run tasks are not a substitute for packaged validation.
- `enableModernJavaSyntax = true` is Jabel: newer syntax, compiled to Java 8 bytecode. It does not add library classes.
  Use no API newer than Java 8 and no language feature that needs one (records, sealed types).
- The only uses of the Scala library are the two Extra Utilities bridges, `TileMultipart.partList()` and
  `MicroMaterialRegistry.getIdMap()`. `ScalaReferenceTest` fails on any other reference in FMP's classes, and
  `runFunctionalTestServer` on any in the classes it generates. Forge supplies the library at compile time and runtime.
- Verify that all three `@Mod` annotations in the dev and release artifacts carry the artifact's version.
- GTNHLib is compile-only here. Its fastutil compile classpath does not grant a runtime dependency. Declare that
  dependency explicitly before using fastutil in ordinary code; require profiling evidence for such a change.

## Mixin compiler constraints

- Traits are Java source traits only. `JavaTraitRegistration` rejects a class with a ScalaSignature by name, because
  such a class would otherwise fail later with an unrelated error.
- A trait may extend one other trait, which is registered first if it was not yet; there is no multiple inheritance.
  FMP's client microblock traits are therefore single-parent chains, for example `MicroblockClientTrait` ←
  `TMicroOcclusionClientTrait` ← `CommonMicroblockClientTrait` ← `FaceMicroblockClientTrait`.
- Register traits by name. A class literal can load the untransformed input before FMP rewrites it. This is why
  `MicroblockClass.baseTrait()` and `clientTrait()` return names.
- FMP's microblock traits implement same-name interfaces (`FaceMicroblock`, `CommonMicroblockClient`, ...). Other mods
  link the interfaces, so keep their names and descriptors; the `*Trait` classes are internal.
- Metadata keys distinguish dotted/slashed names; byte-cache publication normalizes and invalidates only that key.
  Parse failures retain bytes, null results are cached, load failures retry, and dump failures follow publication.
  Ordinary duplicate `define` errors remain reflection-wrapped; direct LinkageError handling is case-sensitive and
  its null-message behavior is characterized. Do not silently alter these.

## Contracts to preserve

Other mods link, reflect on or store all of the following. Changing one is a breaking change.

- **Linked members.** Every row of the pack scan in `src/test/fixtures/abi/` keeps resolving, and each owner stays a class
  or an interface as it is now. `AbiResolutionTest` checks this on every build.
- **Names used by reflection.** `TileMultipart`, `BlockMultipart` and `ButtonPart` are looked up by class name.
  `MicroMaterialRegistry.registerMaterial` is found by name alone, so keep exactly one public method with that name.
  `ConsumerReflectionCompatibilityTest` pins it and a few fields that older releases of other mods write.
- **Saved data.** The tile's `parts` list, each part's `id`, the built-in part type strings, and the microblock
  `material` and `shape` fields. Material names are the persistent identity; keep the remaps for renamed ones.
- **Material IDs.** Numeric IDs belong to one run and are agreed at login. `writeMaterialID`/`readMaterialID` and
  `materialName`/`materialID` must round-trip, except that a remapped name gives its replacement's ID, or the missing
  material's if the replacement is not registered.
- **Part order.** The part list, NBT, descriptions, binding and ray-trace hit indices all use one order.
- **Moving a tile.** A live tile can be removed, given new coordinates and reinserted. Parts get `onWorldSeparate`, then
  `onMoved` and `onWorldJoin`, without a new tile object.
- **Placement checks.** `canAddPart` and `canReplacePart` call `occlusionTest(List, TMultiPart)`, which generated tiles
  override. Lifecycle callbacks go through `forEachPart`.

## Trait and dispatch rules

- A superclass method wins over a Java interface default. Audit implementors and existing `super` call sites;
  `PostMicroblock.occlusionTest` is a concrete example. `TScheduledPacketPart.readMask` is the static-helper pattern
  for an interface method shadowed by a superclass.
- Common code must not call a member that Forge strips on one side. The mods hold a side-specific `proxy` instance
  (`MultipartProxy_serverImpl` / `_clientImpl`, and the same for microblocks); call lifecycle methods on that, not on
  static facades. `@SideOnly(CLIENT)` members such as `MicroblockClass.clientTrait()` do not exist on a dedicated server.
- Linked static and instance rows with the same signature force some facades (`FaceMicroClass`, `FacePlacementGrid`,
  `MicroRecipe`) to be static-only classes that hold an `INSTANCE` of a private nested class. Check
  `AbiResolutionTest` before merging the two.
- Keep the `_$eq` setters on `Microblock` and the material classes. They are linked API despite their Scala names.
- Registered Java trait classes become interfaces at runtime. Consumer calls must use stable base/capability
  types, not raw class/field opcodes. See [tile access](../api/TILE_TRAIT_ACCESS.md) and
  [custom trait authoring](../api/CUSTOM_TILE_TRAITS.md).
- Put inherited calls, inherited field access, argument-owned field access and primitive-array allocation in an
  ordinary helper outside the trait transformer. Use `Object` parameters when a trait-to-base cast must survive
  javac; a raw subclass parameter can cause javac to omit the required cast.
- Trait inputs cannot carry an `InnerClasses` attribute; anonymous classes, lambdas and string switches need
  transformer-specific scrutiny. Keep callbacks in named helper classes. Static initializers are rejected.
  Mark runtime-only fields `transient` when generated `copyFrom` must not copy them.
- Abstract mixin methods remain interface contracts until implemented by a later mixin. Source constructors must
  be no-argument; registration removes the superclass call and its argument evaluation but retains field initialization.
- Java API examples must compile against the packaged dev jar with Scala excluded. Do not overload a method whose
  other variant has a Scala type: javac needs the type on the classpath to resolve the call.

## Verification

`AbiResolutionTest` resolves every reference that a pack scan recorded against the compiled classes. A failure means a
shipped mod would no longer link: restore the member, or add the row to the test's `REMOVED` allowlist with a reason
once no supported release needs it. It does not see reflective member lookups; `ConsumerReflectionCompatibilityTest`
pins the known ones.

```powershell
.\gradlew.bat spotlessApply checkstyleTest build
.\gradlew.bat runFunctionalTestServer
.\gradlew.bat --stop
.\gradlew.bat clean spotlessApply checkstyleTest build
.\gradlew.bat runFunctionalTestServer
```

Use the clean run before a release or after removing classes. Stop the daemon if Windows holds build outputs open.
Verify packaged class version 52 and mod-version freshness, including after the release commit.

JUnit reports are under `build/test-results/test/` and `run/server/junit-out/`; inspect counts, failures, errors and
skips. The Forge task rejects missing/failed reports. Keep that CI gate required. Generated dumps are under
`run/server/asm/multipart/`; assert a nonzero expected inventory and investigate differences before normalizing
proven debug/private-name changes. Headless client-body probes do not validate actual client loading or GPU output.

Use Forge for world/registry initialization and FakePlayer cases. Error-path logging needs initialized registries;
shared global state must be restored between tests. Headless class-initialization failures can differ between the
first and subsequent calls, so probes use `LinkageError` rather than one exact subclass. Archived test mods lacking
current registered content need disposable worlds to avoid missing-mapping prompts; restore server configuration.

To refresh the scan, run `java tools/AbiScan.java "<instance>/.minecraft/mods" ForgeMultipart` on JDK 17+, compare
full rows with `src/test/fixtures/abi/gtnh-daily-910-consumers.txt`, and point `AbiResolutionTest` at the new file. A
static resolver cannot see runtime-generated `scalatraits` accessors, which the Forge smoke test covers instead.

## Performance validation

Profile typical, busy and explicitly labeled stress scenes: mixed ticking/redstone tiles, placement/occlusion,
chunk transitions and previews, frame moves, client microblocks/halos, multiplayer packets, startup and first-use
class generation. Historical focused results do not establish current whole-pack gains.

Record world/snapshot, pack and FMP revisions, hardware, JVM/flags/heap, graphics/view distance, part/trait counts and
repeatable actions. Restore equivalent state. Compare baseline versus changed FMP with all other mods fixed. Keep
runtime/configuration fixed and separate cold startup from warmed play, CPU-bound from GPU-bound scenes.

Start with five independent runs per variant, alternate order, match warm-up/measurement/profiling overhead, and
extend noisy runs. Report medians and variability, absolute units and relative differences; derive p95/p99 from
sufficient within-run samples. Include allocation, GC, retained/peak heap, cold latency and packet costs where relevant.
Confirm timing without profiling if overhead matters. A helper ratio is not an FPS/TPS claim.

Before editing, define the hypothesis, measured site and benefit above noise. Keep raw baselines and record commands,
commits, correctness checks, controls, regressions and acceptance decisions. Validate representative pack scenes.
Below-noise results are valid; no fixed speedup target or speculative optimization is required.

The existing focused harness runs with an accepted local server EULA:

```powershell
.\gradlew.bat runFunctionalTestServer "-Pforgemultipart.profileFunctionalTests=true"
jfr summary run/server/forgemultipart-baseline.jfr
jfr view --width 220 hot-methods run/server/forgemultipart-baseline.jfr
jfr view thread-allocation run/server/forgemultipart-baseline.jfr
```

Profile mode overwrites ignored `run/server/forgemultipart-profile.txt` and `forgemultipart-baseline.jfr`.
The text's `startEpochMillis`/`nanos` identify phase windows; allocation counts use HotSpot per-thread counters.
Java 8 recordings expose TLAB events, not `ObjectAllocationSample`, so recent JDK `allocation-by-site` views are
not a valid summary. Consult `ForgeMultipartProfileWorkload` for current workload sizes and phases.
