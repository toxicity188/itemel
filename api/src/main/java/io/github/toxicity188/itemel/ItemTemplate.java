/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel;

import io.github.toxicity188.itemel.exception.ItemRenderException;
import io.github.toxicity188.lexel.context.Context;

/**
 * Builds an independently owned item on the platform thread.
 *
 * @param <P> recipient type
 * @param <I> platform item type
 * @since 1.0.0
 */
@FunctionalInterface
public interface ItemTemplate<P, I> {
    /**
     * Renders a new item with the given recipient and values.
     *
     * @param player  non-null recipient
     * @param context values for this call
     * @return independently owned item
     * @throws ItemRenderException if an engine-owned render fails
     * @since 1.0.0
     */
    I build(P player, Context context);

    /**
     * Renders using an empty context.
     *
     * @param player non-null recipient
     * @return independently owned item
     * @since 1.0.0
     */
    default I build(P player) {
        return build(player, Context.empty());
    }
}
