# Compatibility fixtures

Files below this directory are frozen baselines, not a Gradle source set. They must be reviewed when they change
rather than regenerated automatically, otherwise an accidental change silently redefines the baseline.

## `abi/`

`gtnh-daily-678-consumers.txt` is the constant-pool scan of every mod jar in GTNH daily `2026-08-14+678`, listing
every downstream reference into `codechicken/multipart` and `codechicken/microblock`. Kept for history:
since 2.1.0 its Scala-shaped rows no longer resolve.

`gtnh-2.9.0-rc2-consumers.txt` is the same scan over GTNH `2.9.0-RC-2` (240 jars, `ForgeMultipart-1.7.16.jar`
excluded). It is a superset of the `+678` member, inherited-type and other-type rows; only reflective strings
that GuideNH replaced with direct links dropped out. Also kept for history.

`gtnh-daily-899-consumers.txt` scans GTNH daily `2026-12-19+899` (243 jars, `ForgeMultipart-2.0.1.jar` excluded), with
Schematica replaced by a build of its merged Java API migration (#38), released since as `1.13.5-GTNH`. It adds three
sections that older scans lack: implemented interfaces, members called through an `InterfaceMethodref`, and members
used statically. `AbiResolutionTest` resolves every row against the compiled classes, including field types,
visibility and static or instance use, and checks that each owner stays a class or an interface as its callers expect.
Rows dropped on purpose go in the test's `REMOVED` allowlist with a reason. Make a new scan with `tools/AbiScan.java`;
see the verification section of `docs/migration/MAINTAINERS.md`.

`inherited-abstract-methods.txt` lists, for every type inherited downstream, the abstract methods an implementer must
provide, as of FMP 2.0.1. `AbiResolutionTest` writes the current set to `build/abi/` and fails on any addition.
Removals are compatible; copy the reviewed build output over this file when a change shrinks the set.
