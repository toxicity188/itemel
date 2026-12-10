/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel;

/**
 * Mutable engine configuration. Each create snapshots its registrations.
 *
 * @param <P> recipient type
 * @param <I> platform item type
 * @since 1.0.0
 */
public interface ItemelBuilder<P, I> {
    /**
     * Registers a dynamically resolved base source.
     *
     * @param key    unique source type
     * @param source resolver invoked at render
     * @return this builder
     * @since 1.0.0
     */
    ItemelBuilder<P, I> source(String key, ItemSource<P, I> source);

    /**
     * Registers a codec for a unique canonical component key.
     *
     * @param key   component ID
     * @param codec compiler invoked once per definition
     * @return this builder
     * @since 1.0.0
     */
    ItemelBuilder<P, I> component(String key, ItemComponentCodec<P, I> codec);

    /**
     * Registers a declaration for compilation when creating an engine.
     *
     * @param key  unique registry key
     * @param item detached declaration
     * @return this builder
     * @since 1.0.0
     */
    ItemelBuilder<P, I> put(String key, ItemDefinition item);

    /**
     * Registers a callback whose rendered result is defensively copied by Paper.
     *
     * @param key      unique registry key
     * @param callback runtime template
     * @return this builder
     * @since 1.0.0
     */
    ItemelBuilder<P, I> put(String key, ItemTemplate<P, I> callback);

    /**
     * Adds declarations atomically and rejects duplicate keys.
     *
     * @param definitions named declarations
     * @return this builder
     * @since 1.0.0
     */
    ItemelBuilder<P, I> putAll(java.util.Map<String, ItemDefinition> definitions);

    /**
     * Removes a named definition or callback if present.
     *
     * @param key registry key
     * @return this builder
     * @since 1.0.0
     */
    ItemelBuilder<P, I> remove(String key);

    /**
     * Snapshots registrations and compiles named definitions.
     *
     * @return independent engine
     * @throws ItemParseException if a registered declaration fails compilation
     * @since 1.0.0
     */
    Itemel<P, I> create();
}
