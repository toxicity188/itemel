/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.provider;

import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.itemel.ItemTemplate;

/**
 * Compiles a source mapping once on the platform thread.
 *
 * @param <P> recipient type
 * @param <I> platform item type
 * @since 1.1.0
 */
@FunctionalInterface
public interface ItemSourceProvider<P, I> {
    /**
     * Validates the source without resolving a recipient's item.
     *
     * @param payload detached source mapping without the dispatch field {@code type}
     * @param context host services and diagnostic path
     * @return a template evaluated at render time whose nonempty result Paper copies
     * @since 1.1.0
     */
    ItemTemplate<P, I> compile(YamlElement payload, ItemCompileContext<P, I> context);
}
