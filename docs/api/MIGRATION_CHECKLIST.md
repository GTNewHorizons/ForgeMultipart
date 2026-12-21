# Consumer migration checklist

[API index](../API.md) · [Release notes](../RELEASE_NOTES.md)

Use this when moving a mod from the Scala API to FMP 2.0.0 or later. It is a release checklist, not a replacement for the
method-specific guides linked from the API index.

## Before editing

- [ ] Inventory source and reflective references to `codechicken.multipart` and `codechicken.microblock`, including
  inherited traits, companion objects, `$class` helpers and private fields.
- [ ] Preserve published part/material IDs, NBT keys and packet field order unless the change includes an explicit data
  migration or protocol break.
- [ ] Identify the exact FMP artifact used to compile and run. The Java API first shipped in FMP 2.0.0; require
  `ForgeMultipart@[2.0.0,)` (or a later release containing every method used) in the mod's dependency declaration or,
  for optional integrations, in the version check that gates the compatibility class.
- [ ] If FMP is optional, keep FMP-typed code in a compatibility class loaded only after checking mod presence and a
  supported version. Keep FMP types out of classes loaded unconditionally.

## Change the integration

- [ ] Prefer the documented direct API over companion lookup, private-field access or new reflection.
- [ ] Call generated tile behavior through `TileMultipart` or a stable capability interface such as `IRedstoneTile`,
  `IInventory`, `ISidedInventory` or `IFluidHandler`. Do not compile method or field access against raw classes under
  `codechicken.multipart.scalatraits` or `TileMultipartClient`; Forge transforms those classes into interfaces.
- [ ] For recompiled Scala traits, audit every method formerly supplied by trait linearization. A successful compile is
  insufficient: Java superclass methods can silently win over interface defaults. Apply the explicit forwarders in
  the [release notes](../RELEASE_NOTES.md#2-silent-behavior-changes-recompiled-scala-trait-composition).
- [ ] Use `canPlacePart` followed by `addPart` for normal server placement, and `remPart` for removal. Retain the tile
  returned by additions/removals because generated capabilities can replace the container; final removal returns null.
- [ ] Use `save`/`load` for server persistence and `writeDesc`/`readDesc` or a symmetric custom update for clients.
  Mark persistent state dirty, synchronize client-visible state and notify parts/neighbors only when that state needs
  each effect. See the [custom-part lifecycle](CUSTOM_PARTS.md).
- [ ] Treat `generateCompositeTile`, `setPartList` and `loadPartList` as reconstruction operations. Follow their state,
  binding, installation and notification responsibilities instead of substituting them for ordinary placement.

## Verify the rebuilt consumer

- [ ] Compile against the same FMP artifact required at runtime, then inspect the rebuilt bytecode for references to raw
  transformed trait classes, removed Scala-shaped entry points and private fields.
- [ ] Test optional integration with FMP absent and present. Test a dedicated server separately from a physical client;
  headless Forge coverage does not establish client class stripping, rendering or GPU behavior.
- [ ] Load representative pre-migration saves and exercise placement, updates, removal, chunk reload and movement for
  every changed part or integration. Verify NBT and packet state, generated capabilities and callback order.
- [ ] Run the rebuilt jar in the target pack with the actual interacting mods. Record manual limits instead of treating
  source inspection or isolated tests as full-pack proof.

## Release

The migration is done when the rebuilt jar passes the checks above, a release contains it, and the target pack ships
that release with a compatible FMP. FMP 2.1.0 no longer has the Scala bridges to fall back on.
