/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.exception;

import org.jetbrains.annotations.Nullable;

/**
 * Reports compilation failure with the declaration path and original cause.
 * @since 1.0.0
 */
public class ItemParseException extends IllegalArgumentException {
    /**
     * Reports an invalid declaration.
     *
     * @param message diagnostic identifying the invalid declaration
     * @since 1.0.0
     */
    public ItemParseException(String message) {
        super(message);
    }

    /**
     * Retains the failure at its declaration or render boundary.
     *
     * @param message diagnostic including the failing path or feature
     * @param cause   underlying failure, if available
     * @since 1.0.0
     */
    public ItemParseException(String message, @Nullable Throwable cause) {
        super(message, cause);
    }
}
