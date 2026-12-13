# Declarations and snapshots

```yaml
material: minecraft:diamond_sword
amount: 1
name:
  value: '<gold>Reward'
  lang: {ko_kr: {value: '<gold>보상'}}
lore: ['<gray>Score: [context:score]']
item-model: example:reward
glint: true
custom-model-data: {floats: [1.5], strings: [reward], colors: ['#55FFFF'], flags: [true]}
components:
  minecraft:max_damage: 8192
  minecraft:damage: {context: damage}
custom-data-snbt: '{example:{levels:[I;1,2]}}'
```

Choose either `material` or `source`. Material names default to the minecraft namespace. AIR and non-items fail. The built-in `minecraft` source and resolvers registered with `builder.source(type, (id, player, context) -> stack)` require exactly `{type: namespace, id: identifier}` with a nonblank string ID. The resolver returns a borrowed nonempty item at render time. Itemel clones the result.

For `sourceProvider`, only `type` is reserved. The provider owns the remaining mapping. For example, `source: {type: catalog, id: reward}` binds to `Base(String id)` in the [provider example](api.md#bind-provider-payloads-once). To supply arbitrary fields from Java, call `source(type, yamlMapping)` without including `type` in the mapping. The declaration retains all provider fields and component payloads as detached YAML trees. Fixed native component records bind during compilation. Explicit YAML nulls are rejected throughout the declaration, including nested provider data. Omit an optional field to leave it unset.

| Field | Component | Value |
| --- | --- | --- |
| name, item-name | custom_name, item_name | Lexel string or localized definition |
| lore | lore | Sequence of Lexel definitions; an empty list clears lore |
| damage, max-damage | damage, max_damage | Nonnegative damage or positive maximum in durability points |
| max-stack-size | max_stack_size | 1–99 items |
| enchantments | enchantments | Registry key to integer level 1–255; replaces enchantments |
| unbreakable | unbreakable | Boolean |
| glint | enchantment_glint_override | Boolean, including explicit false |
| hide-tooltip | tooltip_display | Boolean for hiding the entire tooltip |
| item-model | item_model | Namespaced model ID |
| custom-model-data | custom_model_data | Lists of finite floats, strings, booleans (flags), and RGB colors (#RRGGBB) |

Use these component IDs under `components` with the `minecraft:` namespace. Omitted fields retain their base value. Positive `amount`, damage, maximum damage and maximum stack size accept an integer or `{context: key}`. Missing values, numeric strings, fractions, overflow and non-finite values fail. A final count above the effective maximum fails. Text uses the supplied Lexel, including dictionary, locales, placeholders and textual MoLang. Authored decorations remain intact. Lexel 1.0.0 exposes no public numeric template compiler.

The compiler validates keys and prepares text and component operations. For material bases it folds the initial static operations into an owned prototype. Every render starts with a fresh item. Raw patches run first, then custom data, removals, resets, maximum damage and the remaining native non-text components in lexical key order. Without custom codecs the engine sets amount before rendering text. With custom codecs it renders text first, runs callbacks in lexical key order, then applies the configured amount. Callbacks are dynamic. Use the custom codec's compile callback to validate its detached YAML input once:

```java
builder.component("example:quantity", (value, lexel, path) -> {
    int amount = value.asScalar().asInt();
    if (amount < 1 || amount > 64) throw new IllegalArgumentException(path);
    return (player, context, item) -> item.setAmount(amount);
});
```

Register named definitions or callback templates with `put`. Load an `items` map using a gaml record with a `Map<String, ItemDefinition> items` component, then call `putAll`. Duplicate registrations fail. `registry().get(key)` returns null for an absent key. Entries and keys are unmodifiable snapshots. `newBuilder()` retains source definitions and callbacks and recompiles them at create. Existing templates keep their original engine.

### Additional typed components

Use these entries inside `components`. An unknown field or registry ID fails compilation. Native builders supply defaults for optional fields.

| Component | Accepted value |
| --- | --- |
| minecraft:dyed_color | RGB string such as `'#55FFFF'` |
| minecraft:profile | Mapping with a UUID string or profile name, or both. Optional `texture` is a serialized textures property value. Itemel never calls a profile lookup service. |
| minecraft:potion_contents | Mapping with optional `potion` registry ID and optional RGB `color` |
| minecraft:food | Required nonnegative integer `nutrition` and nonnegative finite float `saturation`; optional boolean `can-always-eat` |
| minecraft:consumable | Required finite nonnegative `seconds`; optional boolean `particles` |
| minecraft:equippable | Mapping with `slot`, a Bukkit EquipmentSlot name such as head or hand |
| minecraft:attribute_modifiers | Sequence of mappings with registered attribute `type`, unique modifier `id`, finite numeric `amount`, and `operation` (add_value, add_multiplied_base, add_multiplied_total). Optional `slot` names a Bukkit equipment slot group and defaults to any. |
| minecraft:tooltip_display | Boolean, or a mapping with optional boolean `hide-tooltip` and a sequence of `hidden-components` registry IDs. The mapping requires native tooltip_display support; Paper 1.21.4 rejects it at compile time. |

## Raw data

Use trusted administrator-authored SNBT compounds, limited to 1,048,576 UTF-16 code units each. `custom-data-snbt` merges into custom data. It does not write Bukkit PDC keys through the PDC API. `components-snbt` replaces complete named vanilla patch entries. For example, `'{"minecraft:max_damage":8192,"minecraft:damage":4}'`. Tooltips, dyed color, skull profiles, potion contents, attributes, food, consumables and equippable can use runtime-native raw shapes. Registry keys must exist. The engine decodes and re-encodes the full item and rejects a nonidentical result, including canonicalization. These schemas depend on the server version. No context interpolation occurs in SNBT.

Use `remove-components: [minecraft:tool]` to suppress a prototype default and `reset-components: [minecraft:tool]` to restore it. Set, remove and reset are mutually exclusive for the same key, including aliases and raw keys. Raw removal markers fail. Unknown typed keys require a registered codec.

## Binding

```java
var gaml = ItemelGaml.registerDefinitions(new GamlBuilder()).create();
var declaration = gaml.fromYaml(yaml, ItemDefinition.class);
var template = engine.parse(declaration);
String encoded = gaml.toYaml(declaration);
```

Definitions defensively copy their gaml tree at construction and on access. Executable callbacks have no serialization contract. Bind the exact template type on a copy of the configured host binder so nested records, lists and maps use its adapters.

```java
var type = new TypeToken<ItemTemplate<Player, ItemStack>>() {};
var binding = ItemelGaml.registerTemplates(engine.gaml().newBuilder(), engine, type).create();
var template = binding.fromYaml(yaml, type);
```

Template decoding delegates to the active `ItemDefinition` adapter at the current YAML path. An exact host registration takes precedence over the default mapping decoder regardless of registration order. Compiling the resulting declaration uses the engine's original Gaml for text and payloads. A fresh `GamlBuilder` passed to `registerTemplates` still accepts standard declaration mappings.

Use `ItemelGaml.registerSnapshots(builder)` for ItemSnapshot, or `PaperItemelGaml.registerItems(builder, engine)` for concrete ItemStack fields. A snapshot has `format: snbt`, `minecraft-version`, and `data`. Restore requires the same Minecraft version and a lossless native decode/encode round trip. Embedded native fields are retained. Snapshots carry no synthetic DataVersion or migration guarantee.
