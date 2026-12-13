/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel;

import io.github.toxicity188.itemel.definition.ItemDefinition;
import io.github.toxicity188.itemel.exception.ItemParseException;
import io.github.toxicity188.itemel.exception.ItemRenderException;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * Immutable snapshot of compiled named items.
 *
 * @param <P>     recipient type
 * @param <I>     platform item type
 * @param entries named templates copied into the immutable snapshot
 * @since 1.0.0
 */
public record ItemRegistry<P, I>(Map<String, ItemTemplate<P, I>> entries) {
    /**
     * Takes an immutable snapshot of the supplied map.
     * @since 1.0.0
     */
    public ItemRegistry {
        entries = Map.copyOf(entries);
    }

    /**
     * Compiles each declaration once and binds named callbacks to the platform's ownership policy.
     * Existing registry instances retain their original compiled templates.
     *
     * @param <P>         recipient type
     * @param <I>         platform item type
     * @param definitions declarative registrations
     * @param callbacks   executable registrations evaluated only at render
     * @param compiler    compiler bound to the new engine
     * @param copy        validates a callback result and returns an independent platform item
     * @return immutable registry snapshot
     * @throws ItemParseException if compilation fails or a key is registered twice
     * @since 1.0.0
     */
    public static <P, I> ItemRegistry<P, I> compile(
        Map<String, ItemDefinition> definitions,
        Map<String, ItemTemplate<P, I>> callbacks,
        Function<ItemDefinition, ItemTemplate<P, I>> compiler,
        UnaryOperator<I> copy
    ) {
        var templates = new LinkedHashMap<String, ItemTemplate<P, I>>();
        definitions.forEach((key, value) -> {
            if (callbacks.containsKey(key)) throw new ItemParseException("Duplicate item: " + key);
            try {
                templates.put(key, named(key, Objects.requireNonNull(compiler.apply(value))));
            } catch (RuntimeException failure) {
                throw new ItemParseException("items." + key + ": " + failure.getMessage(), failure);
            }
        });
        callbacks.forEach((key, callback) -> templates.put(key, named(key, (player, context) ->
            Objects.requireNonNull(copy.apply(Objects.requireNonNull(callback.build(player, context)))))));
        return new ItemRegistry<>(templates);
    }

    private static <P, I> ItemTemplate<P, I> named(String key, ItemTemplate<P, I> template) {
        return (player, context) -> {
            Objects.requireNonNull(player);
            Objects.requireNonNull(context);
            try {
                return template.build(player, context);
            } catch (RuntimeException failure) {
                throw new ItemRenderException("items." + key + ": " + failure.getMessage(), failure);
            }
        };
    }

    /**
     * Looks up a compiled template.
     *
     * @param key registry key
     * @return registered template or null if absent
     * @since 1.0.0
     */
    public @Nullable ItemTemplate<P, I> get(String key) {
        return entries.get(key);
    }

    /**
     * Tests membership in this snapshot.
     *
     * @param key registry key
     * @return whether the key exists
     * @since 1.0.0
     */
    public boolean contains(String key) {
        return entries.containsKey(key);
    }

    /**
     * Lists registered keys.
     *
     * @return unmodifiable key set
     * @since 1.0.0
     */
    public Set<String> keys() {
        return entries.keySet();
    }
}
