/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.gaml.tree.YamlScalar;

/**
 * Registers exact declaration, snapshot and executable template bindings.
 * @since 1.0.0
 */
public final class ItemelGaml {
    private ItemelGaml() {
    }

    /**
     * Binds declarations as their original detached mappings.
     *
     * @param builder destination binder
     * @return supplied builder
     * @since 1.0.0
     */
    public static GamlBuilder registerDefinitions(GamlBuilder builder) {
        return builder.registerSerializer(ItemDefinition.class, (item, type, context) -> item == null ? new io.github.toxicity188.gaml.tree.YamlNull() : item.fields())
            .registerDeserializer(ItemDefinition.class, (node, type, context) -> new ItemDefinition(node.asMapping()));
    }

    /**
     * Binds detached snapshots with explicit format and Minecraft version.
     *
     * @param builder destination binder
     * @return supplied builder
     * @since 1.0.0
     */
    public static GamlBuilder registerSnapshots(GamlBuilder builder) {
        return builder.registerSerializer(ItemSnapshot.class, (item, type, context) -> {
            if (item == null) return new io.github.toxicity188.gaml.tree.YamlNull();
            var mapping = new YamlMapping();
            mapping.put("format", new YamlScalar(item.format()));
            mapping.put("minecraft-version", new YamlScalar(item.minecraftVersion()));
            mapping.put("data", new YamlScalar(item.data()));
            return mapping;
        }).registerDeserializer(ItemSnapshot.class, (node, type, context) -> {
            var map = node.asMapping();
            if (!map.entries().keySet().equals(java.util.Set.of("format", "minecraft-version", "data")))
                throw new IllegalArgumentException("Invalid snapshot fields");
            return new ItemSnapshot(string(map, "format"), string(map, "minecraft-version"), string(map, "data"));
        });
    }

    private static String string(YamlMapping map, String key) {
        if (map.get(key) instanceof YamlScalar scalar && scalar.value() instanceof String text) return text;
        throw new IllegalArgumentException("Expected snapshot string at " + key);
    }

    /**
     * Deserializes executable templates at the exact parameterized type supplied by the caller.
     *
     * @param <P>     recipient type
     * @param <I>     item type
     * @param builder destination binder
     * @param engine  owner of the compiled templates
     * @param token   complete template type including recipient and item
     * @return supplied builder
     * @since 1.0.0
     */
    public static <P, I> GamlBuilder registerTemplates(GamlBuilder builder, Itemel<P, I> engine,
                                                       TypeToken<ItemTemplate<P, I>> token) {
        return builder.registerDeserializer(token, (node, type, context) -> engine.parse(new ItemDefinition(node.asMapping())))
            .registerSerializer(token, (template, type, context) -> {
                throw new UnsupportedOperationException("Serialize the ItemDefinition or a rendered ItemSnapshot at " + context.path());
            });
    }
}
