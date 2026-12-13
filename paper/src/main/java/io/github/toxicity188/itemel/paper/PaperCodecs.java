/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.paper;

import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.gaml.annotation.SerializedName;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.gaml.tree.YamlScalar;
import io.github.toxicity188.itemel.provider.ItemCompileContext;
import io.github.toxicity188.itemel.provider.ItemComponentCodec;
import io.github.toxicity188.itemel.provider.ItemModifier;
import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.lexel.config.ComponentDefinition;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.text.Component;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.ObjIntConsumer;

import static io.github.toxicity188.itemel.definition.ItemComponent.*;
import static io.github.toxicity188.itemel.definition.ItemDefinition.CONTEXT;
import static io.github.toxicity188.itemel.paper.PaperItemel.key;

/** Registration phase determines application order independently of YAML order. */
final class PaperCodecs {
    enum Phase {
        MAX_DAMAGE,
        DATA,
        TEXT,
        CALLBACK
    }

    record Registration(
        Phase phase,
        ItemComponentCodec.Contextual<Player, ItemStack> codec
    ) {}

    static Registration external(ItemComponentCodec.Contextual<Player, ItemStack> codec) {
        return new Registration(Phase.CALLBACK, codec);
    }

    static Map<String, Registration> defaults() {
        var codecs = new HashMap<String, Registration>();
        codecs.put(CUSTOM_NAME.id(), new Registration(Phase.TEXT, name(ItemMeta::customName)));
        codecs.put(ITEM_NAME.id(), new Registration(Phase.TEXT, name(ItemMeta::itemName)));
        codecs.put(LORE.id(), new Registration(Phase.TEXT, PaperCodecs::lore));
        codecs.put(MAX_DAMAGE.id(), new Registration(Phase.MAX_DAMAGE, damage(Damageable::setMaxDamage, 1)));
        codecs.put(DAMAGE.id(), data(damage(Damageable::setDamage, 0)));
        codecs.put(MAX_STACK_SIZE.id(), data((node, context) ->
            number(context.gaml(), node, (item, n) -> item.editMeta(meta -> meta.setMaxStackSize(n)), 1, 99)));
        codecs.put(UNBREAKABLE.id(), data((node, context) -> flag(node, ItemMeta::setUnbreakable)));
        codecs.put(ENCHANTMENT_GLINT_OVERRIDE.id(), data((node, context) -> flag(node, ItemMeta::setEnchantmentGlintOverride)));
        codecs.put(TOOLTIP_DISPLAY.id(), data((node, context) -> node.isMapping()
            ? PaperComponents.tooltip(node, context)
            : flag(node, ItemMeta::setHideTooltip)));
        codecs.put(ITEM_MODEL.id(), data((node, context) -> {
            var model = key(node.asScalar().asString());
            return new PaperPlan.Fixed(item -> item.editMeta(meta -> meta.setItemModel(model)));
        }));
        codecs.put(ENCHANTMENTS.id(), data((node, context) -> enchantments(node)));
        codecs.put(CUSTOM_MODEL_DATA.id(), data(PaperComponents::modelData));
        codecs.put(DYED_COLOR.id(), data((node, context) -> PaperComponents.dyedColor(node)));
        codecs.put(PROFILE.id(), data(PaperComponents::profile));
        codecs.put(POTION_CONTENTS.id(), data(PaperComponents::potion));
        codecs.put(FOOD.id(), data(PaperComponents::food));
        codecs.put(CONSUMABLE.id(), data(PaperComponents::consumable));
        codecs.put(EQUIPPABLE.id(), data(PaperComponents::equippable));
        codecs.put(ATTRIBUTE_MODIFIERS.id(), data(PaperComponents::attributes));
        return codecs;
    }

    private static Registration data(ItemComponentCodec.Contextual<Player, ItemStack> codec) {
        return new Registration(Phase.DATA, codec);
    }

    private static ComponentTemplate<Player> text(ItemCompileContext<Player, ItemStack> context, YamlElement value) {
        return context.lexel().parse(context.bind(value, ComponentDefinition.class));
    }

    private static ItemComponentCodec.Contextual<Player, ItemStack> name(BiConsumer<ItemMeta, Component> setter) {
        return (node, context) -> {
            var template = text(context, node);
            return (player, values, item) -> item.editMeta(meta -> setter.accept(meta, template.build(player, values)));
        };
    }

    private static ItemModifier<Player, ItemStack> lore(YamlElement node, ItemCompileContext<Player, ItemStack> context) {
        var lines = node.asSequence().elements().stream().map(line -> text(context, line)).toList();
        return (player, values, item) -> item.lore(lines.stream().map(line -> line.build(player, values)).toList());
    }

    private static PaperPlan.Fixed flag(YamlElement node, BiConsumer<ItemMeta, Boolean> setter) {
        boolean flag = node.asScalar().asBoolean();
        return new PaperPlan.Fixed(item -> item.editMeta(meta -> setter.accept(meta, flag)));
    }

    private static PaperPlan.Fixed enchantments(YamlElement node) {
        var levels = new HashMap<Enchantment, Integer>();
        var registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT);
        for (var entry : node.asMapping()) {
            var enchantment = Objects.requireNonNull(registry.get(key(entry.getKey())), entry.getKey());
            var level = integer(entry.getValue().asScalar().value(), 1, 255);
            if (levels.putIfAbsent(enchantment, level) != null) {
                throw new IllegalArgumentException("Duplicate enchantment: " + entry.getKey());
            }
        }
        return new PaperPlan.Fixed(item -> item.editMeta(meta -> {
            meta.removeEnchantments();
            levels.forEach((enchantment, level) -> meta.addEnchant(enchantment, level, true));
        }));
    }

    private static ItemComponentCodec.Contextual<Player, ItemStack> damage(ObjIntConsumer<Damageable> setter, int min) {
        return (node, context) -> number(context.gaml(), node, (item, value) -> {
            if (!item.editMeta(Damageable.class, meta -> setter.accept(meta, value))) {
                throw new IllegalArgumentException(context.providerId());
            }
        }, min, Integer.MAX_VALUE);
    }

    private sealed interface Quantity permits Literal, Reference {
        static Quantity bind(Gaml gaml, YamlElement node) {
            if (!node.isMapping()) return new Literal(node.asScalar().asInt());
            var fields = node.asMapping();
            if (fields.size() != 1) throw new IllegalArgumentException("Expected only context");
            return Objects.requireNonNull(gaml.fromYamlTree(node, Reference.class));
        }
    }

    private record Literal(int value) implements Quantity {}

    private record Reference(@SerializedName(CONTEXT) YamlScalar context) implements Quantity {}

    static ItemModifier<Player, ItemStack> number(
        Gaml gaml,
        YamlElement node,
        ObjIntConsumer<ItemStack> setter,
        int minimum,
        int maximum
    ) {
        return switch (Quantity.bind(gaml, node)) {
            case Literal(int number) -> {
                int value = bounded(number, minimum, maximum);
                yield new PaperPlan.Fixed(item -> setter.accept(item, value));
            }
            case Reference(var scalar) -> {
                var key = scalar.asString();
                if (key.isBlank()) throw new IllegalArgumentException("Empty context key");
                yield (player, context, item) -> {
                    try {
                        setter.accept(item, integer(context.get(key), minimum, maximum));
                    } catch (RuntimeException failure) {
                        throw new IllegalArgumentException("context." + key, failure);
                    }
                };
            }
        };
    }

    private static int integer(@Nullable Object value, int minimum, int maximum) {
        if (!(value instanceof Byte || value instanceof Short || value instanceof Integer || value instanceof Long
            || value instanceof Float || value instanceof Double || value instanceof BigDecimal || value instanceof BigInteger)) {
            throw new IllegalArgumentException("Expected numeric value");
        }
        return bounded(new BigDecimal(value.toString()).intValueExact(), minimum, maximum);
    }

    private static int bounded(int value, int minimum, int maximum) {
        if (value < minimum || value > maximum) throw new IllegalArgumentException("Expected " + minimum + ".." + maximum);
        return value;
    }
}
