/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.definition;

import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Built-in component IDs and their optional top-level YAML aliases.
 * The ID of each constant is its lowercase name in the Minecraft namespace.
 *
 * @since 1.1.0
 */
public enum ItemComponent {
    /** Top-level field {@code name}. */
    CUSTOM_NAME("name"),
    /** Top-level field {@code item-name}. */
    ITEM_NAME("item-name"),
    /** Top-level field {@code lore}. */
    LORE("lore"),
    /** Top-level field {@code damage}. */
    DAMAGE("damage"),
    /** Top-level field {@code max-damage}. */
    MAX_DAMAGE("max-damage"),
    /** Top-level field {@code max-stack-size}. */
    MAX_STACK_SIZE("max-stack-size"),
    /** Top-level field {@code glint}. */
    ENCHANTMENT_GLINT_OVERRIDE("glint"),
    /** Top-level field {@code unbreakable}. */
    UNBREAKABLE("unbreakable"),
    /** Top-level field {@code item-model}. */
    ITEM_MODEL("item-model"),
    /** Top-level field {@code custom-model-data}. */
    CUSTOM_MODEL_DATA("custom-model-data"),
    /** Top-level field {@code enchantments}. */
    ENCHANTMENTS("enchantments"),
    /** Top-level field {@code hide-tooltip}. */
    TOOLTIP_DISPLAY("hide-tooltip"),
    /** Leather dye color. */
    DYED_COLOR,
    /** Player profile with optional texture data. */
    PROFILE,
    /** Base potion and custom color. */
    POTION_CONTENTS,
    /** Nutrition and saturation. */
    FOOD,
    /** Consumption time and particles. */
    CONSUMABLE,
    /** Equipment slot. */
    EQUIPPABLE,
    /** Attribute modifier list. */
    ATTRIBUTE_MODIFIERS;

    private static final Map<String, ItemComponent> ALIASES = Arrays.stream(values())
        .filter(component -> component.alias != null)
        .collect(Collectors.toUnmodifiableMap(component -> component.alias, Function.identity()));

    private final String id = "minecraft:" + name().toLowerCase(Locale.ROOT);
    private final @Nullable String alias;

    ItemComponent() {
        this(null);
    }

    ItemComponent(@Nullable String alias) {
        this.alias = alias;
    }

    /**
     * Looks up a top-level convenience field.
     *
     * @param field exact YAML field name
     * @return the matching component, or null for other fields
     * @since 1.1.0
     */
    public static @Nullable ItemComponent fromAlias(String field) {
        return ALIASES.get(field);
    }

    /**
     * Returns the canonical key used for registration and conflict checks.
     *
     * @return the namespaced component ID
     * @since 1.1.0
     */
    public String id() {
        return id;
    }

    /**
     * Returns the shorthand used outside the components mapping.
     *
     * @return the YAML alias, or null for a component without shorthand
     * @since 1.1.0
     */
    public @Nullable String alias() {
        return alias;
    }
}
