# Java API

The generic API lives in `io.github.toxicity188.itemel`. In `Itemel<P, I>`, `P` is the recipient and `I` is the platform item. On Paper, call `PaperItemel.builder(lexel).create()` after server registries are ready. Supply your plugin's configured `Lexel<Player>` and perform item operations on the Paper server thread.

## Package migration

This checkout reorganizes the previous flat API. The Gradle coordinates are unchanged. Update imports and recompile plugins and libraries that reference moved types, including references in generic type tokens, reflective class names and adapter registrations. Old binaries can fail to link. Existing declaration and snapshot YAML needs no migration.

All packages below are relative to `io.github.toxicity188.itemel`. Each moved type previously lived directly in that package.

| Package | Types |
| --- | --- |
| Root, unchanged | `Itemel`, `ItemelBuilder`, `ItemBuilder`, `ItemTemplate`, `ItemRegistry` |
| `definition` | `ItemDefinition` and the new `ItemComponent` enum |
| `provider` | `ItemSource`, `ItemSourceProvider`, `ItemCompileContext`, `ItemComponentCodec` (including `Contextual`), `ItemModifier` |
| `snapshot` | `ItemSnapshot` |
| `gaml` | `ItemelGaml` |
| `exception` | `ItemParseException`, `ItemRenderException`, `UnsupportedItemFeatureException` |
| `paper`, unchanged | `PaperItemel`, `PaperItemelGaml` |

For example, replace a root wildcard import with explicit imports for the types used by your plugin.

```java
import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.itemel.definition.ItemDefinition;
import io.github.toxicity188.itemel.gaml.ItemelGaml;
import io.github.toxicity188.itemel.paper.PaperItemel;
import io.github.toxicity188.itemel.snapshot.ItemSnapshot;
```

## Share a host binder

```java
var gaml = ItemelGaml.builder().failOnUnknownProperties().create();
var engine = PaperItemel.builder(gaml, lexel).create();
var replacement = engine.newBuilder().create();
```

Both engines return the original objects from `gaml()` and `lexel()`. The one-argument factory creates a binder with `ItemelGaml.builder().create()`. An injected binder is used as supplied. Include Lexel definition support for YAML strings and localized text, or supply your own `ComponentDefinition` adapter. The API artifact brings in `lexel-gaml` at runtime.

## Compile and render

```java
var definition = engine.itemBuilder()
    .material("minecraft:emerald")
    .amountFromContext("quantity")
    .name("<green>Reward")
    .definition();
var template = engine.parse(definition);
var reward = template.build(player, Context.builder().put("quantity", 3).build());
```

| Call | Contract |
| --- | --- |
| `engine.itemBuilder()` | Returns a mutable declaration builder. Choose one base using `material(value)` or `source(type, id)`. |
| `builder.source(type, payload, payloadType)` | Encode a mapping through the host using a class or exact type token. The mapping must omit the reserved `type` key. |
| `builder.damage(n)`, `builder.damageFromContext(key)`, `builder.maxDamage(n)` | Set damage in durability points. The compiler applies the maximum before damage. |
| `builder.maxStackSize(n)`, `builder.itemModel(key)`, `builder.hideTooltip(flag)` | Set the stack limit, model key or tooltip visibility using the matching YAML shorthand. |
| `builder.field(key, value)`, `builder.component(key, value)` | Supply a gaml `YamlElement` for a top-level field or an entry under `components`, respectively. Both use the YAML schema. |
| `builder.component(key, value, type)` | Encode a payload immediately using the host serializer and a `Class<T>` or `TypeToken<T>`. |
| `builder.name(value)`, `builder.itemName(value)` | Set the custom or vanilla item name from a string or a localized `ComponentDefinition`. |
| `builder.lore(lines)` | Accept string varargs or a list of localized definitions. Both `lore()` and an empty list clear lore. |
| `builder.componentsSnbt(text)`, `builder.customDataSnbt(text)` | Set a trusted raw component patch or custom data compound. Validation runs at compilation. |
| `builder.definition()` | Captures the declaration for storage or later compilation. `ItemDefinition.fields()` returns a defensive copy. |
| `builder.build()`, `engine.parse(definition)` | Compile a reusable template. Java and YAML declarations use the same compiler. |
| `template.build(player, context)` | Requires a non-null player and context. Each engine render returns an independent stack that the caller may mutate. |
| `template.build(player)` | Uses `Context.empty()`. A declaration that requires a context value still needs that value at render time. |

## Register and reload named items

```java
var next = engine.newBuilder()
    .put("reward", definition)
    .create();
var named = next.registry().get("reward");
```

`put(key, definition)` registers a declaration. `put(key, callback)` registers an executable template. A callback must return an independent item on every direct call. `putAll(definitions)` accepts a map of declarations. Duplicate keys fail. To replace a registration on a copied builder, call `remove(key)` before `put`.

`create()` compiles the registered declarations. Swap the engine reference after creation succeeds. Previously obtained templates retain their original engine. Use `contains(key)` to test membership. `get(key)` returns null for a missing key. `keys()` and `entries()` expose unmodifiable registry snapshots.

Each batch is atomic. Use `sources` for ID resolvers, `sourceProviders` for source compilers, `components` for three-argument codecs, `componentCodecs` for contextual codecs and `templates` for callbacks. All take maps. Blank keys, built-in collisions and duplicates fail before the builder changes. A source type is shared across both source APIs. Component keys are normalized before comparison. Named callbacks and definitions share one key space.

## Extend sources and components

| Registration on the engine builder | Callback timing and ownership |
| --- | --- |
| `source(type, (id, player, context) -> item)` | Resolves the source ID at render time. Return a nonempty stack. Paper copies the borrowed stack before applying modifiers. |
| `component(key, (value, lexel, path) -> modifier)` | Validates a detached YAML value once during compilation. Use the supplied path for diagnostics. The returned modifier receives the player, context and owned item on each render. |

Source IDs belong to the source implementation. Component keys use namespaced IDs. Register extensions before calling `create()`. See the [schema guide](schema.md) for modifier ordering and a codec example.

### Bind provider payloads once

```java
record Base(String id) {}
record Quantity(int amount) {}

var engine = PaperItemel.builder(gaml, lexel)
    .sourceProvider("catalog", Base.class, base -> (player, context) -> catalog.get(base.id()))
    .component("example:counts", new TypeToken<List<Quantity>>() {}, (counts, compile) -> {
        if (counts.isEmpty()) throw new IllegalArgumentException(compile.path());
        int amount = counts.getFirst().amount();
        return (player, context, item) -> item.setAmount(amount);
    })
    .create();
var template = engine.itemBuilder()
    .source("catalog", new Base("reward"), Base.class)
    .component("example:counts", List.of(new Quantity(3)), new TypeToken<List<Quantity>>() {})
    .build();
```

Here `catalog` is a host-owned `Map<String, ItemStack>`. The source compiler receives the mapping without `type`. Its returned template runs once per render. Paper clones the borrowed item before applying any patch or modifier.

Both `sourceProvider` and `component` accept a class or an exact type token. Supply a function of the configuration alone or of the configuration and `ItemCompileContext`. The context exposes `gaml()`, `lexel()`, `providerId()`, `path()` and `bind(node, type)`. For variable shapes, omit the type and provide a two-argument compiler receiving the detached YAML tree and context. The legacy resolver and codec signatures remain available.

Use `ItemComponent.DAMAGE.id()` for the canonical key `minecraft:damage` and `ItemComponent.DAMAGE.alias()` for the shorthand `damage`. Components without shorthand return null from `alias()`. The builder accepts plugin component IDs as strings.

## Errors and persistence

Handle `ItemParseException` when compiling configuration. Its subtype `UnsupportedItemFeatureException` identifies unavailable platform features. Render-time failures such as a missing dynamic quantity surface as `ItemRenderException`. Validate a replacement engine before making it available to players.

Persist an `ItemDefinition` to render it for future recipients. To capture an already rendered stack, call `engine.snapshot(item)`. Use `ItemSnapshot.snbt(version, data)` when wrapping an existing full native compound. The three-argument constructor accepts `ItemSnapshot.SNBT` as its format. Neither form parses the payload until restoration. Pass the detached `ItemSnapshot` to `engine.restore(snapshot)` to obtain a fresh stack on the same Minecraft version. See [gaml binding and snapshot format](schema.md#binding) for adapter registration.
