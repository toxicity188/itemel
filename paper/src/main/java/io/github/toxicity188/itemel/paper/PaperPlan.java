/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.paper;

import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.itemel.exception.ItemRenderException;
import io.github.toxicity188.itemel.provider.ItemModifier;
import io.github.toxicity188.lexel.context.Context;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/** Folds only the fixed prefix of an ordered plan into a private prototype. */
final class PaperPlan {
    sealed interface Base permits Prototype, Dynamic {}

    record Prototype(ItemStack item) implements Base {}

    record Dynamic(ItemTemplate<Player, ItemStack> supplier) implements Base {}

    record Fixed(Consumer<ItemStack> action) implements ItemModifier<Player, ItemStack> {
        @Override
        public void apply(Player player, Context context, ItemStack item) {
            action.accept(item);
        }
    }

    static ItemTemplate<Player, ItemStack> compile(
        Base base,
        UnaryOperator<ItemStack> patch,
        List<ItemModifier<Player, ItemStack>> steps,
        int dataEnd
    ) {
        int first = 0;
        ItemTemplate<Player, ItemStack> create;
        switch (base) {
            case Prototype(var owned) -> {
                var cached = patch.apply(owned);
                while (first < steps.size() && steps.get(first) instanceof Fixed(var action)) {
                    action.accept(cached);
                    first++;
                }
                if (first >= dataEnd) validate(cached);
                create = (player, context) -> cached.clone();
            }
            case Dynamic(var supplier) -> create = (player, context) -> patch.apply(supplier.build(player, context));
        }
        var remaining = List.copyOf(steps.subList(first, steps.size()));
        boolean validateRender = base instanceof Dynamic || !remaining.isEmpty();
        return (player, context) -> {
            Objects.requireNonNull(player);
            Objects.requireNonNull(context);
            try {
                var item = create.build(player, context);
                for (var step : remaining) step.apply(player, context, item);
                if (validateRender) validate(item);
                return item;
            } catch (RuntimeException failure) {
                throw new ItemRenderException("item: " + failure.getMessage(), failure);
            }
        };
    }

    private static void validate(ItemStack item) {
        if (item.getAmount() < 1 || item.getAmount() > item.getMaxStackSize()) {
            throw new IllegalArgumentException("amount exceeds effective stack bounds");
        }
        var maxDamage = item.getData(DataComponentTypes.MAX_DAMAGE);
        if (maxDamage != null) {
            var damage = item.getData(DataComponentTypes.DAMAGE);
            if (item.getMaxStackSize() > 1 || (damage != null && damage > maxDamage)) {
                throw new IllegalArgumentException("Incompatible max_damage, damage or max_stack_size");
            }
        }
    }
}
