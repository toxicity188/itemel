/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.paper;

import io.github.toxicity188.gaml.annotation.SerializedName;
import io.github.toxicity188.gaml.annotation.YamlNullable;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.gaml.tree.YamlScalar;
import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.itemel.definition.ItemComponent;
import io.github.toxicity188.itemel.exception.ItemParseException;
import io.github.toxicity188.itemel.exception.UnsupportedItemFeatureException;
import io.github.toxicity188.itemel.provider.ItemCompileContext;
import io.github.toxicity188.itemel.provider.ItemModifier;
import org.bukkit.Registry;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.*;

import static io.github.toxicity188.itemel.definition.ItemDefinition.*;
import static io.github.toxicity188.itemel.paper.PaperItemel.key;

/** One compilation owns all conflict checks, including raw keys and native removals. */
final class PaperCompiler {
    private record Fields(
        @SerializedName(AMOUNT) @YamlNullable @Nullable YamlElement amount,
        @SerializedName(COMPONENTS_SNBT) @YamlNullable @Nullable YamlScalar raw,
        @SerializedName(CUSTOM_DATA_SNBT) @YamlNullable @Nullable YamlScalar custom,
        @SerializedName(REMOVE_COMPONENTS) @YamlNullable @Nullable List<YamlScalar> remove,
        @SerializedName(RESET_COMPONENTS) @YamlNullable @Nullable List<YamlScalar> reset
    ) {}

    private final PaperItemel engine;
    private final Map<String, PaperCodecs.Registration> codecs;
    private final Set<String> used = new HashSet<>();
    private final List<ItemModifier<Player, ItemStack>> steps = new ArrayList<>();

    PaperCompiler(PaperItemel engine, Map<String, PaperCodecs.Registration> codecs) {
        this.engine = engine;
        this.codecs = codecs;
    }

    ItemTemplate<Player, ItemStack> compile(PaperPlan.Base base, YamlMapping fields) {
        var typed = new TreeMap<String, YamlElement>();
        var components = fields.remove(COMPONENTS);
        if (components != null) {
            for (var entry : components.asMapping()) {
                typed.put(claim(entry.getKey()), entry.getValue());
            }
        }
        for (var component : ItemComponent.values()) {
            var alias = component.alias();
            if (alias == null) continue;
            var value = fields.remove(alias);
            if (value != null) typed.put(claim(component.id()), value);
        }
        var values = Objects.requireNonNull(engine.gaml().fromYamlTree(fields, Fields.class));
        var patch = PaperPatch.compile(values.raw(), values.custom(), this::claim);
        change(values.remove(), true);
        change(values.reset(), false);

        var text = new ArrayList<ItemModifier<Player, ItemStack>>();
        var callbacks = new ArrayList<ItemModifier<Player, ItemStack>>();
        int nativeStart = steps.size();
        for (var entry : typed.entrySet()) {
            var id = entry.getKey();
            var registration = codecs.get(id);
            if (registration == null) throw new ItemParseException("components." + id + ": unknown component");
            var step = compileComponent(id, entry.getValue(), registration);
            switch (registration.phase()) {
                case MAX_DAMAGE -> steps.add(nativeStart, step);
                case DATA -> steps.add(step);
                case TEXT -> text.add(step);
                case CALLBACK -> callbacks.add(step);
            }
        }
        // Callbacks see rendered text. Without callbacks, a fixed count can join the prototype.
        if (!callbacks.isEmpty()) {
            steps.addAll(text);
            steps.addAll(callbacks);
        }
        if (values.amount() != null) {
            steps.add(PaperCodecs.number(engine.gaml(), values.amount(), ItemStack::setAmount, 1, 99));
        }
        int dataEnd = steps.size();
        if (callbacks.isEmpty()) steps.addAll(text);
        return PaperPlan.compile(base, patch, steps, dataEnd);
    }

    private String claim(String name) {
        var key = key(name);
        var id = key.toString();
        var conflict = id.equals("minecraft:hide_tooltip") && Registry.DATA_COMPONENT_TYPE.get(key) != null
            ? ItemComponent.TOOLTIP_DISPLAY.id() : id;
        if (!used.add(conflict)) throw new IllegalArgumentException("Conflicting component: " + id);
        return id;
    }

    private void change(@Nullable List<YamlScalar> ids, boolean remove) {
        if (ids == null) return;
        for (var name : ids) {
            var id = claim(name.asString());
            var type = Objects.requireNonNull(Registry.DATA_COMPONENT_TYPE.get(key(id)), id);
            steps.add(new PaperPlan.Fixed(item -> {
                if (remove) item.unsetData(type);
                else item.resetData(type);
            }));
        }
    }

    private ItemModifier<Player, ItemStack> compileComponent(
        String id,
        YamlElement node,
        PaperCodecs.Registration registration
    ) {
        var path = COMPONENTS + "." + id;
        var context = new ItemCompileContext<Player, ItemStack>(engine.gaml(), engine.lexel(), id, path);
        try {
            var step = Objects.requireNonNull(registration.codec().compile(node, context), "Codec returned null");
            if (step instanceof PaperPlan.Fixed(var action)) {
                return new PaperPlan.Fixed(item -> {
                    try {
                        action.accept(item);
                    } catch (RuntimeException failure) {
                        throw new IllegalArgumentException(path, failure);
                    }
                });
            }
            return (player, values, item) -> {
                try {
                    step.apply(player, values, item);
                } catch (RuntimeException failure) {
                    throw new IllegalArgumentException(path, failure);
                }
            };
        } catch (UnsupportedItemFeatureException unsupported) {
            throw unsupported;
        } catch (RuntimeException failure) {
            throw new ItemParseException(path, failure);
        }
    }
}
