/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

/**
 * Platform-neutral engines, builders, templates and named registries. Arguments and results are non-null
 * unless annotated otherwise. Builders are mutable and confined to their configuring thread. Treat a
 * compiled engine as immutable. Execute its callbacks on the thread required by the platform.
 * @since 1.0.0
 */
@NotNullByDefault
package io.github.toxicity188.itemel;

import org.jetbrains.annotations.NotNullByDefault;
