/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel.paper;

import de.tr7zw.changeme.nbtapi.NBT;
import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.gaml.annotation.SerializedName;
import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.itemel.ItemRegistry;
import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.itemel.ItemelBuilder;
import io.github.toxicity188.itemel.definition.ItemDefinition;
import io.github.toxicity188.itemel.exception.ItemParseException;
import io.github.toxicity188.itemel.exception.ItemRenderException;
import io.github.toxicity188.itemel.exception.UnsupportedItemFeatureException;
import io.github.toxicity188.itemel.gaml.ItemelGaml;
import io.github.toxicity188.itemel.provider.ItemCompileContext;
import io.github.toxicity188.itemel.provider.ItemComponentCodec;
import io.github.toxicity188.itemel.provider.ItemSource;
import io.github.toxicity188.itemel.provider.ItemSourceProvider;
import io.github.toxicity188.itemel.snapshot.ItemSnapshot;
import io.github.toxicity188.lexel.Lexel;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Function;

import static io.github.toxicity188.itemel.definition.ItemDefinition.*;

/**
 * Paper engine. Compile and render on the owning server thread.
 * @since 1.0.0
 */
public final class PaperItemel implements Itemel<Player, ItemStack> {
    private static final String MINECRAFT = "minecraft";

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
        return builder(ItemelGaml.builder().create(), lexel);
    }

    /**
     * Retains both host engines. Use {@link ItemelGaml#builder()} for the standard text bindings.
     *
     * @param gaml binder configured for Lexel definitions and extension payloads
     * @param lexel configured text engine
     * @return a fresh mutable builder
     * @since 1.1.0
     */
    public static ItemelBuilder<Player, ItemStack> builder(Gaml gaml, Lexel<Player> lexel) {
        return new Builder(gaml, lexel);
    }

    /**
     * {@inheritDoc}
     * @since 1.1.0
     */
    @Override
    public Gaml gaml() {
        return settings.gaml;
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
            return new PaperCompiler(this, settings.codecs).compile(base(fields), fields);
        } catch (ItemParseException failure) {
            throw failure;
        } catch (RuntimeException failure) {
            throw new ItemParseException("item: " + failure.getMessage(), failure);
        }
    }

    private record SourceId(@SerializedName(ID) String id) {
        static String read(YamlMapping payload, Gaml gaml) {
            if (payload.size() != 1) throw new IllegalArgumentException("Expected only source.id");
            Objects.requireNonNull(payload.get(ID), "source.id").asScalar().asString();
            var id = Objects.requireNonNull(gaml.fromYamlTree(payload, SourceId.class)).id();
            if (id.isBlank()) throw new IllegalArgumentException("source.id is empty");
            return id;
        }
    }

    private PaperPlan.Base base(YamlMapping fields) {
        String id;
        if (fields.contains(SOURCE)) {
            var source = Objects.requireNonNull(fields.remove(SOURCE)).asMapping();
            var type = Objects.requireNonNull(source.remove(TYPE), "source.type").asScalar().asString();
            if (!type.equals(MINECRAFT)) {
                var provider = Objects.requireNonNull(settings.sources.get(type), "Unknown source: " + type);
                var path = SOURCE + "." + type;
                var context = new ItemCompileContext<Player, ItemStack>(gaml(), lexel(), type, path);
                ItemTemplate<Player, ItemStack> template;
                try {
                    template = Objects.requireNonNull(provider.compile(source, context), "Null source template");
                } catch (UnsupportedItemFeatureException unsupported) {
                    throw unsupported;
                } catch (RuntimeException failure) {
                    throw new ItemParseException(path + ": " + failure.getMessage(), failure);
                }
                return new PaperPlan.Dynamic((player, values) -> {
                    try {
                        return valid(template.build(player, values)).clone();
                    } catch (RuntimeException failure) {
                        throw new ItemRenderException(path + ": " + failure.getMessage(), failure);
                    }
                });
            }
            id = SourceId.read(source, gaml());
        } else {
            id = Objects.requireNonNull(fields.remove(MATERIAL), MATERIAL).asScalar().asString();
        }
        var material = Registry.MATERIAL.get(key(id));
        if (material == null || !material.isItem() || material.isAir()) throw new IllegalArgumentException("material: " + id);
        return new PaperPlan.Prototype(ItemStack.of(material));
    }

    static NamespacedKey key(String value) {
        if (!value.matches("(?:[a-z0-9._-]+:)?[a-z0-9/._-]+")) {
            throw new IllegalArgumentException("Invalid key: " + value);
        }
        return Objects.requireNonNull(NamespacedKey.fromString(value), "Invalid key: " + value);
    }

    static ItemStack valid(@Nullable ItemStack item) {
        if (item == null || item.isEmpty()) throw new IllegalArgumentException("Expected nonempty item");
        return item;
    }

    /**
     * {@inheritDoc}
     * @since 1.0.0
     */
    @Override
    public ItemSnapshot snapshot(ItemStack item) {
        return ItemSnapshot.snbt(Bukkit.getMinecraftVersion(), NBT.itemStackToNBT(valid(item)).toString());
    }

    /**
     * {@inheritDoc}
     * @since 1.0.0
     */
    @Override
    public ItemStack restore(ItemSnapshot snapshot) {
        if (!Bukkit.getMinecraftVersion().equals(snapshot.minecraftVersion())) {
            throw new IllegalArgumentException("Snapshot version mismatch");
        }
        var data = NBT.parseNBT(snapshot.data());
        var item = valid(NBT.itemStackFromNBT(data));
        if (!NBT.itemStackToNBT(item).equals(data)) throw new IllegalArgumentException("Snapshot did not round-trip");
        return item;
    }

    private static final class Builder implements ItemelBuilder<Player, ItemStack> {
        final Gaml gaml;
        final Lexel<Player> lexel;
        final Map<String, ItemDefinition> items = new LinkedHashMap<>();
        final Map<String, ItemTemplate<Player, ItemStack>> callbacks = new HashMap<>();
        final Map<String, ItemSourceProvider<Player, ItemStack>> sources = new HashMap<>();
        final Map<String, PaperCodecs.Registration> codecs;

        Builder(Gaml gaml, Lexel<Player> lexel) {
            this.gaml = Objects.requireNonNull(gaml);
            this.lexel = Objects.requireNonNull(lexel);
            codecs = PaperCodecs.defaults();
        }

        Builder(Builder original) {
            gaml = original.gaml;
            lexel = original.lexel;
            items.putAll(original.items);
            callbacks.putAll(original.callbacks);
            sources.putAll(original.sources);
            codecs = new HashMap<>(original.codecs);
        }

        @Override
        public Gaml gaml() {
            return gaml;
        }

        private <T, U> Builder register(
            Map<String, T> target,
            Map<String, ? extends U> entries,
            Function<String, String> normalize,
            Function<U, T> adapt
        ) {
            var pending = new LinkedHashMap<String, T>();
            entries.forEach((key, value) -> {
                if (key.isBlank()) throw new IllegalArgumentException("Empty registration key");
                var id = normalize.apply(key);
                if (target.containsKey(id) || pending.containsKey(id)) throw duplicate(id);
                pending.put(id, adapt.apply(Objects.requireNonNull(value)));
            });
            target.putAll(pending);
            return this;
        }

        private static IllegalArgumentException duplicate(String key) {
            return new IllegalArgumentException("Duplicate registration: " + key);
        }

        private String itemKey(String key) {
            if (items.containsKey(key) || callbacks.containsKey(key)) throw duplicate(key);
            return key;
        }

        @Override
        public Builder put(String key, ItemDefinition value) {
            return putAll(Map.of(key, value));
        }

        @Override
        public Builder put(String key, ItemTemplate<Player, ItemStack> value) {
            return templates(Map.of(key, value));
        }

        @Override
        public Builder putAll(Map<String, ItemDefinition> definitions) {
            return register(items, definitions, this::itemKey, Function.identity());
        }

        @Override
        public Builder templates(Map<String, ? extends ItemTemplate<Player, ItemStack>> entries) {
            return register(callbacks, entries, this::itemKey, Function.identity());
        }

        @Override
        public Builder remove(String key) {
            items.remove(key);
            callbacks.remove(key);
            return this;
        }

        private static String sourceKey(String key) {
            if (key.equals(MINECRAFT)) throw duplicate(key);
            return key;
        }

        @Override
        public Builder source(String key, ItemSource<Player, ItemStack> value) {
            return sources(Map.of(key, value));
        }

        @Override
        public Builder sources(Map<String, ? extends ItemSource<Player, ItemStack>> entries) {
            return register(sources, entries, Builder::sourceKey, resolver -> (payload, context) -> {
                var id = SourceId.read(payload.asMapping(), context.gaml());
                return (player, values) -> resolver.resolve(id, player, values);
            });
        }

        @Override
        public Builder sourceProvider(String key, ItemSourceProvider<Player, ItemStack> provider) {
            return sourceProviders(Map.of(key, provider));
        }

        @Override
        public Builder sourceProviders(Map<String, ? extends ItemSourceProvider<Player, ItemStack>> entries) {
            return register(sources, entries, Builder::sourceKey, Function.identity());
        }

        @Override
        public Builder component(String key, ItemComponentCodec<Player, ItemStack> value) {
            return components(Map.of(key, value));
        }

        @Override
        public Builder components(Map<String, ? extends ItemComponentCodec<Player, ItemStack>> entries) {
            return register(codecs, entries, Builder::componentKey, codec -> PaperCodecs.external(
                (value, context) -> codec.compile(value, context.lexel(), context.path())
            ));
        }

        @Override
        public Builder component(String key, ItemComponentCodec.Contextual<Player, ItemStack> codec) {
            return componentCodecs(Map.of(key, codec));
        }

        @Override
        public Builder componentCodecs(Map<String, ? extends ItemComponentCodec.Contextual<Player, ItemStack>> entries) {
            return register(codecs, entries, Builder::componentKey, PaperCodecs::external);
        }

        private static String componentKey(String key) {
            return PaperItemel.key(key).toString();
        }

        @Override
        public PaperItemel create() {
            return new PaperItemel(this);
        }
    }
}
