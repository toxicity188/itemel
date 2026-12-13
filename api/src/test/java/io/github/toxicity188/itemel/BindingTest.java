/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.itemel;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.gaml.tree.YamlScalar;
import io.github.toxicity188.itemel.definition.ItemComponent;
import io.github.toxicity188.itemel.definition.ItemDefinition;
import io.github.toxicity188.itemel.exception.ItemParseException;
import io.github.toxicity188.itemel.gaml.ItemelGaml;
import io.github.toxicity188.itemel.provider.ItemCompileContext;
import io.github.toxicity188.itemel.snapshot.ItemSnapshot;
import io.github.toxicity188.lexel.Lexel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.*;

class BindingTest {
    @Test
    void compileContextBindsGenericPayloadsAndReportsNullAdapterResults() {
        record Payload(String name) {}

        var gaml = ItemelGaml.builder()
            .registerDeserializer(Payload.class, (node, type, context) ->
                node.isScalar() ? new Payload(node.asScalar().asString()) : null)
            .create();
        var context = new ItemCompileContext<String, String>(
            gaml,
            Lexel.<String>builder().create(),
            "example:custom",
            "components.example:custom"
        );
        var values = context.bind(gaml.parse("[first, second]").root(), new TypeToken<List<Payload>>() {});
        assertEquals(List.of(new Payload("first"), new Payload("second")), values);
        var error = assertThrows(ItemParseException.class, () -> context.bind(new YamlMapping(), Payload.class));
        assertTrue(error.getMessage().contains(context.path()));
        assertNotNull(error.getCause());
    }

    @Test
    void serializesAbsentDeclarationsAndSnapshotsAsYamlNull() {
        var builder = ItemelGaml.registerDefinitions(new GamlBuilder());
        var gaml = ItemelGaml.registerSnapshots(builder).create();
        assertTrue(gaml.toYamlTree(null, ItemDefinition.class).isNull());
        assertTrue(gaml.toYamlTree(null, ItemSnapshot.class).isNull());
    }

    @Test
    void detachedDefinitionRoundTrip() {
        var gaml = ItemelGaml.registerDefinitions(new GamlBuilder()).create();
        var yaml = "material: minecraft:stone\nlore: []\nglint: false\nname: {value: Stone, lang: {ko_kr: {value: Stone}}}\n";
        var definition = requireNonNull(gaml.fromYaml(yaml, ItemDefinition.class));
        definition.fields().remove("material");
        var result = requireNonNull(gaml.fromYaml(gaml.toYaml(definition), ItemDefinition.class)).fields();
        assertEquals("minecraft:stone", requireNonNull(result.get("material")).asScalar().asString());
        assertFalse(requireNonNull(result.get("glint")).asScalar().asBoolean());
        assertEquals(0, requireNonNull(result.get("lore")).asSequence().size());
        assertTrue(requireNonNull(result.get("name")).asMapping().contains("lang"));
    }

    @Test
    void snapshotRoundTrip() {
        var gaml = ItemelGaml.registerSnapshots(new GamlBuilder()).create();
        var snapshot = ItemSnapshot.snbt("26.4", "{count:1}");
        assertEquals(ItemSnapshot.SNBT, snapshot.format());
        assertEquals(new ItemSnapshot("snbt", "26.4", "{count:1}"), snapshot);
        assertEquals("snbt", requireNonNull(gaml.toYamlTree(snapshot).asMapping().get("format")).asScalar().asString());
        assertEquals(snapshot, gaml.fromYaml(gaml.toYaml(snapshot), ItemSnapshot.class));
    }

    @Test
    void aliasesSelectCanonicalComponents() {
        assertEquals("minecraft:custom_name", requireNonNull(ItemComponent.fromAlias("name")).id());
        assertEquals("minecraft:enchantment_glint_override", requireNonNull(ItemComponent.fromAlias("glint")).id());
        assertNull(ItemComponent.fromAlias("profile"));
        for (var component : ItemComponent.values()) {
            var alias = component.alias();
            if (alias != null) assertSame(component, ItemComponent.fromAlias(alias));
        }
    }

    @Test
    void reportsNullInsideDetachedPayload() {
        var tree = ItemelGaml.builder().create().parse("source: {type: custom, entries: [{value: null}]}");
        var error = assertThrows(ItemParseException.class, () -> new ItemDefinition(tree.root().asMapping()));
        assertTrue(error.getMessage().contains("source.entries[0].value"));
    }

    @Test
    void rejectsAmbiguousBase() {
        var map = new YamlMapping();
        map.put("source", new YamlMapping());
        map.put("material", new YamlScalar("minecraft:stone"));
        assertThrows(IllegalArgumentException.class, () -> new ItemDefinition(map));
    }

    @Test
    void copiesNestedSourceOnIngressAndEgress() {
        var nested = new YamlMapping();
        nested.put("example:custom", new YamlScalar(4));
        var input = new YamlMapping();
        input.put("material", new YamlScalar("minecraft:stone"));
        input.put("components", nested);
        var definition = new ItemDefinition(input);
        nested.remove("example:custom");
        requireNonNull(definition.fields().get("components")).asMapping().remove("example:custom");
        var copy = requireNonNull(definition.fields().get("components")).asMapping();
        assertEquals(4, requireNonNull(copy.get("example:custom")).asScalar().asInt());
    }

    @Test
    void rejectsUnknownAndNullFields() {
        var gaml = ItemelGaml.registerDefinitions(new GamlBuilder()).create();
        for (var suffix : java.util.List.of("amunt: 1", "components: {fixture:value: null}", "lore: [null]"))
            assertThrows(RuntimeException.class, () -> gaml.fromYaml("material: minecraft:stone\n" + suffix, ItemDefinition.class));
    }

    @Test
    void rejectsMalformedSnapshots() {
        var gaml = ItemelGaml.registerSnapshots(new GamlBuilder()).create();
        for (var yaml : List.of(
            "format: snbt\ndata: '{}'",
            "format: unknown\nminecraft-version: '26.4'\ndata: '{}'",
            "format: snbt\nminecraft-version: 26.4\ndata: '{}'",
            "format: snbt\nminecraft-version: '26.4'\ndata: ''",
            "format: snbt\nminecraft-version: '26.4'\ndata: '{}'\nextra: true",
            "format: snbt\nminecraft-version: '26.4'\nextra: '{}'"
        )) {
            assertThrows(RuntimeException.class, () -> gaml.fromYaml(yaml, ItemSnapshot.class));
        }
    }

    @Test
    void registryOwnsAnUnmodifiableSnapshot() {
        var original = new java.util.HashMap<String, ItemTemplate<String, String>>();
        original.put("reward", (player, context) -> player);
        var registry = new ItemRegistry<>(original);
        original.clear();
        assertEquals("recipient", requireNonNull(registry.get("reward")).build("recipient"));
        assertNull(registry.get("missing"));
        assertThrows(UnsupportedOperationException.class, registry.keys()::clear);
        assertThrows(UnsupportedOperationException.class, registry.entries()::clear);
    }

    @Test
    void compilesDefinitionsOnceAndCopiesCallbackResults() {
        var count = new java.util.concurrent.atomic.AtomicInteger();
        var definition = new ItemDefinition(YamlMapping.of(java.util.Map.of("material", new YamlScalar("stone"))));
        var borrowed = new StringBuilder("base");
        ItemTemplate<String, StringBuilder> callback = (player, context) -> borrowed;
        var registry = ItemRegistry.compile(java.util.Map.of("static", definition),
            java.util.Map.of("dynamic", callback), item -> {
                count.incrementAndGet();
                return (player, context) -> new StringBuilder(player);
            }, StringBuilder::new);
        assertEquals("first", requireNonNull(registry.get("static")).build("first").toString());
        assertEquals("second", requireNonNull(registry.get("static")).build("second").toString());
        requireNonNull(registry.get("dynamic")).build("first").append(" changed");
        assertEquals("base", requireNonNull(registry.get("dynamic")).build("second").toString());
        assertEquals("base", borrowed.toString());
        assertEquals(1, count.get());
        assertThrows(ItemParseException.class, () -> ItemRegistry.compile(java.util.Map.of("both", definition),
            java.util.Map.of("both", callback), item -> callback, StringBuilder::new));
    }
}
