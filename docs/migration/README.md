# ForgeMultipart migration status

FMP's move from Scala to Java is complete in the source. 2.0.0 shipped the Java port with the old binary API intact, the
consumers migrated, and 2.1.0 removes that API.

| Document | Purpose |
| --- | --- |
| [Java API](../API.md) and [release notes](../RELEASE_NOTES.md) | Supported entry points, removed members and their replacements |
| [Compatibility audit](COMPATIBILITY.md) | What the pack's mods link and rely on, and the closed adoption ledger |
| [Divergences](DIVERGENCES.md) | Intentional behavior differences from the Scala version |
| [Manual release checks](MANUAL_CHECKS.md) | Client, pack and release validation |
| [Maintainer guide](MAINTAINERS.md) | Build boundaries, trait rules, verification and performance protocol |

## Remaining work

1. **Validate 2.1.0 in game.** The automated suites run headless. Rendering, client startup, old worlds, multiplayer and
   the consumers' own parts need the [manual checks](MANUAL_CHECKS.md) on a client and a dedicated server.
2. **Ship Schematica's migration.** It is merged but was not released when the gates below were checked. A pack that
   takes 2.1.0 with an older Schematica loses its multipart previews.
3. **Drop the Extra Utilities bridges** once Extra Utilities 1.2.12 leaves the pack, replaced by UtilitiesInExcess:
   delete `TileMultipart.partList()` and `MicroMaterialRegistry.getIdMap()`, then empty the expected set in
   `ScalaReferenceTest`. `MaterialRenderHelper$` can be folded into `MaterialRenderHelper` at the same time.
4. **Measure performance.** Follow the [measurement protocol](MAINTAINERS.md#performance-validation); older focused
   results are not whole-pack claims.

## Scala removal gates

Checked against GTNH daily `2026-12-19+899` with Schematica's migrated build.

| Gate | State |
| --- | --- |
| Every consumer of the old API is migrated or replaced | Closed, except Extra Utilities 1.2.12, which links two Scala-typed methods and `MaterialRenderHelper$` |
| A release may break the old binary API | Closed: 2.1.0 |
| FMP's own storage, models, traits and callers use Java | Closed |
| Static methods that consumers call survive the removal of their companions | Closed: `AbiResolutionTest` resolves every reference in the scan |
| No FMP class or generated class needs Scala | Closed, except the two Extra Utilities bridges: `ScalaReferenceTest` for the compiled classes, `runFunctionalTestServer` for the generated ones |
| Migrated consumers pass old-world, packet, client and dedicated-server checks against the result | **Open**: see the manual checks |
