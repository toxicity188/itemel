# Java API

The generic API lives in `io.github.toxicity188.itemel`. In `Itemel<P, I>`, `P` is the recipient and `I` is the platform item. On Paper, call `PaperItemel.builder(lexel).create()` after server registries are ready. Supply your plugin's configured `Lexel<Player>` and perform item operations on the Paper server thread.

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
| `builder.field(key, value)`, `builder.component(key, value)` | Supply a gaml `YamlElement` for a top-level field or an entry under `components`, respectively. Both use the YAML schema. |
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

## Extend sources and components

| Registration on the engine builder | Callback timing and ownership |
| --- | --- |
| `source(type, (id, player, context) -> item)` | Resolves the source ID at render time. Return a nonempty stack. Paper copies the borrowed stack before applying modifiers. |
| `component(key, (value, lexel, path) -> modifier)` | Validates a detached YAML value once during compilation. Use the supplied path for diagnostics. The returned modifier receives the player, context and owned item on each render. |

Source IDs belong to the source implementation. Component keys use namespaced IDs. Register extensions before calling `create()`. See the [schema guide](schema.md) for modifier ordering and a codec example.

## Errors and persistence

Handle `ItemParseException` when compiling configuration. Its subtype `UnsupportedItemFeatureException` identifies unavailable platform features. Render-time failures such as a missing dynamic quantity surface as `ItemRenderException`. Validate a replacement engine before making it available to players.

Persist an `ItemDefinition` to render it for future recipients. To capture an already rendered stack, call `engine.snapshot(item)`. Pass the detached `ItemSnapshot` to `engine.restore(snapshot)` to obtain a fresh stack on the same Minecraft version. See [gaml binding and snapshot format](schema.md#binding) for adapter registration.
