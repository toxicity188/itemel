# projectmem - itemel

_Last updated: 2026-12-18_

## Project purpose
Itemel compiles declarative item definitions into reusable Java templates. On Paper, a template takes a player and a Lexel context and returns a fresh ItemStack. A future Dialog engine can consume the same item and text templates.

## Recent issues
- [DONE] #0009 Align the GitHub Packages release token variable and update the Paper API selector after checking the requested spellings and available versions. [gradle/libs.versions.toml] (fixed)
- [DONE] #0008 Restore Maven Central release CI and remove the temporary GitHub Packages repositories from Itemel and its verification consumer. [.github/workflows/release.yml] (fixed)
- [DONE] #0007 Remove legacy apply(from = ...) settings scripts in Itemel and the verification consumer while retaining exclusive package resolution. [settings.gradle.kts:3] (fixed)
- [DONE] #0006 Temporarily route Itemel releases and first-party dependencies through GitHub Packages, using only GITHUB_USERNAME and GITHUB_TOKEN. Preserve Central CI for later restoration. [.github/workflows/release.yml] (fixed)
- [DONE] #0005 Standardize Itemel packages, schema binding and Paper component compilation while retaining host DI, YAML and prototype behavior. (fixed)
- [DONE] #0004 IntelliJ IDEA reports incorrect non-null assumptions for optional model lists, unstable Paper API calls, record-pattern suggestions and a redundant Kotlin qualifier. [paper/src/main/java/io/github/toxicity188/itemel/paper/PaperComponents.java:204] (fixed)
- [DONE] #0003 Template decoding bypasses the host ItemDefinition adapter and PaperPlan uses a private Gaml instead of host bindings. [api/src/main/java/io/github/toxicity188/itemel/ItemelGaml.java] (fixed)
- [DONE] #0002 IDE inspections found static Paper operations invoking the non-null ItemModifier SPI with null player and context; gaml adapters also dereference nullable serializer inputs. (fixed)
- [DONE] #0001 The combined advanced component snapshot check failed on native Paper 26.3 and 26.4. Inspect serialized profile properties and native restore equality. [verification/consumer/src/main/java/verification/Probe.java] (fixed)

## Decisions
- Compile with JDK 25 and emit Java 21 bytecode. Request JVM 25 on the Paper compile classpath because paper-api 26.4.build.52-alpha publishes a JVM 25 variant.
- Follow gaml's stable GitHub Release publication model for both Itemel artifacts, with Vanniktech Central signing and GitHub Packages enabled only in release mode. CI also verifies both local consumer metadata formats.
- Itemel 1.1.0 retains the injected Gaml and Lexel by identity. Providers bind the source mapping without type once and render borrowed bases, while legacy sources still require exactly type and id.
- Refactor: refactor: unnecessary code [paper/src/main/java/io/github/toxicity188/itemel/paper/PaperComponents.java]
- Keep Itemel's original Gaml and Lexel for all extension and text bindings. Use shape-based sealed variants for literal/context values, record binding for fixed mappings, and one phased contextual codec registry for Paper.
- Refactor: refactor: package abstraction [api/src/main/java/io/github/toxicity188/itemel/ItemBuilder.java]
- Refactor: refactor: package abstraction
- Restore signed releases to both Maven Central and GitHub Packages. Resolve Lexel and gaml from Maven Central in both builds without GitHub Packages read credentials. [.github/workflows/release.yml]

## Notes
- Itemel 1.0.0 verification: eight API tests and the independent Gradle metadata/POM consumers passed. Vault-hosted native fixture passed on Paper 1.21.4 build 232 (JDK 21.0.8) and 26.3 build 273 / 26.4 build 58 (JDK 25.0.4). See docs/verification.md. [docs/verification.md:3]
- gotcha: The Itemel 1.1.0 library build resolved paper-api 26.4.build.65-alpha from 26.4.build.+ while the isolated consumer pins 26.4.build.52-alpha. The published POM omits the server API. [docs/verification.md]
- Itemel 1.1.0 verification passed with 10 JUnit tests, clean test check build javadoc, local Gradle metadata and POM consumers, and HostBindings/Probe on Paper 1.21.4 build 232, 26.3 build 273 and 26.4 build 58. Both module entry points have class major 65. [docs/verification.md]
- New feature: feat: refactoring for DI [api/src/main/java/io/github/toxicity188/itemel/ItemBuilder.java]

## Key files
- `.github/workflows/release.yml`
- `docs/verification.md`
- `settings.gradle.kts`
- `verification/consumer/src/main/java/verification/Probe.java`
- `paper/build.gradle.kts`
- `api/build.gradle.kts`
- `api/src/main/java/io/github/toxicity188/itemel/ItemBuilder.java`
- `api/src/main/java/io/github/toxicity188/itemel/Itemel.java`
- `.agents/skills/code-formatting/SKILL.md`
- `README.md`
- `api/src/main/java/io/github/toxicity188/itemel/ItemelBuilder.java`
- `paper/src/main/java/io/github/toxicity188/itemel/paper/PaperComponents.java`
- `api/src/main/java/io/github/toxicity188/itemel/ItemelGaml.java`
- `.agents/skills/java-code-style/SKILL.md`
- `api/src/main/java/io/github/toxicity188/itemel/ItemSourceProvider.java`
- `api/src/main/java/io/github/toxicity188/itemel/ItemCompileContext.java`
- `api/src/main/java/io/github/toxicity188/itemel/ItemComponentCodec.java`
- `paper/src/main/java/io/github/toxicity188/itemel/paper/PaperPlan.java`
- `docs/api.md`
- `api/src/main/java/io/github/toxicity188/itemel/ItemSnapshot.java`

## Open questions
- None logged yet.
