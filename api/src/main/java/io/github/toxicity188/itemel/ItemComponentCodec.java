/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel;

import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.lexel.Lexel;

/**
 * Compiles a detached declaration once per template.
 *
 * @param <P> recipient type
 * @param <I> platform item type
 * @since 1.0.0
 */
@FunctionalInterface
public interface ItemComponentCodec<P, I> {
    /**
     * Validates a declaration and prepares a reusable modifier.
     *
     * @param value detached configuration tree
     * @param lexel caller's configured text engine
     * @param path  diagnostic path
     * @return modifier evaluated on each render
     * @since 1.0.0
     */
    ItemModifier<P, I> compile(YamlElement value, Lexel<P> lexel, String path);
}
