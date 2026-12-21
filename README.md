ForgeMultipart
==============

An API for dynamically handling different functional parts in the one block space, for Minecraft 1.7.10 / Forge.
This is the GT New Horizons fork.

## Using the API

Depend on the dev artifact, for example `com.github.GTNewHorizons:ForgeMultipart:<version>:dev`, alongside GTNH
CodeChickenCore. Start at the [Java API index](docs/API.md): it lists the supported entry points with a guide and a
compiling Java example for each. You do not need Scala in your own mod to use them.

Version 2.1.0 removed the old Scala API. If your mod was built against FMP 1.7.x or still uses Scala types, companions
or `$class` helpers, read the [release notes](docs/RELEASE_NOTES.md) first.

## Building

The codebase is Java, under `src/main/java`. It uses modern Java syntax through Jabel but compiles to Java 8 bytecode
and only uses the Java 8 library.

```
./gradlew build
```

Use `gradlew.bat` on Windows. The [maintainer guide](docs/migration/MAINTAINERS.md) covers the build boundaries,
the Forge functional tests and the full verification sequence. Remaining work after the port from Scala is in the
[migration status](docs/migration/README.md).
