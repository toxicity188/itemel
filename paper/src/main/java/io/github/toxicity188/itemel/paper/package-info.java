/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

/**
 * Paper engine and concrete item bindings. Create engines after server registries are available.
 * Compile, render, snapshot and restore on the server thread. Every successful build or restore returns an owned stack.
 * @since 1.0.0
 */
@NotNullByDefault
package io.github.toxicity188.itemel.paper;

import org.jetbrains.annotations.NotNullByDefault;
