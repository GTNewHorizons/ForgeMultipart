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
