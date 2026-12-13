/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.paper;

import com.destroystokyo.paper.profile.ProfileProperty;
import io.github.toxicity188.gaml.annotation.SerializedName;
import io.github.toxicity188.gaml.annotation.YamlNullable;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.itemel.ItemCompileContext;
import io.github.toxicity188.itemel.UnsupportedItemFeatureException;
import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.*;
import org.bukkit.Color;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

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

    private record Profile(
        @YamlNullable @Nullable String uuid,
        @YamlNullable @Nullable String name,
        @YamlNullable @Nullable String texture
    ) {
        // Paper validates the YAML name's length and characters when setting it.
        @SuppressWarnings("PatternValidation")
        ResolvableProfile build() {
            if (uuid == null && name == null) throw new IllegalArgumentException("Expected profile uuid or name");
            var profile = ResolvableProfile.resolvableProfile();
            if (uuid != null) profile.uuid(UUID.fromString(uuid));
            if (name != null) profile.name(name);
            if (texture != null) profile.addProperty(new ProfileProperty("textures", texture));
            return profile.build();
        }
    }

    private record Potion(
        @YamlNullable @Nullable String potion,
        @YamlNullable @Nullable String color
    ) {}

    private record Food(
        BigDecimal nutrition,
        BigDecimal saturation,
        @YamlNullable @Nullable @SerializedName("can-always-eat") Boolean canAlwaysEat
    ) {}

    private record ConsumableData(
        BigDecimal seconds,
        @YamlNullable @Nullable Boolean particles
    ) {}

    private record Equipment(String slot) {}

    private record Attribute(
        String type,
        String id,
        BigDecimal amount,
        String operation,
        @YamlNullable @Nullable String slot
    ) {}

    private record Tooltip(
        @YamlNullable @Nullable @SerializedName("hide-tooltip") Boolean hideTooltip,
        @YamlNullable @Nullable @SerializedName("hidden-components") List<String> hiddenComponents
    ) {}

    static Consumer<ItemStack> compile(YamlElement input, ItemCompileContext<Player, ItemStack> context) {
        var id = context.providerId();
        if (Registry.DATA_COMPONENT_TYPE.get(key(id)) == null) throw new UnsupportedItemFeatureException(id, null);
        return switch (id) {
            case "minecraft:dyed_color" -> set(
                DataComponentTypes.DYED_COLOR,
                DyedItemColor.dyedItemColor().color(color(string(input))).build()
            );
            case "minecraft:profile" -> set(
                DataComponentTypes.PROFILE,
                bind(context, input, Profile.class, "uuid", "name", "texture").build()
            );
            case "minecraft:potion_contents" -> {
                var value = bind(context, input, Potion.class, "potion", "color");
                var potion = PotionContents.potionContents();
                if (value.potion() != null) {
                    potion.potion(Objects.requireNonNull(Registry.POTION.get(key(value.potion())), "potion"));
                }
                if (value.color() != null) potion.customColor(color(value.color()));
                yield set(DataComponentTypes.POTION_CONTENTS, potion.build());
            }
            case "minecraft:food" -> {
                var value = bind(context, input, Food.class, "nutrition", "saturation", "can-always-eat");
                int nutrition = value.nutrition().intValueExact();
                if (nutrition < 0) throw new IllegalArgumentException("Negative nutrition");
                var food = FoodProperties.food().nutrition(nutrition).saturation(nonnegative(value.saturation()));
                if (value.canAlwaysEat() != null) food.canAlwaysEat(value.canAlwaysEat());
                yield set(DataComponentTypes.FOOD, food.build());
            }
            case "minecraft:consumable" -> {
                var value = bind(context, input, ConsumableData.class, "seconds", "particles");
                var consumable = Consumable.consumable()
                    .consumeSeconds(nonnegative(value.seconds()));
                if (value.particles() != null) consumable.hasConsumeParticles(value.particles());
                yield set(DataComponentTypes.CONSUMABLE, consumable.build());
            }
            case "minecraft:equippable" -> {
                var value = bind(context, input, Equipment.class, "slot");
                var slot = EquipmentSlot.valueOf(value.slot().toUpperCase(Locale.ROOT));
                yield set(DataComponentTypes.EQUIPPABLE, Equippable.equippable(slot).build());
            }
            case "minecraft:attribute_modifiers" -> attributes(input, context);
            default -> throw new IllegalArgumentException(id);
        };
    }

    private static Consumer<ItemStack> attributes(YamlElement input, ItemCompileContext<Player, ItemStack> context) {
        var modifiers = ItemAttributeModifiers.itemAttributes();
        var ids = new HashSet<NamespacedKey>();
        for (var entry : input.asSequence()) {
            var value = bind(context, entry, Attribute.class, "type", "id", "amount", "operation", "slot");
            var id = key(value.id());
            var type = Objects.requireNonNull(Registry.ATTRIBUTE.get(key(value.type())), "attribute type");
            var amount = value.amount().doubleValue();
            if (!Double.isFinite(amount) || !ids.add(id)) throw new IllegalArgumentException("Invalid attribute modifier " + id);
            var operation = switch (value.operation()) {
                case "add_value" -> AttributeModifier.Operation.ADD_NUMBER;
                case "add_multiplied_base" -> AttributeModifier.Operation.ADD_SCALAR;
                case "add_multiplied_total" -> AttributeModifier.Operation.MULTIPLY_SCALAR_1;
                default -> throw new IllegalArgumentException("Unknown attribute operation");
            };
            @SuppressWarnings("UnstableApiUsage")
            var slot = value.slot() == null
                ? EquipmentSlotGroup.ANY
                : Objects.requireNonNull(EquipmentSlotGroup.getByName(value.slot()), "slot");
            modifiers.addModifier(type, new AttributeModifier(id, amount, operation, slot));
        }
        return set(DataComponentTypes.ATTRIBUTE_MODIFIERS, modifiers.build());
    }

    static Consumer<ItemStack> tooltip(YamlElement input, ItemCompileContext<Player, ItemStack> context) {
        if (Registry.DATA_COMPONENT_TYPE.get(key("minecraft:tooltip_display")) == null) {
            throw new UnsupportedItemFeatureException("minecraft:tooltip_display.hidden-components", null);
        }
        return ModernTooltip.compile(bind(context, input, Tooltip.class, "hide-tooltip", "hidden-components"));
    }

    private static final class ModernTooltip {
        static Consumer<ItemStack> compile(Tooltip value) {
            var display = TooltipDisplay.tooltipDisplay();
            if (value.hideTooltip() != null) display.hideTooltip(value.hideTooltip());
            if (value.hiddenComponents() != null) {
                var hidden = new HashSet<DataComponentType>();
                for (var name : value.hiddenComponents()) {
                    var id = key(name);
                    if (!hidden.add(Objects.requireNonNull(Registry.DATA_COMPONENT_TYPE.get(id), name))) {
                        throw new IllegalArgumentException("Duplicate hidden component " + id);
                    }
                }
                display.hiddenComponents(hidden);
            }
            return set(DataComponentTypes.TOOLTIP_DISPLAY, display.build());
        }
    }

    private static <T> Consumer<ItemStack> set(DataComponentType.Valued<T> type, T value) {
        return item -> item.setData(type, value);
    }

    private static <T> T bind(
        ItemCompileContext<Player, ItemStack> context,
        YamlElement node,
        Class<T> type,
        String... allowed
    ) {
        var keys = node.asMapping().entries().keySet();
        if (!Set.of(allowed).containsAll(keys)) throw new IllegalArgumentException("Unexpected fields: " + keys);
        return context.bind(node, type);
    }

    private record ModelData(
        @YamlNullable List<Float> floats,
        @YamlNullable List<String> strings,
        @YamlNullable List<Boolean> flags,
        @YamlNullable List<String> colors
    ) {
        ModelData(
            @Nullable List<Float> floats,
            @Nullable List<String> strings,
            @Nullable List<Boolean> flags,
            @Nullable List<String> colors
        ) {
            this.floats = copy(floats);
            this.strings = copy(strings);
            this.flags = copy(flags);
            this.colors = copy(colors);
            if (this.floats.stream().anyMatch(value -> !Float.isFinite(value))) {
                throw new IllegalArgumentException("custom-model-data.floats");
            }
        }

        private static <T> List<T> copy(@Nullable List<T> values) {
            return values == null ? List.of() : List.copyOf(values);
        }
    }

    @SuppressWarnings("UnstableApiUsage")
    static Consumer<ItemStack> modelData(YamlElement input, ItemCompileContext<Player, ItemStack> context) {
        var model = bind(context, input, ModelData.class, "floats", "strings", "flags", "colors");
        var colors = model.colors().stream().map(PaperComponents::color).toList();
        return item -> item.editMeta(meta -> {
            var data = meta.getCustomModelDataComponent();
            data.setFloats(model.floats());
            data.setStrings(model.strings());
            data.setFlags(model.flags());
            data.setColors(colors);
            meta.setCustomModelDataComponent(data);
        });
    }

    private static Color color(String hex) {
        if (!hex.matches("#[a-fA-F0-9]{6}")) throw new IllegalArgumentException("Expected #RRGGBB");
        return Color.fromRGB(Integer.parseInt(hex.substring(1), 16));
    }

    private static float nonnegative(BigDecimal number) {
        float value = number.floatValue();
        if (number.signum() < 0 || !Float.isFinite(value)) throw new IllegalArgumentException("Expected nonnegative finite number");
        return value;
    }
}
