/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.snapshot;

/**
 * Full item data encoded on the named Minecraft version.
 *
 * @param format           encoding identifier, currently {@link #SNBT}
 * @param minecraftVersion source runtime version
 * @param data             detached full item compound, including native version data when present
 * @since 1.0.0
 */
public record ItemSnapshot(
    String format,
    String minecraftVersion,
    String data
) {
    /**
     * The wire identifier for a complete item compound in SNBT.
     * @since 1.1.0
     */
    public static final String SNBT = "snbt";

    /**
     * Captures a full native item compound for same-version restoration.
     *
     * @param minecraftVersion original Minecraft version
     * @param data complete SNBT compound, including native version fields when present
     * @return an immutable snapshot
     * @throws IllegalArgumentException if the version or data is blank
     * @since 1.1.0
     */
    public static ItemSnapshot snbt(String minecraftVersion, String data) {
        return new ItemSnapshot(SNBT, minecraftVersion, data);
    }

    /**
     * Rejects unsupported formats and blank metadata or payloads.
     *
     * @throws IllegalArgumentException if the format is unsupported or the version or data is blank
     * @since 1.0.0
     */
    public ItemSnapshot {
        if (!SNBT.equals(format) || minecraftVersion.isBlank() || data.isBlank()) {
            throw new IllegalArgumentException("Invalid item snapshot");
        }
    }
}
