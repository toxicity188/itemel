/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel;

import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.itemel.definition.ItemDefinition;
import io.github.toxicity188.itemel.exception.ItemParseException;
import io.github.toxicity188.itemel.snapshot.ItemSnapshot;
import io.github.toxicity188.lexel.Lexel;

/**
 * Engine bound to the host Gaml and Lexel instances. Rebuilding retains both by identity.
 *
 * @param <P> recipient type
 * @param <I> platform item type
 * @since 1.0.0
 */
public interface Itemel<P, I> {
    /**
     * Compiles the declaration once using this engine's registries.
     *
     * @param definition detached source declaration
     * @return reusable template bound to this engine
     * @throws ItemParseException if validation or compilation fails
     * @since 1.0.0
     */
    ItemTemplate<P, I> parse(ItemDefinition definition);

    /**
     * Returns the text engine supplied at construction.
     *
     * @return caller-owned Lexel instance
     * @since 1.0.0
     */
    Lexel<P> lexel();

    /**
     * Returns the binder used to compile text and extension payloads.
     *
     * @return the same instance retained by {@link #newBuilder()}
     * @since 1.1.0
     */
    Gaml gaml();

    /**
     * Returns this engine's compiled names.
     *
     * @return immutable registry snapshot
     * @since 1.0.0
     */
    ItemRegistry<P, I> registry();

    /**
     * Copies registrations and original declarations for recompilation.
     *
     * @return independent mutable builder
     * @since 1.0.0
     */
    ItemelBuilder<P, I> newBuilder();

    /**
     * Captures a detached representation of a rendered item.
     *
     * @param item nonempty platform item
     * @return detached snapshot
     * @throws IllegalArgumentException if the item is empty
     * @since 1.0.0
     */
    ItemSnapshot snapshot(I item);

    /**
     * Decodes and validates a snapshot on the platform thread.
     *
     * @param snapshot snapshot produced on this runtime version
     * @return independently owned item
     * @throws IllegalArgumentException if the version differs or the native data fails validation
     * @since 1.0.0
     */
    I restore(ItemSnapshot snapshot);

    /**
     * Starts a declaration bound to this engine.
     *
     * @return new mutable builder
     * @since 1.0.0
     */
    default ItemBuilder<P, I> itemBuilder() {
        return new ItemBuilder<>(this);
    }
}
