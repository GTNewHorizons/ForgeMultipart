# Compatibility fixtures

Files below this directory are frozen baselines, not a Gradle source set. They must be reviewed when they change
rather than regenerated automatically, otherwise an accidental change silently redefines the baseline.

## `abi/`

`gtnh-daily-678-consumers.txt` is the constant-pool scan of every mod jar in GTNH daily `2026-08-14+678`, listing
every downstream reference into `codechicken/multipart` and `codechicken/microblock`. Regenerate with
`tools/AbiScan.java` and diff against this file at every public-API phase; a member present here but absent from the
port is a linkage break in a shipping mod. See `docs/migration/COMPATIBILITY.md` for the analysis.

`gtnh-2.9.0-rc2-consumers.txt` is the same scan over GTNH `2.9.0-RC-2` (240 jars, `ForgeMultipart-1.7.16.jar`
excluded). It is a superset of the `+678` member, inherited-type and other-type rows; only reflective strings
that GuideNH replaced with direct links dropped out. Diff new scans against this file first, and against `+678`
when a row's history matters.

`gtnh-daily-899-consumers.txt` scans GTNH daily `2026-12-19+899` (243 jars, `ForgeMultipart-2.0.1.jar` excluded),
with Schematica replaced by a build of its merged Java API migration (#38), which is not yet released. It adds two
sections that older scans lack: implemented interfaces and members called through an `InterfaceMethodref`.
`AbiResolutionTest` resolves every row against the compiled classes and checks that each owner stays a class or an
interface as its callers expect. Rows dropped on purpose go in the test's `REMOVED` allowlist with a reason.

`inherited-abstract-methods.txt` lists, for every type inherited downstream, the abstract methods an implementer must
provide, as of FMP 2.0.1. `AbiResolutionTest` writes the current set to `build/abi/` and fails on any addition.
Removals are compatible; copy the reviewed build output over this file when a change shrinks the set.

## Precompiled binary consumers

When a port changes descriptors that the ABI inventory shows are load-bearing, freeze a consumer compiled against the
reference dev jar here as a class file and load it directly in a test. Recompiling a consumer against the port would
hide exactly the linkage failure the fixture exists to catch.

`ReferenceScalaPartialOcclusion` was removed together with the `JPartialOcclusion$class` bridge once the inventory
showed no downstream consumer of that helper. The trait helpers that do need this treatment are listed in
`docs/migration/COMPATIBILITY.md`.

### `ReferenceScalaMicroMaterialConsumer`

`scala/codechicken/multipart/compat/ReferenceScalaMicroMaterialConsumer.scala` reads
`MicroMaterialRegistry$.MODULE$` and calls the instance methods ProjRed links against (`getMaterial(int)`,
`materialID`, `materialName`), plus the `scala.Tuple2` array `getIdMap` that extrautilities links against. It reads
`_1` and `_2` off the raw tuples rather than going through accessors, so the array element type is exercised too.

Compiled with Scala 2.11.5 under Java 8, `-target:jvm-1.8`, against the reference dev jar built at `52ff8ff`
(SHA-256 `122d89cf0a070cfd2325bbbcf4bb4550d6130bb7da1ffba1a3b2e2efea6ec7e5`). Class-file SHA-256 is
`e66be14e6422277cc9567acf8e96a26e419abf5ec6582085c8c6e32cc60aa599`, stored as
`src/test/resources/compat/ReferenceScalaMicroMaterialConsumer.class.b64`.

### `ReferenceScalaItemMicroPartConsumer`

`scala/codechicken/multipart/compat/ReferenceScalaItemMicroPartConsumer.scala` reads `ItemMicroPart$.MODULE$` and
calls the four companion methods ProjRed links against: both two-argument `create` overloads, `getMaterial`, and
`getMaterialID`.

Compiled with Scala 2.11.5 under Java 8, `-target:jvm-1.8`, against the reference dev jar built at `fdfd776`
(SHA-256 `c3bb8a18ab961a24989d895ade59dc358581c82eec8ecf925256e164eae0ab03`). Class-file SHA-256 is
`967c6c2041c43896f624b60ce74c424575a303eed79c29c8fe60a6344f97dc71`, stored as
`src/test/resources/compat/ReferenceScalaItemMicroPartConsumer.class.b64`.

### `ReferenceScalaMultipartSaveLoadConsumer`

`scala/codechicken/multipart/compat/ReferenceScalaMultipartSaveLoadConsumer.scala` reads
`MultipartSaveLoad$.MODULE$` and calls the `loadingWorld` getter and setter that ProjRed links against.

Compiled with Scala 2.11.5 under Java 8, `-target:jvm-1.8`, against the reference dev jar built at `471c767`
(SHA-256 `1f571035283b5ca9120bf817f00ce961ebcbae258d901fb8ee9147636f71a481`). Class-file SHA-256 is
`27543f97e0973f042c3867c1aa0ae5598324c60c895c8d9a7ea5a6cea2f5ee70`, stored as
`src/functionalTest/resources/compat/ReferenceScalaMultipartSaveLoadConsumer.class.b64`.

### `ReferenceScalaBlockMicroMaterialConsumer`

`scala/codechicken/multipart/compat/ReferenceScalaBlockMicroMaterialConsumer.scala` calls the
`BlockMicroMaterial$.MODULE$` key/default methods and the `MaterialRenderHelper$.MODULE$` pass accessors used by
downstream Scala code.

Compiled with Scala 2.11.5 under Java 8, `-target:jvm-1.8`, against the untouched classes at `1939159`
(reference dev-jar SHA-256 `3dfb365ee96603dec74e22787ba17e324792410265b85afd103b07aa57ddf8f6`). Class-file
SHA-256 is `710f925a5b4bd44e337672b6c4a3c7a0dddf0c5e31287989c4774c34cf628fa8`, stored as
`src/test/resources/compat/ReferenceScalaBlockMicroMaterialConsumer.class.b64`.

### `ReferenceScalaMultipartGeneratorConsumer`

`scala/codechicken/multipart/compat/ReferenceScalaMultipartGeneratorConsumer.scala` calls
`MultipartGenerator$.MODULE$.generateCompositeTile(TileEntity, scala.collection.Iterable, boolean)` and the
one-argument `registerPassThroughInterface` companion method. GuideNH and Schematica depend on the former through
reflection; shipping Scala consumers link directly to the companion registration path.

Compiled with Scala 2.11.5 under Java 8, `-target:jvm-1.8`, against the untouched classes at `2f4972e`
(reference dev-jar SHA-256 `69c0723afd70ab6208b97e5fab12062bfb28a941dfae12575c5d61274102ef6f`). Class-file
SHA-256 is `b0f540b063bd6fffcc2a1462d72de1f31b4c8a68caa92ac9298dfdf18a9eb24f`, stored as
`src/functionalTest/resources/compat/ReferenceScalaMultipartGeneratorConsumer.class.b64`.

