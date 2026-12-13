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
import io.github.toxicity188.itemel.definition.ItemComponent;
import io.github.toxicity188.itemel.exception.UnsupportedItemFeatureException;
import io.github.toxicity188.itemel.provider.ItemCompileContext;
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
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

import static io.github.toxicity188.itemel.paper.PaperItemel.key;

/**
 * Typed subsets of the native component schemas. Full schemas can use raw patches.
 * @since 1.0.0
 */
final class PaperComponents {
    private static final Map<String, AttributeModifier.Operation> OPERATIONS = Map.of(
        "add_value", AttributeModifier.Operation.ADD_NUMBER,
        "add_multiplied_base", AttributeModifier.Operation.ADD_SCALAR,
        "add_multiplied_total", AttributeModifier.Operation.MULTIPLY_SCALAR_1
    );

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

    static PaperPlan.Fixed dyedColor(YamlElement input) {
        return set(
            DataComponentTypes.DYED_COLOR,
            DyedItemColor.dyedItemColor().color(color(input.asScalar().asString())).build()
        );
    }

    static PaperPlan.Fixed profile(YamlElement input, ItemCompileContext<Player, ItemStack> context) {
        return set(
            DataComponentTypes.PROFILE,
            bind(context, input, Profile.class).build()
        );
    }

    static PaperPlan.Fixed potion(YamlElement input, ItemCompileContext<Player, ItemStack> context) {
        var value = bind(context, input, Potion.class);
        var potion = PotionContents.potionContents();
        if (value.potion() != null) {
            potion.potion(Objects.requireNonNull(Registry.POTION.get(key(value.potion())), "potion"));
        }
        if (value.color() != null) potion.customColor(color(value.color()));
        return set(DataComponentTypes.POTION_CONTENTS, potion.build());
    }

    static PaperPlan.Fixed food(YamlElement input, ItemCompileContext<Player, ItemStack> context) {
        var value = bind(context, input, Food.class);
        int nutrition = value.nutrition().intValueExact();
        if (nutrition < 0) throw new IllegalArgumentException("Negative nutrition");
        var food = FoodProperties.food().nutrition(nutrition).saturation(nonnegative(value.saturation()));
        if (value.canAlwaysEat() != null) food.canAlwaysEat(value.canAlwaysEat());
        return set(DataComponentTypes.FOOD, food.build());
    }

    static PaperPlan.Fixed consumable(YamlElement input, ItemCompileContext<Player, ItemStack> context) {
        var value = bind(context, input, ConsumableData.class);
        var consumable = Consumable.consumable()
            .consumeSeconds(nonnegative(value.seconds()));
        if (value.particles() != null) consumable.hasConsumeParticles(value.particles());
        return set(DataComponentTypes.CONSUMABLE, consumable.build());
    }

    static PaperPlan.Fixed equippable(YamlElement input, ItemCompileContext<Player, ItemStack> context) {
        var value = bind(context, input, Equipment.class);
        var slot = EquipmentSlot.valueOf(value.slot().toUpperCase(Locale.ROOT));
        return set(DataComponentTypes.EQUIPPABLE, Equippable.equippable(slot).build());
    }

    static PaperPlan.Fixed attributes(YamlElement input, ItemCompileContext<Player, ItemStack> context) {
        var modifiers = ItemAttributeModifiers.itemAttributes();
        var ids = new HashSet<NamespacedKey>();
        for (var entry : input.asSequence()) {
            var value = bind(context, entry, Attribute.class);
            var id = key(value.id());
            var type = Objects.requireNonNull(Registry.ATTRIBUTE.get(key(value.type())), "attribute type");
            var amount = value.amount().doubleValue();
            if (!Double.isFinite(amount) || !ids.add(id)) {
                throw new IllegalArgumentException("Invalid attribute modifier " + id);
            }
            var operation = Objects.requireNonNull(OPERATIONS.get(value.operation()), "Unknown attribute operation");
            @SuppressWarnings("UnstableApiUsage")
            var slot = value.slot() == null
                ? EquipmentSlotGroup.ANY
                : Objects.requireNonNull(EquipmentSlotGroup.getByName(value.slot()), "slot");
            modifiers.addModifier(type, new AttributeModifier(id, amount, operation, slot));
        }
        return set(DataComponentTypes.ATTRIBUTE_MODIFIERS, modifiers.build());
    }

    static PaperPlan.Fixed tooltip(YamlElement input, ItemCompileContext<Player, ItemStack> context) {
        if (Registry.DATA_COMPONENT_TYPE.get(key(ItemComponent.TOOLTIP_DISPLAY.id())) == null) {
            throw new UnsupportedItemFeatureException("minecraft:tooltip_display.hidden-components", null);
        }
        return ModernTooltip.compile(bind(context, input, Tooltip.class));
    }

    private static final class ModernTooltip {
        static PaperPlan.Fixed compile(Tooltip value) {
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

    private static <T> PaperPlan.Fixed set(DataComponentType.Valued<T> type, T value) {
        return new PaperPlan.Fixed(item -> item.setData(type, value));
    }

    // Hosts can permit unknown properties. Only the built-in record schemas are closed.
    private static final ClassValue<Set<String>> FIELDS = new ClassValue<>() {
        @Override
        protected Set<String> computeValue(Class<?> type) {
            return Arrays.stream(type.getRecordComponents())
                .map(field -> {
                    var name = field.getAnnotation(SerializedName.class);
                    return name == null ? field.getName() : name.value();
                })
                .collect(Collectors.toUnmodifiableSet());
        }
    };

    private static <T extends Record> T bind(
        ItemCompileContext<Player, ItemStack> context,
        YamlElement node,
        Class<T> type
    ) {
        var fields = FIELDS.get(type);
        for (var key : node.asMapping().entries().keySet()) {
            if (!fields.contains(key)) throw new IllegalArgumentException("Unexpected field: " + key);
        }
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
    static PaperPlan.Fixed modelData(YamlElement input, ItemCompileContext<Player, ItemStack> context) {
        try {
            ItemMeta.class.getMethod("getCustomModelDataComponent");
        } catch (NoSuchMethodException absent) {
            throw new UnsupportedItemFeatureException(context.providerId(), absent);
        }
        var model = bind(context, input, ModelData.class);
        var colors = model.colors().stream().map(PaperComponents::color).toList();
        return new PaperPlan.Fixed(item -> item.editMeta(meta -> {
            var data = meta.getCustomModelDataComponent();
            data.setFloats(model.floats());
            data.setStrings(model.strings());
            data.setFlags(model.flags());
            data.setColors(colors);
            meta.setCustomModelDataComponent(data);
        }));
    }

    private static Color color(String hex) {
        if (!hex.matches("#[a-fA-F0-9]{6}")) throw new IllegalArgumentException("Expected #RRGGBB");
        return Color.fromRGB(Integer.parseInt(hex.substring(1), 16));
    }

    private static float nonnegative(BigDecimal number) {
        float value = number.floatValue();
        if (number.signum() < 0 || !Float.isFinite(value)) {
            throw new IllegalArgumentException("Expected nonnegative finite number");
        }
        return value;
    }
}
