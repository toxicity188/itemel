/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.provider;

import io.github.toxicity188.lexel.context.Context;

/**
 * Supplies a borrowed base item at render time.
 *
 * @param <P> recipient type
 * @param <I> platform item type
 * @since 1.0.0
 */
@FunctionalInterface
public interface ItemSource<P, I> {
    /**
     * Resolves a borrowed base at render time on the platform thread.
     *
     * @param id      source-specific identifier
     * @param player  recipient
     * @param context per-render values
     * @return nonempty borrowed item
     * @since 1.0.0
     */
    I resolve(String id, P player, Context context);
}
