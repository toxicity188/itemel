/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.paper;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.gaml.tree.YamlNull;
import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.itemel.gaml.ItemelGaml;
import io.github.toxicity188.itemel.snapshot.ItemSnapshot;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Binds concrete stacks as detached, same-runtime snapshots on the server thread.
 * @since 1.0.0
 */
public final class PaperItemelGaml {
    private PaperItemelGaml() {}

    /**
     * Registers both the snapshot adapter and the concrete item adapter.
     *
     * @param builder destination binder
     * @param engine  engine used for native snapshot conversion
     * @return the supplied builder
     * @since 1.0.0
     */
    public static GamlBuilder registerItems(GamlBuilder builder, Itemel<Player, ItemStack> engine) {
        return ItemelGaml.registerSnapshots(builder)
            .registerSerializer(ItemStack.class, (item, type, context) ->
                item == null ? new YamlNull() : context.serialize(engine.snapshot(item), ItemSnapshot.class))
            .registerDeserializer(ItemStack.class, (node, type, context) ->
                engine.restore(Objects.requireNonNull(context.deserialize(node, ItemSnapshot.class))));
    }
}
