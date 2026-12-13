/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.paper;

import de.tr7zw.changeme.nbtapi.NBT;
import de.tr7zw.changeme.nbtapi.iface.ReadableNBT;
import io.github.toxicity188.gaml.tree.YamlScalar;
import io.github.toxicity188.itemel.exception.ItemParseException;
import io.github.toxicity188.itemel.exception.UnsupportedItemFeatureException;
import org.bukkit.Registry;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.UnaryOperator;

import static io.github.toxicity188.itemel.definition.ItemDefinition.*;
import static io.github.toxicity188.itemel.paper.PaperItemel.key;

/** Compiles trusted SNBT once and checks native round trips before exposing a patched item. */
final class PaperPatch {
    static UnaryOperator<ItemStack> compile(
        @Nullable YamlScalar raw,
        @Nullable YamlScalar custom,
        Consumer<String> claim
    ) {
        if (custom != null) claim.accept("minecraft:custom_data");
        UnaryOperator<ItemStack> patch = UnaryOperator.identity();
        if (raw != null) {
            var data = compound(raw, COMPONENTS_SNBT);
            for (var id : data.getKeys()) {
                claim.accept(id);
                var key = key(id);
                if (!key.toString().equals(id) || Registry.DATA_COMPONENT_TYPE.get(key) == null) {
                    throw new IllegalArgumentException("Unknown raw component: " + id);
                }
            }
            patch = item -> apply(item, data);
        }
        if (custom == null) return patch;
        var data = compound(custom, CUSTOM_DATA_SNBT);
        var vanilla = patch;
        return base -> {
            var item = vanilla.apply(base);
            NBT.modify(item, tag -> {
                tag.mergeCompound(data);
            });
            return item;
        };
    }

    private static ItemStack apply(ItemStack item, ReadableNBT data) {
        var full = NBT.itemStackToNBT(item);
        var target = full.getOrCreateCompound(COMPONENTS);
        for (var id : data.getKeys()) {
            target.removeKey("!" + id);
            target.removeKey(id);
        }
        target.mergeCompound(data);
        var decoded = PaperItemel.valid(NBT.itemStackFromNBT(full));
        if (!full.equals(NBT.itemStackToNBT(decoded))) throw new IllegalArgumentException("Lossy components-snbt");
        return decoded;
    }

    private static ReadableNBT compound(YamlScalar node, String path) {
        try {
            var input = node.asString();
            if (input.length() > 1_048_576) throw new IllegalArgumentException("SNBT exceeds 1048576 characters");
            return NBT.parseNBT(input);
        } catch (ExceptionInInitializerError | NoClassDefFoundError unavailable) {
            throw new UnsupportedItemFeatureException(path + ": Item-NBT-API unavailable", unavailable);
        } catch (RuntimeException failure) {
            throw new ItemParseException(path + ": invalid SNBT compound", failure);
        }
    }
}
