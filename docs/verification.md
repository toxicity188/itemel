# Runtime verification

| Paper server | JVM | Host Adventure | Verification |
| --- | --- | --- | --- |
| 26.4 build 58 | Temurin 25.0.4.1 | 5.2.0 | Native item fixture |
| 26.3 build 273 | Temurin 25.0.4.1 | 5.2.0 | Native item fixture |
| 1.21.4 build 232 | Temurin 21.0.8 | 4.20.0 | Native item fixture |

For Itemel 1.1.0 the library build resolved Paper API 26.4.build.65-alpha and the standalone consumer compiled against 26.4.build.52-alpha. Both builds now select `26.4.1.build.+`.

Runtime tests use native Paper item stacks and registries with a synthetic Player recipient. The matrix covers only the executed fixture. In particular Adventure 4.20.0 predates Lexel's declared MiniMessage 5.2.0 dependency. The results do not establish general binary compatibility across those Adventure versions. Advanced raw component schemas are version-specific.

The 12 JUnit tests cover declaration ownership, component aliases, nested null paths, malformed bases and gaml bindings. The standalone consumer compiles against the local Maven coordinates. Its server fixture checks ownership, locales, numeric contexts, registry rebuilding, custom codecs, raw patches, removal/reset, model data, generic template binding and same-version snapshot restoration. See `verification/consumer/src/main/java/verification/Probe.java` for the assertions.

`HostBindings.java` runs inside the same consumer. It verifies Gaml and Lexel identity after rebuilding, host serializers and deserializers, class and generic provider payloads, compile and render counts, localized builders and atomic registration. It checks that every built-in component ID rejects an external codec. The order check in `Probe.java` verifies that callbacks see native data and rendered text, run in key order on each render and precede the final count. HostBindings also decodes a scalar through a host `ItemDefinition` adapter inside a record containing a map of template lists.

From the checkout root, use JDK 25 to build and verify the local artifacts.

```sh
./gradlew clean test check build javadoc
./gradlew "-Dmaven.repo.local=$PWD/build/verification-repo" publishToMavenLocal
./gradlew -p verification/consumer fixtureFiles
```

Prepare a disposable directory per server with the official Paper server as `server.jar`, an accepted EULA and a loopback-only server.properties. Set `$hostJar` to the [Vault 1.7.3 release JAR](https://github.com/MilkBowl/Vault/releases/tag/1.7.3). This external plugin supplies the verification class loader. Run the following on Windows with JDK 25 tooling on PATH, choosing the server JVM for the version under test:

```powershell
./verification/Run-PaperProbe.ps1 -ServerDirectory $server -HostJar $hostJar -HostMain net.milkbowl.vault.Vault -Java $serverJava
```

The runner creates a local host copy containing the published artifacts and the fixture, schedules assertions on the server thread, then shuts down the disposable server. Itemel itself contains no plugin descriptor, server launcher or plugin lifecycle. Ordinary Gradle builds do not start servers. Configure a separate disposable directory for each execution if worlds must be fresh.

The published Paper JAR relocates only standalone Item-NBT-API 2.16.2 under Itemel's internal package. No minimization is applied. Paper is host-provided, and Adventure, gaml and Lexel retain their original types. Both artifacts provide sources and Javadoc.

The native fixture compares a profile with a texture property by its full serialized compound after restoration. On 26.4 the compound round-tripped identically even when the native stack equality comparison differed. Snapshot fidelity here means preservation of serialized native data. The fixture also restores a bundle containing a nested stack.

To verify Maven POM consumption independently of Gradle Module Metadata, run `./gradlew -p verification/consumer -PpomOnly clean fixtureFiles`. The consumer declares Paper as a compile-only dependency. The published Paper POM and Gradle runtime variant omit the server API.
