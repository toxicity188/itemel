/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel;

import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.gaml.tree.YamlMapping;

import java.util.Set;

/**
 * A detached declaration. On Paper, parsing performs the remaining platform validation.
 *
 * @param fields source fields copied recursively, including nested component values
 * @since 1.0.0
 */
public record ItemDefinition(YamlMapping fields) {
    private static final Set<String> FIELDS = Set.of("material", "source", "amount", "name",
        "item-name", "lore", "glint", "damage", "max-damage", "max-stack-size", "unbreakable",
        "item-model", "custom-model-data", "enchantments", "hide-tooltip", "components",
        "components-snbt", "custom-data-snbt", "remove-components", "reset-components");

    /**
     * Copies and validates the source, field names and null policy.
     * @since 1.0.0
     */
    public ItemDefinition {
        fields = fields.deepCopy();
        if (fields.contains("source") == fields.contains("material")) {
            throw new ItemParseException("Expected exactly one of material and source");
        }
        for (var entry : fields) {
            if (!FIELDS.contains(entry.getKey())) throw new ItemParseException("Unknown field: " + entry.getKey());
            rejectNull(entry.getValue(), entry.getKey());
        }
    }

    private static void rejectNull(YamlElement node, String path) {
        if (node.isNull()) throw new ItemParseException("Unexpected null at " + path);
        if (node.isMapping()) {
            for (var entry : node.asMapping()) rejectNull(entry.getValue(), path + "." + entry.getKey());
        } else if (node.isSequence()) {
            int index = 0;
            for (var value : node.asSequence()) rejectNull(value, path + "[" + index++ + "]");
        }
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
