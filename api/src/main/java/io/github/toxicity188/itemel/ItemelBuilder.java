/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel;

import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.itemel.definition.ItemDefinition;
import io.github.toxicity188.itemel.exception.ItemParseException;
import io.github.toxicity188.itemel.provider.ItemCompileContext;
import io.github.toxicity188.itemel.provider.ItemComponentCodec;
import io.github.toxicity188.itemel.provider.ItemModifier;
import io.github.toxicity188.itemel.provider.ItemSource;
import io.github.toxicity188.itemel.provider.ItemSourceProvider;

import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Mutable engine configuration. Each create snapshots its registrations.
 *
 * @param <P> recipient type
 * @param <I> platform item type
 * @since 1.0.0
 */
public interface ItemelBuilder<P, I> {
    /**
     * Exposes the binder shared by all engines created from this builder.
     *
     * @return the retained binder
     * @since 1.1.0
     */
    Gaml gaml();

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
     * Registers a compiler for a source mapping without its {@code type} field.
     *
     * @param key unique source type
     * @param provider compiler returning a borrowed base template
     * @return this builder
     * @since 1.1.0
     */
    ItemelBuilder<P, I> sourceProvider(String key, ItemSourceProvider<P, I> provider);

    /**
     * Binds a source mapping without its {@code type} field once with the host Gaml.
     *
     * @param key unique source type
     * @param type exact payload type
     * @param compiler prepares a template returning a borrowed base
     * @param <T> payload type
     * @return this builder
     * @since 1.1.0
     */
    default <T> ItemelBuilder<P, I> sourceProvider(
        String key,
        Class<T> type,
        Function<T, ItemTemplate<P, I>> compiler
    ) {
        return sourceProvider(key, TypeToken.get(type), compiler);
    }

    /**
     * Binds a source mapping without its {@code type} field once with the host Gaml.
     *
     * @param key unique source type
     * @param type exact payload type
     * @param compiler prepares a template returning a borrowed base with host services
     * @param <T> payload type
     * @return this builder
     * @since 1.1.0
     */
    default <T> ItemelBuilder<P, I> sourceProvider(
        String key,
        Class<T> type,
        BiFunction<T, ItemCompileContext<P, I>, ItemTemplate<P, I>> compiler
    ) {
        return sourceProvider(key, TypeToken.get(type), compiler);
    }

    /**
     * Binds a source mapping without its {@code type} field once with the host Gaml including generic arguments.
     *
     * @param key unique source type
     * @param type exact payload type
     * @param compiler prepares a template returning a borrowed base
     * @param <T> payload type
     * @return this builder
     * @since 1.1.0
     */
    default <T> ItemelBuilder<P, I> sourceProvider(
        String key,
        TypeToken<T> type,
        Function<T, ItemTemplate<P, I>> compiler
    ) {
        Objects.requireNonNull(compiler);
        return sourceProvider(key, type, (payload, context) -> compiler.apply(payload));
    }

    /**
     * Binds a source mapping without its {@code type} field once with the host Gaml including generic arguments.
     *
     * @param key unique source type
     * @param type exact payload type
     * @param compiler prepares a template returning a borrowed base with host services
     * @param <T> payload type
     * @return this builder
     * @since 1.1.0
     */
    default <T> ItemelBuilder<P, I> sourceProvider(
        String key,
        TypeToken<T> type,
        BiFunction<T, ItemCompileContext<P, I>, ItemTemplate<P, I>> compiler
    ) {
        Objects.requireNonNull(type);
        Objects.requireNonNull(compiler);
        return sourceProvider(key, (payload, context) -> compiler.apply(context.bind(payload, type), context));
    }

    /**
     * Adds legacy ID resolvers atomically.
     *
     * @param entries registrations to copy
     * @return this builder
     * @throws IllegalArgumentException for blank, reserved or duplicate keys
     * @since 1.1.0
     */
    ItemelBuilder<P, I> sources(Map<String, ? extends ItemSource<P, I>> entries);

    /**
     * Adds source compilers atomically.
     *
     * @param entries registrations to copy
     * @return this builder
     * @throws IllegalArgumentException for blank, reserved or duplicate keys
     * @since 1.1.0
     */
    ItemelBuilder<P, I> sourceProviders(Map<String, ? extends ItemSourceProvider<P, I>> entries);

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
     * Registers a codec with access to the host services.
     *
     * @param key unique component ID
     * @param codec compiler invoked once per declaration
     * @return this builder
     * @since 1.1.0
     */
    ItemelBuilder<P, I> component(String key, ItemComponentCodec.Contextual<P, I> codec);

    /**
     * Binds a component once with the host Gaml.
     *
     * @param key unique component ID
     * @param type exact payload type
     * @param compiler prepares a modifier
     * @param <T> payload type
     * @return this builder
     * @since 1.1.0
     */
    default <T> ItemelBuilder<P, I> component(
        String key,
        Class<T> type,
        Function<T, ItemModifier<P, I>> compiler
    ) {
        return component(key, TypeToken.get(type), compiler);
    }

    /**
     * Binds a component once with the host Gaml.
     *
     * @param key unique component ID
     * @param type exact payload type
     * @param compiler prepares a modifier with host services
     * @param <T> payload type
     * @return this builder
     * @since 1.1.0
     */
    default <T> ItemelBuilder<P, I> component(
        String key,
        Class<T> type,
        BiFunction<T, ItemCompileContext<P, I>, ItemModifier<P, I>> compiler
    ) {
        return component(key, TypeToken.get(type), compiler);
    }

    /**
     * Binds a component once with the host Gaml including generic arguments.
     *
     * @param key unique component ID
     * @param type exact payload type
     * @param compiler prepares a modifier
     * @param <T> payload type
     * @return this builder
     * @since 1.1.0
     */
    default <T> ItemelBuilder<P, I> component(
        String key,
        TypeToken<T> type,
        Function<T, ItemModifier<P, I>> compiler
    ) {
        Objects.requireNonNull(compiler);
        return component(key, type, (payload, context) -> compiler.apply(payload));
    }

    /**
     * Binds a component once with the host Gaml including generic arguments.
     *
     * @param key unique component ID
     * @param type exact payload type
     * @param compiler prepares a modifier with host services
     * @param <T> payload type
     * @return this builder
     * @since 1.1.0
     */
    default <T> ItemelBuilder<P, I> component(
        String key,
        TypeToken<T> type,
        BiFunction<T, ItemCompileContext<P, I>, ItemModifier<P, I>> compiler
    ) {
        Objects.requireNonNull(type);
        Objects.requireNonNull(compiler);
        return component(key, (payload, context) -> compiler.apply(context.bind(payload, type), context));
    }

    /**
     * Adds legacy component codecs atomically.
     *
     * @param entries registrations to copy
     * @return this builder
     * @throws IllegalArgumentException for blank, reserved or duplicate keys
     * @since 1.1.0
     */
    ItemelBuilder<P, I> components(Map<String, ? extends ItemComponentCodec<P, I>> entries);

    /**
     * Adds contextual component codecs atomically.
     *
     * @param entries registrations to copy
     * @return this builder
     * @throws IllegalArgumentException for blank, reserved or duplicate keys
     * @since 1.1.0
     */
    ItemelBuilder<P, I> componentCodecs(Map<String, ? extends ItemComponentCodec.Contextual<P, I>> entries);

    /**
     * Adds callback templates alongside named declarations atomically.
     *
     * @param entries registrations to copy
     * @return this builder
     * @throws IllegalArgumentException for blank, reserved or duplicate keys
     * @since 1.1.0
     */
    ItemelBuilder<P, I> templates(Map<String, ? extends ItemTemplate<P, I>> entries);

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
    ItemelBuilder<P, I> putAll(Map<String, ItemDefinition> definitions);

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
