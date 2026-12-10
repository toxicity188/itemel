/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel;

/**
 * Full item data encoded on the named Minecraft version.
 *
 * @param format           encoding identifier, currently snbt
 * @param minecraftVersion source runtime version
 * @param data             detached full item compound, including native version data when present
 * @since 1.0.0
 */
public record ItemSnapshot(String format, String minecraftVersion, String data) {
    /**
     * Rejects unsupported formats and blank metadata or payloads.
     * @since 1.0.0
     */
    public ItemSnapshot {
        if (!"snbt".equals(format) || minecraftVersion.isBlank() || data.isBlank()) {
            throw new IllegalArgumentException("Invalid item snapshot");
        }
    }
}
