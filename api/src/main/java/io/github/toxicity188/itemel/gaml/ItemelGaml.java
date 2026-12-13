/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.gaml;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.gaml.adapter.YamlDeserializer;
import io.github.toxicity188.gaml.annotation.SerializedName;
import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.gaml.tree.YamlNull;
import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.itemel.definition.ItemDefinition;
import io.github.toxicity188.itemel.snapshot.ItemSnapshot;
import io.github.toxicity188.lexel.gaml.LexelGaml;

import java.util.Objects;

/**
 * Registers exact declaration, snapshot and executable template bindings.
 * @since 1.0.0
 */
public final class ItemelGaml {
    private static final YamlDeserializer<ItemDefinition> DEFINITION =
        (node, type, context) -> new ItemDefinition(node.asMapping());

    private ItemelGaml() {}

    /**
     * Starts a binder with Lexel text, Itemel declarations and snapshot support.
     * Register host overrides before creating the binder.
     *
     * @return a fresh mutable builder
     * @since 1.1.0
     */
    public static GamlBuilder builder() {
        return registerSnapshots(registerDefinitions(LexelGaml.registerDefinitions(new GamlBuilder())));
    }

    /**
     * Binds declarations as their original detached mappings.
     *
     * @param builder destination binder
     * @return supplied builder
     * @since 1.0.0
     */
    public static GamlBuilder registerDefinitions(GamlBuilder builder) {
        return builder.registerSerializer(ItemDefinition.class, (item, type, context) ->
            item == null ? new YamlNull() : item.fields())
            .registerTypeHierarchyAdapter(ItemDefinition.class, DEFINITION);
    }

    private record Snapshot(
        @SerializedName("format") String format,
        @SerializedName("minecraft-version") String minecraftVersion,
        @SerializedName("data") String data
    ) {}

    /**
     * Binds detached snapshots with explicit format and Minecraft version.
     *
     * @param builder destination binder
     * @return supplied builder
     * @since 1.0.0
     */
    public static GamlBuilder registerSnapshots(GamlBuilder builder) {
        return builder.registerSerializer(ItemSnapshot.class, (item, type, context) -> {
            if (item == null) return new YamlNull();
            var value = new Snapshot(item.format(), item.minecraftVersion(), item.data());
            return context.serialize(value, Snapshot.class);
        }).registerDeserializer(ItemSnapshot.class, (node, type, context) -> {
            // The record requires all three keys. Reject extras and scalar coercion even on permissive hosts.
            var fields = node.asMapping().entries();
            if (fields.size() != 3
                || fields.values().stream().anyMatch(value -> !(value.asScalar().value() instanceof String))) {
                throw new IllegalArgumentException("Invalid snapshot fields at " + context.path());
            }
            Snapshot value = Objects.requireNonNull(context.deserialize(node, Snapshot.class));
            return new ItemSnapshot(value.format(), value.minecraftVersion(), value.data());
        });
    }

    /**
     * Deserializes executable templates through the active ItemDefinition adapter.
     * The default mapping decoder has lower priority than exact host registrations.
     *
     * @param <P>     recipient type
     * @param <I>     item type
     * @param builder destination binder
     * @param engine  owner of the compiled templates
     * @param token   complete template type including recipient and item
     * @return supplied builder
     * @since 1.0.0
     */
    public static <P, I> GamlBuilder registerTemplates(
        GamlBuilder builder,
        Itemel<P, I> engine,
        TypeToken<ItemTemplate<P, I>> token
    ) {
        return builder.registerTypeHierarchyAdapter(ItemDefinition.class, DEFINITION)
            .registerDeserializer(token, (node, type, context) ->
                engine.parse(Objects.requireNonNull(context.deserialize(node, ItemDefinition.class))))
            .registerSerializer(token, (template, type, context) -> {
                throw new UnsupportedOperationException("Serialize the ItemDefinition or a rendered ItemSnapshot at " + context.path());
            });
    }
}
