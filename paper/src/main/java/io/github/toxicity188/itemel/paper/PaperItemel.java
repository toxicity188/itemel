/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.paper;

import de.tr7zw.changeme.nbtapi.NBT;
import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.itemel.*;
import io.github.toxicity188.lexel.Lexel;
import org.bukkit.Bukkit;
import org.bukkit.Registry;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/**
 * Paper engine. Compile and render on the owning server thread.
 * @since 1.0.0
 */
public final class PaperItemel implements Itemel<Player, ItemStack> {
    private final Builder settings;
    private final ItemRegistry<Player, ItemStack> registry;

    private PaperItemel(Builder builder) {
        settings = new Builder(builder);
        registry = ItemRegistry.compile(settings.items, settings.callbacks, this::parse, item -> valid(item).clone());
    }

    /**
     * Starts a Paper engine configuration using an existing text engine.
     *
     * @param lexel configured player text engine retained by identity
     * @return mutable builder confined to its configuring thread
     * @since 1.0.0
     */
    public static ItemelBuilder<Player, ItemStack> builder(Lexel<Player> lexel) {
        return new Builder(Objects.requireNonNull(lexel));
    }

    /**
     * {@inheritDoc}
     * @since 1.0.0
     */
    @Override
    public ItemRegistry<Player, ItemStack> registry() {
        return registry;
    }

    /**
     * {@inheritDoc}
     * @since 1.0.0
     */
    @Override
    public Lexel<Player> lexel() {
        return settings.lexel;
    }

    /**
     * {@inheritDoc}
     * @since 1.0.0
     */
    @Override
    public ItemelBuilder<Player, ItemStack> newBuilder() {
        return new Builder(settings);
    }

    /**
     * {@inheritDoc}
     * @since 1.0.0
     */
    @Override
    public ItemTemplate<Player, ItemStack> parse(ItemDefinition definition) {
        try {
            var fields = definition.fields();
            var base = base(fields);
            return PaperPlan.compile(base, fields, settings.codecs, lexel());
        } catch (ItemParseException failure) {
            throw failure;
        } catch (RuntimeException failure) {
            throw new ItemParseException("item: " + failure.getMessage(), failure);
        }
    }

    private PaperPlan.Base base(YamlMapping fields) {
        String id;
        if (fields.contains("source")) {
            var source = Objects.requireNonNull(fields.remove("source"), "source").asMapping();
            if (!source.entries().keySet().equals(Set.of("type", "id"))) throw new IllegalArgumentException("source");
            var type = PaperPlan.string(PaperPlan.required(source, "type"));
            id = PaperPlan.string(PaperPlan.required(source, "id"));
            if (id.isBlank()) throw new IllegalArgumentException("source.id is empty");
            if (!type.equals("minecraft")) {
                var supplier = Objects.requireNonNull(settings.sources.get(type), "Unknown source: " + type);
                return new PaperPlan.Base(null, (player, context) -> {
                    try {
                        return valid(supplier.resolve(id, player, context)).clone();
                    } catch (RuntimeException failure) {
                        throw new ItemRenderException("source." + type + ": " + id, failure);
                    }
                });
            }
        } else {
            id = PaperPlan.string(Objects.requireNonNull(fields.remove("material"), "material"));
        }
        var material = Registry.MATERIAL.get(PaperPlan.key(id));
        if (material == null || !material.isItem() || material.isAir()) throw new IllegalArgumentException("material: " + id);
        return new PaperPlan.Base(ItemStack.of(material), null);
    }

    static ItemStack valid(@org.jetbrains.annotations.Nullable ItemStack item) {
        if (item == null || item.isEmpty()) throw new IllegalArgumentException("Expected nonempty item");
        return item;
    }

    /**
     * {@inheritDoc}
     * @since 1.0.0
     */
    @Override
    public ItemSnapshot snapshot(ItemStack item) {
        return new ItemSnapshot("snbt", Bukkit.getMinecraftVersion(), NBT.itemStackToNBT(valid(item)).toString());
    }

    /**
     * {@inheritDoc}
     * @since 1.0.0
     */
    @Override
    public ItemStack restore(ItemSnapshot snapshot) {
        if (!Bukkit.getMinecraftVersion().equals(snapshot.minecraftVersion())) throw new IllegalArgumentException("Snapshot version mismatch");
        var data = NBT.parseNBT(snapshot.data());
        var item = valid(NBT.itemStackFromNBT(data));
        if (!NBT.itemStackToNBT(item).equals(data)) throw new IllegalArgumentException("Snapshot did not round-trip");
        return item;
    }

    private static final class Builder implements ItemelBuilder<Player, ItemStack> {
        final Lexel<Player> lexel;
        final Map<String, ItemDefinition> items = new LinkedHashMap<>();
        final Map<String, ItemTemplate<Player, ItemStack>> callbacks = new HashMap<>();
        final Map<String, ItemSource<Player, ItemStack>> sources = new HashMap<>();
        final Map<String, ItemComponentCodec<Player, ItemStack>> codecs = new HashMap<>();

        Builder(Lexel<Player> lexel) {
            this.lexel = lexel;
        }

        Builder(Builder original) {
            this(original.lexel);
            items.putAll(original.items);
            callbacks.putAll(original.callbacks);
            sources.putAll(original.sources);
            codecs.putAll(original.codecs);
        }

        private <T> Builder add(Map<String, T> map, String key, T value) {
            if (key.isBlank()) throw new IllegalArgumentException("Empty registration key");
            if (map.putIfAbsent(Objects.requireNonNull(key), Objects.requireNonNull(value)) != null)
                throw new IllegalArgumentException("Duplicate registration: " + key);
            return this;
        }

        public Builder put(String key, ItemDefinition value) {
            if (callbacks.containsKey(key)) throw new IllegalArgumentException("Duplicate item: " + key);
            return add(items, key, value);
        }

        public Builder put(String key, ItemTemplate<Player, ItemStack> value) {
            if (items.containsKey(key)) throw new IllegalArgumentException("Duplicate item: " + key);
            return add(callbacks, key, value);
        }

        public Builder putAll(Map<String, ItemDefinition> definitions) {
            var copy = Map.copyOf(definitions);
            for (var key : copy.keySet()) {
                if (key.isBlank()) throw new IllegalArgumentException("Empty registration key");
                if (callbacks.containsKey(key) || items.containsKey(key)) throw new IllegalArgumentException("Duplicate item: " + key);
            }
            items.putAll(copy);
            return this;
        }

        public Builder remove(String key) {
            items.remove(key);
            callbacks.remove(key);
            return this;
        }

        public Builder source(String key, ItemSource<Player, ItemStack> value) {
            if (key.equals("minecraft")) throw new IllegalArgumentException(key);
            return add(sources, key, value);
        }

        public Builder component(String key, ItemComponentCodec<Player, ItemStack> value) {
            var id = PaperPlan.key(key).toString();
            if (PaperPlan.BUILTINS.containsValue(id) || PaperComponents.KEYS.contains(id)) throw new IllegalArgumentException(id);
            return add(codecs, id, value);
        }

        public PaperItemel create() {
            return new PaperItemel(this);
        }
    }
}
