# Reading and visiting multipart parts from Java

[API index](../API.md)

Use `TileMultipart.jPartList()` for ordered collection access, and `forEachPart(Consumer<TMultiPart>)` for callbacks
that skip detached parts. Both methods work on generated tiles.

## Examples

Read all part types in list order:

```java
public static List<String> partTypes(TileMultipart tile) {
    List<String> types = new ArrayList<>();
    for (TMultiPart part : tile.jPartList()) {
        types.add(part.getType());
    }
    return types;
}
```

To visit only parts that are still bound to this tile:

```java
public static List<String> boundPartTypes(TileMultipart tile) {
    List<String> types = new ArrayList<>();
    tile.forEachPart(part -> types.add(part.getType()));
    return types;
}
```

See the [complete Java example](../../src/test/java/codechicken/multipart/examples/PartTraversalExample.java). The
returned name lists are independent copies.

## Collection ownership and ordering

`jPartList()` returns the tile's stored list. It preserves every entry, its index and its object identity, including
detached parts. Use it for indexing, searches, serialization and ordinary iteration. It does not require parts to have
joined a world.

The list is unmodifiable, and additions and removals publish a new one. A previously returned list keeps the old
contents; call `jPartList()` again for the tile's new ones.

For world changes use `TileMultipart.addPart(world, pos, part)` and `tile.remPart(part)`, retaining their returned tile
because adding/removing capabilities can replace the tile instance. To capture independent list storage, use `new
ArrayList<>(tile.jPartList())`; the part objects remain shared.

## Callback behavior

Use the game thread. The default `forEachPart` traversal:

- Captures the current list once and visits it in order. Additions during a callback publish a new list, so the
  current traversal does not visit the added parts.
- Checks `part.tile() == this` immediately before each callback. Parts detached or rebound to another tile are skipped,
  including when an earlier callback replaces the tile and transfers its parts.
- Lets a nested traversal capture the list anew and observe the update.
- Propagates the original callback exception immediately and stops. Side effects already performed remain.
- Has no eager null check: a null callback throws `NullPointerException` only when a part still bound to this tile
  reaches it. Empty lists, or lists of only detached/transferred parts, invoke nothing.

`tile.jPartList().forEach(action)` visits every entry, including detached parts. It is not equivalent to
`tile.forEachPart(action)`. Preserve the consumer's original filtering and callback behavior when migrating.

## Overrides

`forEachPart` is also FMP's own dispatch for ticks, chunk callbacks, part changes and other lifecycle events. Overriding
it in a tile trait affects both those and consumer calls.

## Migrating from the Scala API

2.1.0 removed `operate`. `partList()` remains only for Extra Utilities and is deprecated.

| Existing use | Java replacement |
| --- | --- |
| `partList().size()` / `isEmpty()` / `indexOf(part)` | The corresponding `jPartList()` list method |
| Scala sequence indexing (`partList().apply(index)` or `tile.partList(index)`) | `tile.jPartList().get(index)` |
| Scala iterator for reading/searching every part | Enhanced `for` loop over `tile.jPartList()` |
| `operate(scalaFunction)` callback or override | `forEachPart(javaConsumer)` |
