# Struck part index

[API index](../API.md)

`BlockMultipart.hitPartIndex(MovingObjectPosition)` returns the index of the part a multipart ray trace struck, or
`-1` if the hit carries no part index.

```java
int index = BlockMultipart.hitPartIndex(hit);
List<TMultiPart> parts = tile.jPartList();
TMultiPart struck = index >= 0 && index < parts.size() ? parts.get(index) : null;
```

See the [compiling example](../../src/test/java/codechicken/multipart/examples/HitPartExample.java).

## Where the index comes from

`TileMultipart.rayTraceAll` asks each part in `jPartList()` order for its own hit. It then wraps each hit's data
with the part's index, so a part that misses still uses up its index. `collisionRayTrace` returns the nearest of those
hits. A hit from `BlockMultipart.collisionRayTrace` or `RayTracer.retraceBlock` on a multipart block goes through the
same path.

The index refers to the tile's part list when the trace ran. Adding or removing parts afterwards makes it stale, so
retrace rather than keeping a hit across ticks. The method reads only the hit. It does not check coordinates, look
up a tile or bounds-check the index. Retrieve the tile at the hit's block yourself, as the example does.

`-1` means the hit is null, a plain `MovingObjectPosition`, or an `ExtendedMOP` whose data is not FMP's index object.
For example, another mod's tile can produce an `ExtendedMOP` with its own data.

## Replacing `reduceMOP`

2.1.0 removed `BlockMultipart.reduceMOP`. `(Integer) BlockMultipart.reduceMOP(hit)._1()` becomes `hitPartIndex(hit)` with
the same value. Keep any `hit instanceof ExtendedMOP` and coordinate checks that protect the tile lookup. The wrapped
data itself is internal to FMP; do not read `ExtendedMOP.data` of a multipart hit.
