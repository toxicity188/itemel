/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.provider;

import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.itemel.exception.ItemParseException;
import io.github.toxicity188.lexel.Lexel;

import java.util.Objects;

/**
 * Host services and diagnostics for a single source or component compilation.
 *
 * @param gaml host payload binder
 * @param lexel host text engine
 * @param providerId source type or canonical component ID
 * @param path diagnostic path within the declaration
 * @param <P> recipient type
 * @param <I> platform item type
 * @since 1.1.0
 */
public record ItemCompileContext<P, I>(
    Gaml gaml,
    Lexel<P> lexel,
    String providerId,
    String path
) {
    /**
     * Retains the supplied services by identity.
     *
     * @since 1.1.0
     */
    public ItemCompileContext {
        Objects.requireNonNull(gaml);
        Objects.requireNonNull(lexel);
        Objects.requireNonNull(providerId);
        Objects.requireNonNull(path);
    }

    /**
     * Binds a detached payload with the host adapters.
     *
     * @param payload source or component value
     * @param type target class
     * @param <T> configuration type
     * @return the non-null configuration
     * @throws ItemParseException if binding fails or returns null
     * @since 1.1.0
     */
    public <T> T bind(YamlElement payload, Class<T> type) {
        return bind(payload, TypeToken.get(type));
    }

    /**
     * Binds a detached payload including generic arguments.
     *
     * @param payload source or component value
     * @param type exact target type
     * @param <T> configuration type
     * @return the non-null configuration
     * @throws ItemParseException if binding fails or returns null
     * @since 1.1.0
     */
    public <T> T bind(YamlElement payload, TypeToken<T> type) {
        try {
            return Objects.requireNonNull(gaml.fromYamlTree(payload, type), "Null payload");
        } catch (RuntimeException failure) {
            throw new ItemParseException(path + ": invalid payload for " + providerId, failure);
        }
    }
}
