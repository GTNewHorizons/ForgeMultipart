# Registered part factory lookup

[Java API index](../API.md)

`MultiPartRegistry.getPartFactory(String)` returns the registered `IPartFactory2` for an exact part type name, or
`null` when no factory is mapped.

```java
IPartFactory2 factory = MultiPartRegistry.getPartFactory("mcr_face");
```

Lookup is case-sensitive, uses string equality and reads the current registration map. It neither constructs a part,
logs unknown names, waits for registration nor changes registry state. It does not depend on the numeric network ID
map. Look up after the owning mod has registered its types, on the initialization/game thread; no synchronization is
added. Use published, non-null type names.

The result is the exact registered factory instance, not a copy or a mutable registry view. Do not modify its state.
Registration remains the job of [`registerPartFactory`](PART_REGISTRATION.md); lookup does not expose a replacement,
removal or enumeration operation. An earlier lookup result does not update itself if registry state later changes.

## Choose the construction path

Most consumers should continue using `loadPart(name, nbt)` or `readPart(input)`. Those choose the registered factory's
NBT/server or packet/client method. Their caller still invokes `part.load(nbt)` or `part.readDesc(input)`, respectively,
and later binds/places the part. See [factory and payload contracts](PART_REGISTRATION.md).

Factory lookup is useful when a supported factory subtype provides a specialized construction method. For example,
look up a `MicroblockClass` and call `create(client, materialId)` before loading the saved microblock NBT. Calling
`loadPart` instead would select the server/NBT construction path, even for a client preview. Passing a null packet or
using deprecated `createPart(name, true)` is also unsuitable: microblock packet factories read a material ID from it.

New preview integrations should use the complete [client preview helper](CLIENT_PREVIEW.md). See
[microblock creation](MICROBLOCK_CREATION.md) when a caller specifically needs an unbound microblock.

The [compiling Java example](../../src/functionalTest/java/codechicken/multipart/examples/PartFactoryLookupExample.java)
checks for `MicroblockClass` and creates a fresh unbound microblock. The caller must resolve a valid material ID,
load the part's NBT, prepare the correct composite tile and complete its existing lifecycle. This example only covers
factory selection and construction, not a complete schematic loader. It returns null for an unsupported type.

## Replacing the private registry map

2.1.0 removed the private Scala map `MultiPartRegistry$.codechicken$multipart$MultiPartRegistry$$typeMap` that Schematica
up to `1.13.4-GTNH` reads by reflection. Call `getPartFactory(partID)`, or use the
[client preview helper](CLIENT_PREVIEW.md), which replaces Schematica's complete reconstruction path.

Client microblock creation only works on a physical client: a dedicated server strips `clientTrait()`.
