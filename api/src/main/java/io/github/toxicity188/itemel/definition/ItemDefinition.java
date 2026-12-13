/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.definition;

import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.itemel.exception.ItemParseException;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * A detached declaration. On Paper, parsing performs the remaining platform validation.
 *
 * @param fields source fields copied recursively, including nested component values
 * @since 1.0.0
 */
public record ItemDefinition(YamlMapping fields) {
    /** YAML key for {@code material}. */
    public static final String MATERIAL = "material";
    /** YAML key for {@code source}. */
    public static final String SOURCE = "source";
    /** YAML key for {@code amount}. */
    public static final String AMOUNT = "amount";
    /** YAML key for {@code components}. */
    public static final String COMPONENTS = "components";
    /** YAML key for {@code components-snbt}. */
    public static final String COMPONENTS_SNBT = "components-snbt";
    /** YAML key for {@code custom-data-snbt}. */
    public static final String CUSTOM_DATA_SNBT = "custom-data-snbt";
    /** YAML key for {@code remove-components}. */
    public static final String REMOVE_COMPONENTS = "remove-components";
    /** YAML key for {@code reset-components}. */
    public static final String RESET_COMPONENTS = "reset-components";
    /** YAML key for {@code type}. */
    public static final String TYPE = "type";
    /** YAML key for {@code id}. */
    public static final String ID = "id";
    /** YAML key for {@code context}. */
    public static final String CONTEXT = "context";

    private static final Set<String> FIELDS = Set.of(
        MATERIAL,
        SOURCE,
        AMOUNT,
        COMPONENTS,
        COMPONENTS_SNBT,
        CUSTOM_DATA_SNBT,
        REMOVE_COMPONENTS,
        RESET_COMPONENTS
    );

    /**
     * Copies and validates the source, field names and null policy.
     *
     * @throws ItemParseException if the base is ambiguous or absent, a key is unknown or a value is null
     * @since 1.0.0
     */
    public ItemDefinition {
        fields = fields.deepCopy();
        if (fields.contains(SOURCE) == fields.contains(MATERIAL)) {
            throw new ItemParseException("Expected exactly one of material and source");
        }
        for (var entry : fields) {
            if (!FIELDS.contains(entry.getKey()) && ItemComponent.fromAlias(entry.getKey()) == null) {
                throw new ItemParseException("Unknown field: " + entry.getKey());
            }
            var suffix = nullPath(entry.getValue());
            if (suffix != null) throw new ItemParseException("Unexpected null at " + entry.getKey() + suffix);
        }
    }

    // The declaration rejects explicit nulls even inside opaque trees. Build a path only on failure.
    private static @Nullable String nullPath(YamlElement node) {
        if (node.isNull()) return "";
        if (node.isMapping()) {
            for (var entry : node.asMapping()) {
                var suffix = nullPath(entry.getValue());
                if (suffix != null) return "." + entry.getKey() + suffix;
            }
        } else if (node.isSequence()) {
            int index = 0;
            for (var value : node.asSequence()) {
                var suffix = nullPath(value);
                if (suffix != null) return "[" + index + "]" + suffix;
                index++;
            }
        }
        return null;
    }

    /**
     * Exposes a detached tree for serialization or editing.
     *
     * @return a fresh, independently mutable copy of the entire declaration
     * @since 1.0.0
     */
    @Override
    public YamlMapping fields() {
        return fields.deepCopy();
    }
}
