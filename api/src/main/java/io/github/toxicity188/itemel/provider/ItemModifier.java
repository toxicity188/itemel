/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.provider;

import io.github.toxicity188.lexel.context.Context;

/**
 * Mutates only the owned item supplied for this render.
 *
 * @param <P> recipient type
 * @param <I> platform item type
 * @since 1.0.0
 */
@FunctionalInterface
public interface ItemModifier<P, I> {
    /**
     * Applies the compiled operation on the platform thread.
     *
     * @param player  recipient
     * @param context per-render values
     * @param item    mutable item owned by this render
     * @since 1.0.0
     */
    void apply(P player, Context context, I item);
}
