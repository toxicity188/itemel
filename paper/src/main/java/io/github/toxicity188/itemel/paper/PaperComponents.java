/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.paper;

import com.destroystokyo.paper.profile.ProfileProperty;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.itemel.UnsupportedItemFeatureException;
import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.*;
import org.bukkit.Color;
import org.bukkit.Registry;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Consumer;

import static io.github.toxicity188.itemel.paper.PaperPlan.key;
import static io.github.toxicity188.itemel.paper.PaperPlan.string;

/**
 * Typed subsets of the native component schemas. Full schemas can use raw patches.
 * @since 1.0.0
 */
final class PaperComponents {
    static final Set<String> KEYS = Set.of("minecraft:dyed_color", "minecraft:profile", "minecraft:potion_contents",
        "minecraft:food", "minecraft:consumable", "minecraft:equippable", "minecraft:attribute_modifiers");

    static Consumer<ItemStack> compile(String id, YamlElement input) {
        if (Registry.DATA_COMPONENT_TYPE.get(key(id)) == null) throw new UnsupportedItemFeatureException(id, null);
        return switch (id) {
            case "minecraft:dyed_color" -> set(DataComponentTypes.DYED_COLOR,
                DyedItemColor.dyedItemColor().color(color(input)).build());
            case "minecraft:profile" -> {
                var fields = fields(input, "uuid", "name", "texture");
                var profile = ResolvableProfile.resolvableProfile();
                if (!fields.contains("uuid") && !fields.contains("name")) throw new IllegalArgumentException("Expected profile uuid or name");
                if (fields.contains("uuid")) profile.uuid(UUID.fromString(string(PaperPlan.required(fields, "uuid"))));
                if (fields.contains("name")) profile.name(string(PaperPlan.required(fields, "name")));
                if (fields.contains("texture")) profile.addProperty(new ProfileProperty("textures", string(PaperPlan.required(fields, "texture"))));
                yield set(DataComponentTypes.PROFILE, profile.build());
            }
            case "minecraft:potion_contents" -> {
                var fields = fields(input, "potion", "color");
                var potion = PotionContents.potionContents();
                if (fields.contains("potion")) potion.potion(Objects.requireNonNull(Registry.POTION.get(key(string(PaperPlan.required(fields, "potion")))), "potion"));
                if (fields.contains("color")) potion.customColor(color(PaperPlan.required(fields, "color")));
                yield set(DataComponentTypes.POTION_CONTENTS, potion.build());
            }
            case "minecraft:food" -> {
                var fields = fields(input, "nutrition", "saturation", "can-always-eat");
                int nutrition = decimal(PaperPlan.required(fields, "nutrition")).intValueExact();
                if (nutrition < 0) throw new IllegalArgumentException("Negative nutrition");
                var food = FoodProperties.food().nutrition(nutrition).saturation(nonnegative(PaperPlan.required(fields, "saturation")));
                if (fields.contains("can-always-eat")) food.canAlwaysEat(bool(PaperPlan.required(fields, "can-always-eat")));
                yield set(DataComponentTypes.FOOD, food.build());
            }
            case "minecraft:consumable" -> {
                var fields = fields(input, "seconds", "particles");
                var consumable = Consumable.consumable().consumeSeconds(nonnegative(PaperPlan.required(fields, "seconds")));
                if (fields.contains("particles")) consumable.hasConsumeParticles(bool(PaperPlan.required(fields, "particles")));
                yield set(DataComponentTypes.CONSUMABLE, consumable.build());
            }
            case "minecraft:equippable" -> {
                var fields = fields(input, "slot");
                var slot = EquipmentSlot.valueOf(string(PaperPlan.required(fields, "slot")).toUpperCase(Locale.ROOT));
                yield set(DataComponentTypes.EQUIPPABLE, Equippable.equippable(slot).build());
            }
            case "minecraft:attribute_modifiers" -> attributes(input);
            default -> throw new IllegalArgumentException(id);
        };
    }

    private static Consumer<ItemStack> attributes(YamlElement input) {
        var modifiers = ItemAttributeModifiers.itemAttributes();
        var ids = new HashSet<org.bukkit.NamespacedKey>();
        for (var entry : input.asSequence()) {
            var fields = fields(entry, "type", "id", "amount", "operation", "slot");
            var id = key(string(PaperPlan.required(fields, "id")));
            var type = Objects.requireNonNull(Registry.ATTRIBUTE.get(key(string(PaperPlan.required(fields, "type")))), "attribute type");
            var amount = decimal(PaperPlan.required(fields, "amount")).doubleValue();
            if (!Double.isFinite(amount) || !ids.add(id)) throw new IllegalArgumentException("Invalid attribute modifier " + id);
            var operation = switch (string(PaperPlan.required(fields, "operation"))) {
                case "add_value" -> org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER;
                case "add_multiplied_base" -> org.bukkit.attribute.AttributeModifier.Operation.ADD_SCALAR;
                case "add_multiplied_total" -> org.bukkit.attribute.AttributeModifier.Operation.MULTIPLY_SCALAR_1;
                default -> throw new IllegalArgumentException("Unknown attribute operation");
            };
            var slot = fields.contains("slot")
                ? Objects.requireNonNull(org.bukkit.inventory.EquipmentSlotGroup.getByName(string(PaperPlan.required(fields, "slot"))), "slot")
                : org.bukkit.inventory.EquipmentSlotGroup.ANY;
            modifiers.addModifier(type, new org.bukkit.attribute.AttributeModifier(id, amount, operation, slot));
        }
        return set(DataComponentTypes.ATTRIBUTE_MODIFIERS, modifiers.build());
    }

    static Consumer<ItemStack> tooltip(YamlElement input) {
        if (Registry.DATA_COMPONENT_TYPE.get(key("minecraft:tooltip_display")) == null)
            throw new UnsupportedItemFeatureException("minecraft:tooltip_display.hidden-components", null);
        return ModernTooltip.compile(input);
    }

    private static final class ModernTooltip {
        static Consumer<ItemStack> compile(YamlElement input) {
            var fields = fields(input, "hide-tooltip", "hidden-components");
            var display = TooltipDisplay.tooltipDisplay();
            if (fields.contains("hide-tooltip")) display.hideTooltip(bool(PaperPlan.required(fields, "hide-tooltip")));
            if (fields.contains("hidden-components")) {
                var hidden = new HashSet<DataComponentType>();
                for (var node : PaperPlan.required(fields, "hidden-components").asSequence()) {
                    var id = key(string(node));
                    if (!hidden.add(Objects.requireNonNull(Registry.DATA_COMPONENT_TYPE.get(id), id.toString())))
                        throw new IllegalArgumentException("Duplicate hidden component " + id);
                }
                display.hiddenComponents(hidden);
            }
            return set(DataComponentTypes.TOOLTIP_DISPLAY, display.build());
        }
    }

    private static <T> Consumer<ItemStack> set(DataComponentType.Valued<T> type, T value) {
        return item -> item.setData(type, value);
    }

    private static YamlMapping fields(YamlElement node, String... allowed) {
        var mapping = node.asMapping();
        if (!Set.of(allowed).containsAll(mapping.entries().keySet())) throw new IllegalArgumentException("Unexpected fields: " + mapping.entries().keySet());
        return mapping;
    }

    static Color color(YamlElement node) {
        var hex = string(node);
        if (!hex.matches("#[a-fA-F0-9]{6}")) throw new IllegalArgumentException("Expected #RRGGBB");
        return Color.fromRGB(Integer.parseInt(hex.substring(1), 16));
    }

    static boolean bool(YamlElement node) {
        if (node.asScalar().value() instanceof Boolean value) return value;
        throw new IllegalArgumentException("Expected boolean");
    }

    private static BigDecimal decimal(YamlElement node) {
        if (!(node.asScalar().value() instanceof Number n)) throw new IllegalArgumentException("Expected a number");
        return new BigDecimal(n.toString());
    }

    private static float nonnegative(YamlElement node) {
        var number = decimal(node);
        float value = number.floatValue();
        if (number.signum() < 0 || !Float.isFinite(value)) throw new IllegalArgumentException("Expected nonnegative finite number");
        return value;
    }
}
