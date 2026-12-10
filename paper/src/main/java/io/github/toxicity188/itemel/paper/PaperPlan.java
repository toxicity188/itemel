/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.paper;

import de.tr7zw.changeme.nbtapi.NBT;
import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.itemel.*;
import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.config.ComponentDefinition;
import io.github.toxicity188.lexel.gaml.LexelGaml;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ObjIntConsumer;
import java.util.function.UnaryOperator;

final class PaperPlan {
    record Base(@org.jetbrains.annotations.Nullable ItemStack prototype, @org.jetbrains.annotations.Nullable ItemTemplate<Player, ItemStack> supplier) {
    }

    @FunctionalInterface
    private interface Step extends ItemModifier<Player, ItemStack> {
    }

    private record Fixed(Consumer<ItemStack> action) implements Step {
        @Override
        public void apply(Player player, io.github.toxicity188.lexel.context.Context context, ItemStack item) {
            action.accept(item);
        }
    }

    private static final Gaml TEXT = LexelGaml.registerDefinitions(new GamlBuilder()).create();
    static final Map<String, String> BUILTINS = Map.ofEntries(
        Map.entry("name", "minecraft:custom_name"),
        Map.entry("item-name", "minecraft:item_name"),
        Map.entry("lore", "minecraft:lore"),
        Map.entry("damage", "minecraft:damage"),
        Map.entry("max-damage", "minecraft:max_damage"),
        Map.entry("max-stack-size", "minecraft:max_stack_size"),
        Map.entry("glint", "minecraft:enchantment_glint_override"),
        Map.entry("unbreakable", "minecraft:unbreakable"),
        Map.entry("item-model", "minecraft:item_model"),
        Map.entry("custom-model-data", "minecraft:custom_model_data"),
        Map.entry("enchantments", "minecraft:enchantments"),
        Map.entry("hide-tooltip", "minecraft:tooltip_display"));

    static NamespacedKey key(String value) {
        if (!value.matches("(?:[a-z0-9._-]+:)?[a-z0-9/._-]+"))
            throw new IllegalArgumentException("Invalid key: " + value);
        return Objects.requireNonNull(NamespacedKey.fromString(value), "Invalid key: " + value);
    }

    static YamlElement required(YamlMapping map, String key) {
        var value = map.get(key);
        if (value == null) throw new IllegalArgumentException("Missing field: " + key);
        return value;
    }

    static String string(YamlElement node) {
        if (node.asScalar().value() instanceof String text) return text;
        throw new IllegalArgumentException("Expected string");
    }

    static ItemTemplate<Player, ItemStack> compile(Base base, YamlMapping fields,
                                                   Map<String, ItemComponentCodec<Player, ItemStack>> codecs, Lexel<Player> lexel) {
        var steps = new ArrayList<Step>();
        var used = new HashSet<String>();
        var typed = new TreeMap<String, YamlElement>();
        var components = fields.remove("components");
        if (components != null) for (var entry : components.asMapping()) {
            var id = claim(used, entry.getKey());
            typed.put(id, entry.getValue());
        }
        for (var entry : BUILTINS.entrySet()) {
            var value = fields.remove(entry.getKey());
            if (value != null) typed.put(claim(used, entry.getValue()), value);
        }
        var raw = fields.remove("components-snbt");
        var custom = fields.remove("custom-data-snbt");
        if (custom != null) claim(used, "minecraft:custom_data");
        UnaryOperator<ItemStack> patch = UnaryOperator.identity();
        if (raw != null) {
            var data = compound(raw, "components-snbt");
            for (var id : data.getKeys()) {
                claim(used, id);
                if (!key(id).toString().equals(id) || Registry.DATA_COMPONENT_TYPE.get(key(id)) == null)
                    throw new IllegalArgumentException("Unknown raw component: " + id);
            }
            patch = item -> {
                var full = NBT.itemStackToNBT(item);
                var target = full.getOrCreateCompound("components");
                for (var id : data.getKeys()) {
                    target.removeKey("!" + id);
                    target.removeKey(id);
                }
                target.mergeCompound(data);
                var decoded = PaperItemel.valid(NBT.itemStackFromNBT(full));
                if (!full.equals(NBT.itemStackToNBT(decoded))) throw new IllegalArgumentException("Lossy components-snbt");
                return decoded;
            };
        }
        if (custom != null) {
            var data = compound(custom, "custom-data-snbt");
            steps.add(fixed(item -> NBT.modify(item, tag -> {
                tag.mergeCompound(data);
            })));
        }
        for (var action : List.of("remove-components", "reset-components")) {
            var ids = fields.remove(action);
            if (ids == null) continue;
            for (var value : ids.asSequence()) {
                var id = claim(used, string(value));
                var type = Objects.requireNonNull(Registry.DATA_COMPONENT_TYPE.get(key(id)), id);
                steps.add(fixed(item -> {
                    if (action.equals("remove-components")) item.unsetData(type);
                    else item.resetData(type);
                }));
            }
        }
        var maximum = typed.remove("minecraft:max_damage");
        if (maximum != null) steps.add(component("minecraft:max_damage", maximum, codecs, lexel));
        var textSteps = new ArrayList<Step>();
        var callbacks = new ArrayList<Step>();
        typed.forEach((id, value) -> {
            var step = component(id, value, codecs, lexel);
            if (codecs.containsKey(id)) callbacks.add(step);
            else if (Set.of("minecraft:custom_name", "minecraft:item_name", "minecraft:lore").contains(id)) textSteps.add(step);
            else steps.add(step);
        });
        if (!callbacks.isEmpty()) {
            steps.addAll(textSteps);
            steps.addAll(callbacks);
        }
        var amount = fields.remove("amount");
        if (amount != null) steps.add(number(amount, ItemStack::setAmount, 1, 99));
        int lastDataStep = steps.size();
        if (callbacks.isEmpty()) steps.addAll(textSteps);
        if (fields.size() != 0) throw new IllegalArgumentException("Unknown fields: " + fields.entries().keySet());
        var prototype = base.prototype();
        int firstRenderStep = 0;
        if (prototype != null) {
            prototype = patch.apply(prototype);
            while (firstRenderStep < steps.size() && steps.get(firstRenderStep) instanceof Fixed fixed) {
                fixed.action().accept(prototype);
                firstRenderStep++;
            }
            if (firstRenderStep >= lastDataStep) validate(prototype);
        }
        var remaining = List.copyOf(steps.subList(firstRenderStep, steps.size()));
        var cached = prototype;
        var rawPatch = patch;
        return (player, context) -> {
            Objects.requireNonNull(player);
            Objects.requireNonNull(context);
            try {
                var item = cached == null ? rawPatch.apply(Objects.requireNonNull(base.supplier()).build(player, context)) : cached.clone();
                for (var step : remaining) step.apply(player, context, item);
                if (cached == null || !remaining.isEmpty()) validate(item);
                return item;
            } catch (RuntimeException failure) {
                throw new ItemRenderException("item: " + failure.getMessage(), failure);
            }
        };
    }

    private static void validate(ItemStack item) {
        if (item.getAmount() < 1 || item.getAmount() > item.getMaxStackSize())
            throw new IllegalArgumentException("amount exceeds effective stack bounds");
        var maxDamage = item.getData(io.papermc.paper.datacomponent.DataComponentTypes.MAX_DAMAGE);
        if (maxDamage != null) {
            var damage = item.getData(io.papermc.paper.datacomponent.DataComponentTypes.DAMAGE);
            if (item.getMaxStackSize() > 1 || (damage != null && damage > maxDamage))
                throw new IllegalArgumentException("Incompatible max_damage, damage or max_stack_size");
        }
    }

    private static de.tr7zw.changeme.nbtapi.iface.ReadableNBT compound(YamlElement node, String path) {
        try {
            var input = string(node);
            if (input.length() > 1_048_576) throw new IllegalArgumentException("SNBT exceeds 1048576 characters");
            return NBT.parseNBT(input);
        } catch (ExceptionInInitializerError | NoClassDefFoundError unavailable) {
            throw new UnsupportedItemFeatureException(path + ": Item-NBT-API unavailable", unavailable);
        } catch (RuntimeException failure) {
            throw new ItemParseException(path + ": invalid SNBT compound", failure);
        }
    }

    private static String claim(Set<String> used, String key) {
        var id = key(key).toString();
        var conflictKey = id.equals("minecraft:hide_tooltip") && Registry.DATA_COMPONENT_TYPE.get(key(id)) != null
            ? "minecraft:tooltip_display" : id;
        if (!used.add(conflictKey)) throw new IllegalArgumentException("Conflicting component: " + id);
        return id;
    }

    private static Step fixed(Consumer<ItemStack> action) {
        return new Fixed(action);
    }

    private static int integer(@org.jetbrains.annotations.Nullable Object value, int minimum, int maximum) {
        if (!(value instanceof Byte || value instanceof Short || value instanceof Integer || value instanceof Long
            || value instanceof Float || value instanceof Double || value instanceof BigDecimal
            || value instanceof java.math.BigInteger)) throw new IllegalArgumentException("Expected numeric value");
        int result = new BigDecimal(value.toString()).intValueExact();
        if (result < minimum || result > maximum) throw new IllegalArgumentException("Expected " + minimum + ".." + maximum);
        return result;
    }

    private static Step number(YamlElement node, ObjIntConsumer<ItemStack> setter, int minimum, int maximum) {
        if (node.isMapping() && node.asMapping().entries().keySet().equals(Set.of("context"))) {
            var key = string(required(node.asMapping(), "context"));
            if (key.isBlank()) throw new IllegalArgumentException("Empty context key");
            return (p, c, i) -> {
                try {
                    setter.accept(i, integer(c.get(key), minimum, maximum));
                } catch (RuntimeException failure) {
                    throw new IllegalArgumentException("context." + key, failure);
                }
            };
        }
        int value = integer(node.asScalar().value(), minimum, maximum);
        return fixed(item -> setter.accept(item, value));
    }

    private static ComponentTemplate<Player> text(Lexel<Player> lexel, YamlElement value) {
        return lexel.parse(Objects.requireNonNull(TEXT.fromYamlTree(value, ComponentDefinition.class)));
    }

    private static Step component(String id, YamlElement node,
                                  Map<String, ItemComponentCodec<Player, ItemStack>> codecs, Lexel<Player> lexel) {
        try {
            var step = compileComponent(id, node, codecs, lexel);
            if (step instanceof Fixed fixed) return fixed(item -> {
                try {
                    fixed.action().accept(item);
                } catch (RuntimeException failure) {
                    throw new IllegalArgumentException("components." + id, failure);
                }
            });
            return (player, context, item) -> {
                try {
                    step.apply(player, context, item);
                } catch (RuntimeException failure) {
                    throw new IllegalArgumentException("components." + id, failure);
                }
            };
        } catch (UnsupportedItemFeatureException unsupported) {
            throw unsupported;
        } catch (RuntimeException failure) {
            throw new ItemParseException("components." + id, failure);
        }
    }

    private static Step compileComponent(String id, YamlElement node,
                                         Map<String, ItemComponentCodec<Player, ItemStack>> codecs, Lexel<Player> lexel) {
        if (codecs.containsKey(id)) return Objects.requireNonNull(
            codecs.get(id).compile(node, lexel, "components." + id), "Codec returned null: " + id)::apply;
        if (PaperComponents.KEYS.contains(id)) return fixed(PaperComponents.compile(id, node));
        if (id.equals("minecraft:tooltip_display") && node.isMapping()) return fixed(PaperComponents.tooltip(node));
        return switch (id) {
            case "minecraft:custom_name", "minecraft:item_name" -> {
                var text = text(lexel, node);
                yield (p, c, i) -> i.editMeta(meta -> {
                    var rendered = text.build(p, c);
                    if (id.equals("minecraft:item_name")) meta.itemName(rendered);
                    else meta.customName(rendered);
                });
            }
            case "minecraft:lore" -> {
                var lines = node.asSequence().elements().stream().map(line -> text(lexel, line)).toList();
                yield (p, c, i) -> i.lore(lines.stream().map(line -> line.build(p, c)).toList());
            }
            case "minecraft:max_stack_size" -> number(node, (i, n) -> i.editMeta(m -> m.setMaxStackSize(n)), 1, 99);
            case "minecraft:damage", "minecraft:max_damage" -> number(node, (i, n) -> {
                if (!i.editMeta(Damageable.class, m -> {
                    if (id.equals("minecraft:max_damage")) m.setMaxDamage(n);
                    else m.setDamage(n);
                })) throw new IllegalArgumentException(id);
            }, id.equals("minecraft:damage") ? 0 : 1, Integer.MAX_VALUE);
            case "minecraft:item_model" -> {
                var model = key(string(node));
                yield fixed(i -> i.editMeta(m -> m.setItemModel(model)));
            }
            case "minecraft:unbreakable", "minecraft:enchantment_glint_override", "minecraft:tooltip_display" -> {
                if (!(node.asScalar().value() instanceof Boolean b)) throw new IllegalArgumentException(id);
                yield fixed(i -> i.editMeta(m -> {
                    switch (id) {
                        case "minecraft:unbreakable" -> m.setUnbreakable(b);
                        case "minecraft:tooltip_display" -> m.setHideTooltip(b);
                        default -> m.setEnchantmentGlintOverride(b);
                    }
                }));
            }
            case "minecraft:enchantments" -> {
                var levels = new HashMap<org.bukkit.enchantments.Enchantment, Integer>();
                for (var entry : node.asMapping()) {
                    var enchant = Objects.requireNonNull(io.papermc.paper.registry.RegistryAccess.registryAccess().getRegistry(io.papermc.paper.registry.RegistryKey.ENCHANTMENT).get(key(entry.getKey())), entry.getKey());
                    var level = integer(entry.getValue().asScalar().value(), 1, 255);
                    if (levels.putIfAbsent(enchant, level) != null) throw new IllegalArgumentException(id);
                }
                yield fixed(i -> i.editMeta(m -> {
                    m.removeEnchantments();
                    levels.forEach((e, l) -> m.addEnchant(e, l, true));
                }));
            }
            case "minecraft:custom_model_data" -> {
                try {
                    ItemMeta.class.getMethod("getCustomModelDataComponent");
                } catch (NoSuchMethodException absent) {
                    throw new UnsupportedItemFeatureException(id, absent);
                }
                yield modelData(node.asMapping());
            }
            default -> throw new IllegalArgumentException("Unknown component: " + id);
        };
    }

    private static Step modelData(YamlMapping map) {
        if (!Set.of("floats", "strings", "flags", "colors").containsAll(map.entries().keySet()))
            throw new IllegalArgumentException("custom-model-data");
        var floats = list(map, "floats", e -> {
            if (!(e.asScalar().value() instanceof Number n) || !Float.isFinite(n.floatValue()))
                throw new IllegalArgumentException("custom-model-data.floats");
            return n.floatValue();
        });
        var strings = list(map, "strings", PaperPlan::string);
        var flags = list(map, "flags", PaperComponents::bool);
        var colors = list(map, "colors", PaperComponents::color);
        return fixed(i -> i.editMeta(m -> {
            var data = m.getCustomModelDataComponent();
            data.setFloats(floats);
            data.setStrings(strings);
            data.setFlags(flags);
            data.setColors(colors);
            m.setCustomModelDataComponent(data);
        }));
    }

    private static <T> List<T> list(YamlMapping map, String key, Function<YamlElement, T> convert) {
        return map.contains(key) ? required(map, key).asSequence().elements().stream().map(convert).toList() : List.of();
    }
}
