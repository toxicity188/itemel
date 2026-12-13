# Itemel — implementation specification and agent instructions

## 1. Purpose and scope

Itemel is a reusable Java library for compiling declarative item definitions into contextual item templates. It combines gaml's YAML binding, Lexel's Adventure text templates and shared Context, and Paper's item APIs with Item-NBT-API for advanced data. Its main contract is `(P, Context) -> I`; on Paper this is `(Player, Context) -> ItemStack`. A source is compiled once and rendered for individual recipients. A future Dialog UI library will consume Itemel and Lexel together; no Dialog, inventory GUI, UI navigation, command framework or screen implementation belongs in Itemel.

Use project name `itemel`, group and base package `io.github.toxicity188.itemel`, the version in `gradle.properties`, and MIT licensing unless existing repository instructions specify otherwise. Only two Gradle subprojects are in scope: `api` and `paper`. Do not add Fabric, Bukkit/Spigot-specific alternatives, Velocity, NeoForge, Kotlin DSL, a separate gaml module, a test-plugin subproject, or any independent plugin/mod bootstrap. Consumers initialize Itemel in their own plugin lifecycle. Test fixtures and an isolated artifact consumer may live under test sources or a standalone verification directory without becoming additional published modules.

Read repository instructions, existing source, dependencies and tests before changing anything. Preserve user changes and style. Prefer the smallest cohesive implementation, reuse public APIs and do not introduce NMS or CraftBukkit dependencies. Reports and communication are Korean; source identifiers, Javadoc, README and guides are English. Do not commit, push, release, publish remotely, or modify upstream repositories without explicit permission.

Apply the repository skills in `.agents/skills/code-formatting/SKILL.md` and `.agents/skills/java-code-style/SKILL.md`. Keep Java source in UTF-8 with LF endings and four-space indentation. Use one field per line for multi-field records. Import types unless names collide. Give each package an English `package-info.java` with `@NotNullByDefault`. Document public ownership, callback timing, nullability, failure modes and introduction versions. Keep the migration table in `docs/api.md` and the standalone consumer synchronized with package changes.

## 2. Reference projects and dependency verification

Inspect actual release source, artifact metadata and public signatures, not merely README examples or development branches:

- gaml: https://github.com/toxicity188/gaml — YAML Tree, TypeToken, GamlBuilder, serializers/deserializers and configuration management.
- Lexel: https://github.com/toxicity188/lexel — ComponentDefinition, LocalizedDefinition, ComponentTemplate, Context, LexelGaml, dictionary and locale support.
- Item-NBT-API: https://github.com/tr7zw/Item-NBT-API — NBT.get/modify, getComponents/modifyComponents, itemStackToNBT/itemStackFromNBT, parseNBT. Release 2.16.2 explicitly adds 26.4 support: https://github.com/tr7zw/Item-NBT-API/releases/tag/2.16.2. Check actual artifacts and lower-version support.
- Paper: https://github.com/PaperMC/Paper ; https://docs.papermc.io/paper/dev/data-component-api/ ; https://jd.papermc.io/paper/26.4/ — ItemStack, ItemMeta, registries, data components, PDC, serialization and version-specific contracts.
- Adventure: https://github.com/PaperMC/adventure — Component and style semantics.

Resolve compatible released dependency versions before implementing. Do not assume a source branch API is released. Pin versions in the catalog, including a concrete Paper build where available. Report unresolved repositories, pre-release dependencies and incompatible API or JVM requirements honestly.

## 3. Build and module boundaries

Use Gradle Kotlin DSL, wrapper, `gradle/libs.versions.toml` for centralized dependency/plugin versions, and `buildSrc` precompiled convention plugins for shared Java, tests, licensing, Javadoc and publication. Import the same catalog into buildSrc where necessary. Keep subproject scripts small. Use Vanniktech Maven Publish if consistent with repository conventions; publish `io.github.toxicity188.itemel:itemel-api` and `io.github.toxicity188.itemel:itemel-paper`, with sources/Javadoc JARs, MIT license and required third-party notices. No actual remote publication.

- `api`: generic public engine, templates, declarative definitions, registry contracts, common compilation orchestration and gaml adapters. Depends on Lexel core and gaml (and Lexel gaml integration where needed); no Bukkit/Paper, NBT-API or native Minecraft types, including in signatures. Expose dependencies as `api` where their types are public. Do not duplicate Lexel text definition decoding or gaml tree and binding implementations.
- `paper`: exposes api transitively, provides typed Paper entry points and implementations. Paper API is host-provided (`compileOnly`/`compileOnlyApi` as appropriate). Item-NBT-API is an implementation dependency; do not expose its types publicly. Prefer an internally shaded/relocated standalone NBT API artifact if supported by upstream packaging, preserving notices and verifying reflection/mappings/resources; never shade the NBT plugin artifact as an independent plugin. Alternatively use a documented external dependency with explicit runtime checks if isolation cannot be verified. No relocation of shared Adventure, Lexel, gaml or Bukkit/Paper API types. Avoid `minimize()` on reflection-heavy dependencies. Verify POM and Gradle metadata match the selected artifact, with no duplicate unrelocated classes or erroneous runtime dependencies.

### Compatibility policy

Primary target is Minecraft/Paper 26.4. Build using JDK 25, aim for Java 21 bytecode in both modules wherever the selected APIs permit; never emit Java 25-only bytecode in a class intended to load on Java 21. Test on the actual server JVM required by each version. Proposed lower-version compatibility range is Paper 1.21.4 through 26.4, subject to real verification of Lexel/Adventure, gaml, Item-NBT-API, Paper runtime and dependency linkage. At minimum attempt a representative 1.21.x server and an earlier 26.x server in addition to 26.4. Do not claim all intervening versions are tested. If a lower baseline cannot be supported, explain why, retain compatibility wherever feasible, and publish an accurate matrix of tested versions, JVMs and feature limits. Do not claim Spigot/Folia support without verification.

Use stable ItemMeta/ItemStack APIs for common operations where they preserve semantics. Data Component APIs are version-specific. Isolate calls to newer types/methods behind small internal adapters or capability checks; older runtime paths must not eagerly resolve absent classes/fields/methods. Do not reference modern constants from a common static initializer. Prefer actual capability/registry checks over version string assumptions; use version-specific adapters only when needed. If a feature cannot be represented faithfully on a runtime, throw a contextual unsupported-feature exception at compilation when possible, otherwise render; never silently discard configured data. Fallback is allowed only when semantically equivalent and tested. No broad catch of LinkageError/Throwable around the engine. Optional integrations may catch narrowly scoped linkage/initialization failures with the integration name and cause, leaving independent features usable. Document platform-thread restrictions for item access and callbacks.

## 4. Public API contracts

The following signatures describe intended API shape; adjust only where actual upstream contracts require it and document changes. Prefer immutable records for value models, interfaces for platform contracts, JetBrains annotations consistent with existing projects, and explicit ownership/nullability semantics.

```java
@FunctionalInterface
public interface ItemTemplate<P, I> {
    @NotNull I build(@NotNull P player, @NotNull Context context);
    default @NotNull I build(@NotNull P player) {
        return build(player, Context.empty());
    }
}

public interface Itemel<P, I> {
    ItemTemplate<P, I> parse(ItemDefinition definition);
    ItemBuilder<P, I> itemBuilder();
    ItemRegistry<P, I> registry();
    Lexel<P> lexel();
    Gaml gaml();
    ItemSnapshot snapshot(I item);
    I restore(ItemSnapshot snapshot);
    ItemelBuilder<P, I> newBuilder();
}
```

Use `PaperItemel.builder(gaml, lexel)` to retain the host Gaml and Lexel by identity through engine creation and `newBuilder()`. The one-argument overload creates a binder with `ItemelGaml.builder().create()`. Preserve exact host adapters when binding nested templates. Consumers bootstrap directly after Paper registries are available.

```java
var lexel = BukkitLexel.builder().create();
var gaml = ItemelGaml.builder().create();
var itemel = PaperItemel.builder(gaml, lexel).create();
var template = itemel.itemBuilder()
    .material("minecraft:diamond_sword")
    .amount(1)
    .name("<gold>Dragon Sword")
    .lore("<gray>Owner: [player:name]", "<red>Damage: [context:damage]")
    .unbreakable(true)
    .glint(true)
    .build();
var item = template.build(player, Context.builder().put("damage", 120).build());
```

Builder and YAML must converge on the same definition and compile path. Provide `definition()` or equivalent to obtain a serializable definition from declarative builders; do not claim a callback can be serialized. Builders are mutable; engines snapshot their settings and registrations. `newBuilder()` copies definitions, not stale compiled plans linked to an earlier engine. Non-null player/context required for engine-owned templates. Returned ItemStack must be independent on every build, including static templates and externally sourced items; never share mutable base items or mutate supplier-owned stacks. Caller-defined template callbacks must honor the same contract when used directly; engine wrappers defensively copy externally supplied base items as appropriate. State whether exposed collections are defensive snapshots, unmodifiable views, or mutable copies. Do not call arbitrary callbacks from a thread not permitted by the platform.

## 5. Declarative item model and schema

Define immutable `ItemDefinition`, a separate `ItemSnapshot`, and a declarative source descriptor if required. Use namespaced keys as strings (no Bukkit types in api). Keep fixed convenience fields small and put extensible data into a component registry rather than a giant record covering every vanilla version. Preserve YAML tree types and defensively copy mutable tree nodes on ingress/egress; document shallow vs deep ownership. Reject unknown fields, invalid keys, ambiguous combinations, null values unless explicitly allowed, non-item/AIR materials and invalid amounts. Choose and document a strict positive amount policy; validate against effective max stack size after modifiers. Do not silently clamp, overflow or coerce incompatible numeric values.

Canonical YAML example:

```yaml
material: minecraft:diamond_sword
amount: 1
name:
  value: '<gold>Dragon Sword'
  lang:
    ko_kr:
      value: '<gold>드래곤 검'
lore:
  - '<gray>Owner: [player:name]'
  - value: '<red>Damage: [context:damage]'
    lang:
      ko_kr:
        value: '<red>공격력: [context:damage]'
unbreakable: true
glint: true
item-model: myplugin:weapons/dragon
custom-model-data:
  floats: [1001.0]
  strings: [dragon_sword]
  flags: [true]
  colors: ['#55FFFF']
components:
  minecraft:damage: 10
  minecraft:enchantments:
    minecraft:sharpness: 5
custom-data-snbt: '{myplugin:{id:"dragon_sword",level:10}}'
```

`name` means custom name, distinct from vanilla `item_name`. Accept Lexel string shorthand and object definitions for both names and each lore line. `lore: []` explicitly sets empty lore; omitted lore leaves base unchanged. Preserve explicit false, zero and empty values where valid. Define decoration behavior: preserve authored styles; if suppressing vanilla default italic as a convenience, apply only an explicit documented option or default with tests, never overwrite explicit italics. No serialized plain-text round trip for Adventure Components. `item-model`, modern custom model data lists, `glint`, `unbreakable`, and `hide-tooltip` convenience fields map to their canonical component keys. Alias convenience and `components` forms are mutually exclusive for the same key. Invalid normalized duplicate keys fail. Do not conflate custom data, PDC, and vanilla data components.

### Sources and named item registry

Choose exactly one base with `material` or `source`. The built-in Minecraft source and legacy `ItemSource` resolvers require exactly `type` and `id`. An `ItemSourceProvider` receives the detached mapping without `type` and binds it once through the host Gaml. Keep variable payloads as YAML trees. Use gaml records for closed schemas and select sealed variants by shape. Resolve static source identifiers at compile time where possible. Dynamic source suppliers receive player and Context, are evaluated only at render, and their results are copied before modification. Unknown source type/id and null/empty result fail with useful diagnostics. A custom source may describe whether it is static only if it guarantees a stable owned prototype. Do not cache arbitrary callbacks.

Provide `ItemRegistry<P,I>` with `get`, `contains`, `keys`, `entries` and a builder supporting definitions and optional callback templates, `putAll`, `remove`; reject duplicates rather than silently overwrite. Source-based definitions recompile against new engine settings. Missing key lookup returns null or a documented Optional, while explicit references to missing keys fail. Named items may be loaded from a top-level `items` mapping. Do not add recursive inheritance/references merely for convenience; if named references are offered, resolve forward references safely and bound cycles/depth, with path diagnostics. No separate item YAML configuration reload service needed: consumers load definitions through gaml, build and validate a new Itemel, then swap references. Document that existing compiled templates retain their original engine.

## 6. Component codec and modifier registry

Register built-ins and extensions by canonical ID using the same contextual compilation contract. Adapt legacy three-argument codecs at registration.

```java
public interface ItemComponentCodec<P, I> {
    ItemModifier<P, I> compile(YamlElement element, Lexel<P> lexel, String path);

    @FunctionalInterface
    interface Contextual<P, I> {
        ItemModifier<P, I> compile(YamlElement element, ItemCompileContext<P, I> context);
    }
}
@FunctionalInterface
public interface ItemModifier<P, I> {
    void apply(P player, Context context, I item);
}
```

Use actual gaml YamlElement imports. `ItemCompileContext` supplies the existing Lexel, definition/component path, and appropriate validation/compilation services; avoid exposing mutable global registries or server internals. Codecs compile once, validate shape and type, and return reusable modifiers. Provide an explicit internal static/dynamic distinction or equivalent compile plan; never infer static safety merely from a callback's class. Public registration rejects duplicate built-in keys unless an explicit documented replacement API is used. Custom codecs may register plugin namespaced keys and modify the item without NBT API types crossing the public boundary. Document whether custom codecs can encode values; minimum required YAML serialization is source-definition round trip, not arbitrary reverse engineering of callback effects.

Implement practical built-ins for names/item name/lore, enchantments, damage/max damage, unbreakable, glint override, item model, modern custom model data, max stack size, hide tooltip, and useful tooltip controls supported by runtime. Add typed codecs for dyed color, profile/skull (UUID/name/texture without network access at render), potion contents, attribute modifiers, food/consumable and equippable where actual API permits; advanced forms may initially use raw SNBT if documented and tested, rather than inventing unverified universal schemas. Document every supported key, accepted shape, unit, type, ranges, version requirements, fallback and rejection behavior. Unknown keys in typed `components` require registered codecs; unknown raw vanilla IDs must be validated by the runtime and not silently dropped.

`remove-components` removes even material defaults; `reset-components` restores the material prototype; omission leaves unchanged. Use native unset/reset when available, or a tested equivalent; do not implement remove by merely deleting a patch key (that restores defaults). Reject a key appearing in set/remove/reset simultaneously. Detect conflicts across convenience fields, typed codecs, raw component patches and explicit custom data where keys are inspectable. Raw/typed overlap should fail by default; if a deliberate override facility is needed, make it explicit with deterministic order and test it. No incidental YAML map order dependence. Document dependency ordering such as max damage before damage and max stack size before final amount validation. Reject invalid cross-component combinations through validation rather than silently normalizing.

## 7. Advanced NBT and raw components

Use modern Item-NBT-API methods, not legacy NBTItem wrappers unless unavoidable. On 1.20.5+, NBT.get/modify accesses custom data; getComponents/modifyComponents accesses vanilla component patches. Distinguish `components-snbt` (SNBT compound of component patch entries) from `custom-data-snbt` (compound inside minecraft:custom_data). A YAML string with SNBT preserves byte/short/int/long, typed arrays, nested compounds and homogeneous lists without designing a lossy generic YAML-to-NBT converter. Example:

```yaml
material: minecraft:diamond_sword
components-snbt: |
  {"minecraft:max_damage":8192,"minecraft:damage":0}
custom-data-snbt: |
  {myplugin:{id:"legendary_sword",level:10}}
```

Do not claim arbitrary SNBT is version portable. Validate syntax and the actual runtime codec, including failure/null result from itemStackFromNBT. If a runtime decoder silently ignores malformed entries, validate by checking resulting components or reject unsupported input; do not claim preservation without evidence. Handle patch removal markers explicitly or reject them in raw input and direct users to remove-components; never conflate removal and reset. No raw override of base ID/count/DataVersion outside the snapshot format. Treat raw SNBT as trusted administrator config, not arbitrary player-provided data. Bound input size/nesting where possible without rewriting SNBT parser. Do not interpolate MiniMessage, context strings or player data into raw SNBT. Static raw patches should be parsed and applied once per static prototype where possible, not every render. For dynamic bases, parse/cache immutable source or safely copied NBT and batch operations rather than repeated item conversion. Never let a scoped NBT object escape or share mutable NBT across renders. NBT.modifyComponents round-trips the entire item and sets meta; verify actual preservation of patch removals, custom data and unknown components. If this path loses state, use an owned whole-item reconstruction path and validate it, not repeated stale meta application. Do not retain ItemMeta across NBT or Data Component updates. Obtain current meta and apply it in a controlled phase, with regression tests for mixed operations.

## 8. Dynamic values and Lexel integration

All text uses the caller's existing `Lexel<P>` and `Context`; compile `ComponentDefinition` once and reuse `ComponentTemplate` for name, item name and lore. Exact locale/language/default fallback is delegated to Lexel. Preserve literal insertion safety and existing Component style/events. Do not evaluate text merely to parse it back into numeric or boolean values.

For non-text values support literals and an explicit typed Context-reference form for commonly dynamic scalar fields (amount, damage, etc.), e.g. `amount: {context: reward_amount}`. Define exact types, missing/wrong-type errors, finite/range/integrality validation and no implicit numeric string coercion. Allow code-based dynamic providers/Modifiers via the SPI; arbitrary callbacks are not serializable. A `molang: 'q.reward_amount'` numeric form is desirable only if the selected Lexel release provides a public typed numeric evaluation API or the user separately authorizes a minimal upstream addition. Verify actual release first. Do not access Lexel internals, duplicate Molang parsers/query registries, introduce an independent evaluator, or parse a rendered Component back into a number. If unavailable, document the limitation and implement typed Context values now; report a proposed upstream NumericTemplate API separately. No upstream modification in this task. Boolean/number conversions must be explicit, bounded and type-safe. Do not claim Molang support for non-text fields merely because Lexel supports textual Molang placeholders.

## 9. Compilation, rendering, performance and errors

Compile declarative schema, registry/source lookup, text templates, typed codecs and raw patches once. Validate static material, item validity, static components and conflicting keys before handing a template to callers when platform state permits. Follow the application order in section 11. Validate the final stack and count before returning an owned item. Static stages can be hoisted into a cached prototype only when that preserves precedence and behavior; no static stage may depend on player/context or dynamic source output. Never let a failure return a partially built item or mutate caller-owned state. Clone the static prototype every render, including entirely static templates. Do not cache per-player output. Avoid per-render YAML parsing, SNBT parsing, reflection lookup and repeated ItemMeta/NBT round trips; measure before adding complexity. Do not assume Paper APIs are thread-safe merely because a template is reusable.

Provide `ItemParseException`, `ItemRenderException` and contextual unsupported-feature diagnostics (subtype if useful). Include definition or registry key, YAML path/component ID, and underlying cause. Distinguish schema errors, unavailable version features and runtime callback failures. Never swallow errors or return AIR as fallback. Define whether null/empty snapshot input is rejected; initial scope rejects it unless explicit documented support is added. Keep callback/render state local. Public APIs describe ownership, mutation, nullability, threading, exceptions and caching.

## 10. YAML serialization and gaml adapters

Provide `ItemelGaml` in api for definition and snapshot serializers/deserializers and template deserializer registration. Follow actual gaml builder and adapter signatures, e.g. `registerDefinitions(GamlBuilder)`, `registerSnapshots(GamlBuilder)`, `registerTemplates(GamlBuilder, Itemel<P,I>, TypeToken<ItemTemplate<P,I>>)`. Supply individual adapter factories where useful. Register exact generic type, test nested record, list, map and generic fields. Reuse LexelGaml's definition decoder/adapter for names and lore; if source serialization is not offered upstream, write the minimal symmetric encoder of ComponentDefinition/LocalizedDefinition, not a second text engine. Retain original declarative definitions and raw component trees. Definitions round-trip semantically (including explicit false, empty lore, translations and SNBT); comments and exact YAML formatting are not promised by object serialization. Follow gaml's nullability contract and error path semantics. No automatic serialization of arbitrary executable ItemTemplate or Java lambda. A definition-backed template can expose its original definition if useful, but generic template serialization must not imply callback round-trip. Use a distinct `ItemSnapshot` for already rendered items; do not overload a declaration with opaque snapshot fields.

### Snapshot format

Create snapshots with `ItemSnapshot.snbt(version, data)` and use `ItemSnapshot.SNBT` for the format identifier. Preserve explicit format and data version metadata, with an SNBT representation produced by Item-NBT-API as the human-inspectable baseline. Example (illustrative, actual NBT structure/version from runtime):

```yaml
format: snbt
minecraft-version: '26.4'
data: |
  {id:"minecraft:diamond_sword",count:1,components:{"minecraft:damage":5}}
```

Preserve embedded DataVersion and all fields produced by upstream; never fabricate data version values. `snapshot(I)` captures detached data, `restore(ItemSnapshot)` creates a fresh item and rejects invalid/null decoded data. Verify same-runtime round trips for amount, names/lore/styles, custom data, data components, explicit removals and nested item data. If SNBT cannot reliably preserve a supported component, provide a documented Paper `serializeAsBytes`/`deserializeBytes` Base64 snapshot format as lossless alternative and clearly distinguish fidelity guarantees. Do not promise arbitrary version migration, downgrade, or modded component support. Verify actual upstream DataFixer behavior before documenting forward migration; reject unsupported newer snapshot versions or provide a documented explicit policy. Do not parse full item SNBT as a declarative template. Provide Paper-side exact ItemStack gaml adapter registration if useful to directly bind actual ItemStack fields using the snapshot codec; keep Paper types out of api. Test both definition and concrete snapshot YAML round trips.

## 11. Paper implementation and external lifecycle

Keep Itemel, ItemelBuilder, ItemBuilder, ItemTemplate and ItemRegistry at the root. Put declarations and component keys in `definition`, extension contracts in `provider`, detached item data in `snapshot`, bindings in `gaml` and failures in `exception`. Keep PaperItemel and PaperItemelGaml in `paper`.

Use ItemDefinition constants and ItemComponent IDs and aliases for schema keys. PaperCodecs registers each compiler and its phase. PaperComponents binds native records. PaperCompiler checks conflicts and orders modifiers. PaperPatch owns raw and custom SNBT merges. PaperPlan caches the fixed prefix and validates owned stacks. Apply raw patches, custom data, removals, resets, maximum damage and other data in that order. Apply text before extension callbacks and amount after them. Without callbacks, apply amount before text. Sort each component phase by canonical ID. Never hoist a provider or extension callback into a prototype.

No JavaPlugin subclass, plugin.yml, paper-plugin.yml, auto-registration, listener, command, scheduler, GUI or server singleton owned by Itemel. Consumers create the engine after server registries are available, on the correct platform thread, and decide how to send/give/display items. Optional integrations are explicit. If using relocated Item-NBT-API, verify initialization works when embedded in a consumer plugin, and do not rely on a plugin named NBTAPI unless explicitly documented as an external dependency. Do not introduce NMS reflection of your own merely to duplicate NBT-API. Keep newer Paper-only API linkage confined to the code paths that actually use it.

## 12. Verification

Use JUnit and small focused regression cases. Unit tests in api cover schema validation, gaml definition/snapshot binding and nested generics, source and component registry registration/copy behavior, immutable definition ownership, compile-once behavior, typed context validation, and fake platform ownership semantics where useful. Paper tests must exercise actual supported behavior; mocks may verify orchestration but cannot prove native component/NBT serialization. Provide an opt-in server-backed integration fixture or documented reproducible external-plugin harness, outside the published modules; no test-plugin module and no automatic server start during ordinary build/check. Test on actual server builds where available and distinguish executed integration tests from examples. At minimum cover:

- fresh independent ItemStack from repeated renders, including mutated first result, dynamic source result ownership, and no leaked state between recipients;
- localized name, lore and item name; text injection safety, decoration preservation, shared dictionary, Context and text Molang;
- literal and typed Context amount/damage; missing/wrong type, non-finite, fractional, overflow, and stack-size bounds;
- all documented convenience fields and typed codecs, modern model data lists, invalid registry keys, unknown/duplicate components, remove vs reset vs omission, conflict ordering;
- raw SNBT syntax/type preservation, custom data vs vanilla components, nested compounds/arrays, invalid component schema, failure when unavailable, mixed ItemMeta and NBT changes without lost data;
- static prototype caching without per-render parsing, dynamic source execution timing, no caller-owned mutation;
- registry snapshots/newBuilder recompilation, forward/cycle behavior if references are implemented;
- definition YAML round trip including source, translations, custom codec trees, empty/false and raw SNBT; exact generic template binding in nested records/maps/lists; concrete snapshot serialization/restore including count and removal markers;
- primary Paper 26.4 runtime and representative older supported servers; lower-version missing modern feature fails cleanly while basic item generation remains usable; check Java classfile levels and runtime linkage with actual Lexel/Adventure dependencies;
- artifact consumer compiles against the published coordinates with correct POM/Gradle module metadata, no accidental platform runtime dependency, and proper NBT isolation/relocation if used. Verify the actual artifact, not only project dependencies.

Run `./gradlew clean test check build javadoc` and local publication/consumer verification as appropriate. Inspect dependency graphs, JAR contents, bytecode targets and source/Javadoc artifacts. Do not report tests as passed unless actually executed successfully. If dependency downloads, server builds, network, EULA or runtime constraints prevent integration testing, report exact failure and untested matrix entries. Do not automate EULA acceptance without authorization.

## 13. Documentation and completion

Provide README and docs covering installation/bootstrap, item-template and builder, YAML schema and all fields, text/localization/context, registry and sources, custom codecs, data components and SNBT, serialization/snapshots, compatibility matrix, packaging and verification. Include complete compilable Java examples and YAML examples, with exact dependency coordinates and repositories. Include Javadoc for public APIs and document version-specific features, errors and ownership. Demonstrate how an external plugin obtains a template and gives an ItemStack; do not implement a GUI, Dialog or independent plugin. The future Dialog engine is a motivation only.

Complete implementation, tests, docs and publication configuration, not just declarations. If upstream contracts differ, retain intended behavior with the smallest justified change, update this specification where necessary and report compatibility impact. Final report in Korean: implemented API and examples; module/dependency and relocation choices; tested Minecraft/Java/Adventure versions and feature matrix; YAML/snapshot fidelity and limitations; actual build/test/server/consumer results; deviations, unresolved issues and any recommended upstream changes. Never claim untested lower-version support or silently omit unsupported advanced features. No commit/push/release/remote publish without explicit request.
