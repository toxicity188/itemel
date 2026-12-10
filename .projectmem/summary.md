# projectmem - itemel

_Last updated: 2026-12-10_

## Project purpose
Itemel compiles declarative item definitions into reusable Java templates. On Paper, a template takes a player and a Lexel context and returns a fresh ItemStack. A future Dialog engine can consume the same item and text templates.

## Recent issues
- [DONE] #0002 IDE inspections found static Paper operations invoking the non-null ItemModifier SPI with null player and context; gaml adapters also dereference nullable serializer inputs. (fixed)
- [DONE] #0001 The combined advanced component snapshot check failed on native Paper 26.3 and 26.4. Inspect serialized profile properties and native restore equality. [verification/consumer/src/main/java/verification/Probe.java] (fixed)

## Decisions
- Compile with JDK 25 and emit Java 21 bytecode. Request JVM 25 on the Paper compile classpath because paper-api 26.4.build.52-alpha publishes a JVM 25 variant.
- Follow gaml's stable GitHub Release publication model for both Itemel artifacts, with Vanniktech Central signing and GitHub Packages enabled only in release mode. CI also verifies both local consumer metadata formats.

## Notes
- Itemel 1.0.0 verification: eight API tests and the independent Gradle metadata/POM consumers passed. Vault-hosted native fixture passed on Paper 1.21.4 build 232 (JDK 21.0.8) and 26.3 build 273 / 26.4 build 58 (JDK 25.0.4). See docs/verification.md. [docs/verification.md:3]

## Key files
- `26.4.build.52`
- `26.3`
- `26.4`
- `ItemStack.equals`
- `1.0.0`
- `1.21.4`
- `21.0.8`
- `25.0.4`
- `docs/verification.md`
- `api/build.gradle.kts`
- `paper/build.gradle.kts`

## Open questions
- None logged yet.
