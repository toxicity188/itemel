/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel;

import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.gaml.tree.YamlScalar;
import io.github.toxicity188.gaml.tree.YamlSequence;
import io.github.toxicity188.lexel.config.ComponentDefinition;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Mutable declaration builder. Each definition owns its YAML tree.
 *
 * @param <P> recipient type
 * @param <I> platform item type
 * @since 1.0.0
 */
public final class ItemBuilder<P, I> {
    private final Itemel<P, I> engine;
    private final YamlMapping fields = new YamlMapping();

    ItemBuilder(Itemel<P, I> engine) {
        this.engine = engine;
    }

    /**
     * Selects a registered source type. Combining this with material fails when taking the definition.
     *
     * @param type registered source type
     * @param id   source-specific identifier
     * @return this builder
     * @since 1.0.0
     */
    public ItemBuilder<P, I> source(String type, String id) {
        return field("source", YamlMapping.of(Map.of("type", new YamlScalar(type), "id", new YamlScalar(id))));
    }

    /**
     * Selects a provider and copies its mapping.
     *
     * @param type registered provider
     * @param payload source fields without the reserved {@code type} key
     * @return this builder
     * @throws ItemParseException if the payload includes the dispatch key
     * @since 1.1.0
     */
    public ItemBuilder<P, I> source(String type, YamlMapping payload) {
        if (payload.contains("type")) throw new ItemParseException("Duplicate source.type");
        var source = payload.deepCopy();
        source.put("type", new YamlScalar(type));
        fields.put("source", source);
        return this;
    }

    /**
     * Adds a typed component without borrowing the caller's tree.
     *
     * @param key   component identifier
     * @param value component configuration
     * @return this builder
     * @since 1.0.0
     */
    public ItemBuilder<P, I> component(String key, YamlElement value) {
        if (!fields.contains("components")) fields.put("components", new YamlMapping());
        var components = Objects.requireNonNull(fields.get("components")).asMapping();
        if (components.contains(key)) throw new ItemParseException("Duplicate component " + key);
        components.put(key, value.deepCopy());
        return this;
    }

    /**
     * Encodes a component immediately with the host serializer.
     *
     * @param key component ID
     * @param value payload to snapshot
     * @param type exact payload type
     * @param <T> payload type
     * @return this builder
     * @since 1.1.0
     */
    public <T> ItemBuilder<P, I> component(String key, T value, Class<T> type) {
        return component(key, engine.gaml().toYamlTree(value, type));
    }

    /**
     * Encodes a component immediately with the host serializer.
     *
     * @param key component ID
     * @param value payload to snapshot
     * @param type exact payload type
     * @param <T> payload type
     * @return this builder
     * @since 1.1.0
     */
    public <T> ItemBuilder<P, I> component(String key, T value, TypeToken<T> type) {
        return component(key, engine.gaml().toYamlTree(value, type));
    }

    /**
     * Resolves a numeric count from the supplied context on each render.
     *
     * @param key context entry name
     * @return this builder
     * @since 1.0.0
     */
    public ItemBuilder<P, I> amountFromContext(String key) {
        return field("amount", YamlMapping.of(Map.of("context", new YamlScalar(key))));
    }

    /**
     * Sets a declarative field, copying the supplied tree.
     *
     * @param key   schema field name
     * @param value field value
     * @return this builder
     * @since 1.0.0
     */
    public ItemBuilder<P, I> field(String key, YamlElement value) {
        fields.put(key, value.deepCopy());
        return this;
    }

    /**
     * Chooses the base material.
     *
     * @param value registered material ID
     * @return this builder
     * @since 1.0.0
     */
    public ItemBuilder<P, I> material(String value) {
        return field("material", new YamlScalar(value));
    }

    /**
     * Sets a literal stack count.
     *
     * @param value positive count within the effective maximum
     * @return this builder
     * @since 1.0.0
     */
    public ItemBuilder<P, I> amount(int value) {
        return field("amount", new YamlScalar(value));
    }

    /**
     * Sets the custom name.
     *
     * @param value Lexel source text
     * @return this builder
     * @since 1.0.0
     */
    public ItemBuilder<P, I> name(String value) {
        return field("name", new YamlScalar(value));
    }

    /**
     * Sets the localized custom name.
     *
     * @param value localized Lexel definition
     * @return this builder
     * @since 1.1.0
     */
    public ItemBuilder<P, I> name(ComponentDefinition value) {
        return field("name", engine.gaml().toYamlTree(value, ComponentDefinition.class));
    }

    /**
     * Sets the vanilla item name.
     *
     * @param value Lexel source text
     * @return this builder
     * @since 1.1.0
     */
    public ItemBuilder<P, I> itemName(String value) {
        return field("item-name", new YamlScalar(value));
    }

    /**
     * Sets the localized vanilla item name.
     *
     * @param value localized Lexel definition
     * @return this builder
     * @since 1.1.0
     */
    public ItemBuilder<P, I> itemName(ComponentDefinition value) {
        return field("item-name", engine.gaml().toYamlTree(value, ComponentDefinition.class));
    }

    /**
     * Sets the raw component patch.
     *
     * @param value trusted SNBT compound
     * @return this builder
     * @since 1.1.0
     */
    public ItemBuilder<P, I> componentsSnbt(String value) {
        return field("components-snbt", new YamlScalar(value));
    }

    /**
     * Sets the custom data merge.
     *
     * @param value trusted SNBT compound
     * @return this builder
     * @since 1.1.0
     */
    public ItemBuilder<P, I> customDataSnbt(String value) {
        return field("custom-data-snbt", new YamlScalar(value));
    }

    /**
     * Sets the enchantment glint override.
     *
     * @param value whether to display glint
     * @return this builder
     * @since 1.0.0
     */
    public ItemBuilder<P, I> glint(boolean value) {
        return field("glint", new YamlScalar(value));
    }

    /**
     * Sets unbreakability.
     *
     * @param value whether the item is unbreakable
     * @return this builder
     * @since 1.0.0
     */
    public ItemBuilder<P, I> unbreakable(boolean value) {
        return field("unbreakable", new YamlScalar(value));
    }

    /**
     * Replaces lore with the given Lexel lines.
     *
     * @param lines source lines, empty to clear lore
     * @return this builder
     * @since 1.0.0
     */
    public ItemBuilder<P, I> lore(String... lines) {
        var lore = new YamlSequence();
        for (String line : lines) lore.add(new YamlScalar(line));
        return field("lore", lore);
    }

    /**
     * Encodes localized lore with the host serializer.
     *
     * @param lines ordered definitions, empty to clear lore
     * @return this builder
     * @since 1.1.0
     */
    public ItemBuilder<P, I> lore(List<ComponentDefinition> lines) {
        var lore = new YamlSequence();
        for (var line : lines) lore.add(engine.gaml().toYamlTree(line, ComponentDefinition.class));
        return field("lore", lore);
    }

    /**
     * Takes a detached snapshot of the declaration.
     *
     * @return serializable definition
     * @since 1.0.0
     */
    public ItemDefinition definition() {
        return new ItemDefinition(fields);
    }

    /**
     * Compiles the current declaration with this builder's engine.
     *
     * @return reusable template
     * @throws ItemParseException if the declaration is invalid
     * @since 1.0.0
     */
    public ItemTemplate<P, I> build() {
        return engine.parse(definition());
    }
}
