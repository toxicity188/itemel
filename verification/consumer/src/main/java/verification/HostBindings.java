/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package verification;

import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.gaml.tree.YamlScalar;
import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.itemel.ItemelBuilder;
import io.github.toxicity188.itemel.definition.ItemComponent;
import io.github.toxicity188.itemel.definition.ItemDefinition;
import io.github.toxicity188.itemel.gaml.ItemelGaml;
import io.github.toxicity188.itemel.paper.PaperItemel;
import io.github.toxicity188.itemel.provider.ItemComponentCodec;
import io.github.toxicity188.itemel.provider.ItemSource;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.config.ComponentDefinition;
import io.github.toxicity188.lexel.config.LocalizedDefinition;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static java.util.Objects.requireNonNull;

final class HostBindings {
    private record Quantity(int amount) {}

    private record Payload<T>(List<T> values) {}

    static void verify(Lexel<Player> lexel, Player player, ItemStack borrowed) {
        var reads = new AtomicInteger();
        var renders = new AtomicInteger();
        var texts = new AtomicInteger();
        var gaml = ItemelGaml.builder()
            .failOnUnknownProperties()
            .registerSerializer(Quantity.class, (value, type, context) -> new YamlScalar(requireNonNull(value).amount() - 1))
            .registerDeserializer(Quantity.class, (node, type, context) -> {
                reads.incrementAndGet();
                return new Quantity(node.asScalar().asInt() + 1);
            })
            .registerDeserializer(ComponentDefinition.class, (node, type, context) -> {
                texts.incrementAndGet();
                return new ComponentDefinition("Host " + node.asScalar().asString());
            })
            .create();
        var payload = new TypeToken<Payload<Quantity>>() {};
        var builder = PaperItemel.builder(gaml, lexel)
            .sourceProvider("example", payload, (value, context) -> {
                if (context.gaml() != gaml || context.lexel() != lexel || !context.path().equals("source.example")
                    || !context.providerId().equals("example") || value.values().getFirst().amount() != 5) {
                    throw new AssertionError("Generic source binding");
                }
                return (recipient, values) -> {
                    renders.incrementAndGet();
                    return borrowed;
                };
            })
            .component("fixture:amount", payload, (value, context) -> {
                if (context.gaml() != gaml || context.lexel() != lexel || !context.path().equals("components.fixture:amount")) {
                    throw new AssertionError("Component context");
                }
                return (recipient, values, item) -> item.setAmount(value.values().getFirst().amount());
            })
            .sourceProvider("simple", PayloadId.class, value -> (recipient, values) -> borrowed)
            .component("fixture:simple", Quantity.class, value -> (recipient, values, item) -> item.setAmount(value.amount()));
        var declaration = requireNonNull(gaml.fromYaml("""
            source: {type: example, values: [4]}
            name: Name
            item-name: Item
            lore: [Line]
            components:
              fixture:amount: {values: [2]}
            """, ItemDefinition.class));
        var engine = builder.put("test", declaration).create();
        var copy = engine.newBuilder();
        var rebuilt = copy.create();
        if (builder.gaml() != gaml || engine.gaml() != gaml || copy.gaml() != gaml || rebuilt.gaml() != gaml
            || engine.lexel() != lexel || rebuilt.lexel() != lexel) {
            throw new AssertionError("Host identity");
        }
        if (reads.get() != 4 || texts.get() != 6 || renders.get() != 0) throw new AssertionError("Recompilation");
        var template = requireNonNull(rebuilt.registry().get("test"));
        var before = borrowed.clone();
        template.build(player).setAmount(9);
        var result = template.build(player);
        if (result.getAmount() != 3 || !before.equals(borrowed) || reads.get() != 4 || texts.get() != 6 || renders.get() != 2
            || !lexel.parse("Host Name").build(player).equals(result.getItemMeta().customName())
            || !lexel.parse("Host Item").build(player).equals(result.getItemMeta().itemName())
            || !List.of(lexel.parse("Host Line").build(player)).equals(result.lore())) {
            throw new AssertionError("Host text, compile timing or borrowed stack");
        }

        var typed = engine.itemBuilder()
            .source("example", new Payload<>(List.of(new Quantity(5))), payload)
            .component("fixture:amount", new Payload<>(List.of(new Quantity(7))), payload)
            .build();
        if (typed.build(player).getAmount() != 7) throw new AssertionError("Generic serialization");
        var simple = engine.itemBuilder()
            .source("simple", new PayloadId("one"), PayloadId.class)
            .component("fixture:simple", new Quantity(6), Quantity.class)
            .build();
        if (simple.build(player).getAmount() != 6) throw new AssertionError("Class binding");

        var token = new TypeToken<ItemTemplate<Player, ItemStack>>() {};
        var custom = gaml.newBuilder().registerDeserializer(ItemDefinition.class, (node, type, context) -> {
            if (!context.path().contains("items")) throw new AssertionError("Missing nested path");
            return engine.itemBuilder().material(node.asScalar().asString()).amount(8).definition();
        });
        var binding = ItemelGaml.registerTemplates(custom, engine, token).create();
        var nested = requireNonNull(binding.fromYaml("items: {reward: ['minecraft:stone']}", Probe.Nested.class));
        if (nested.items().get("reward").getFirst().build(player).getAmount() != 8) {
            throw new AssertionError("Host ItemDefinition adapter bypassed");
        }
        registrations(copy, borrowed, player);
    }

    private record PayloadId(String id) {}

    private static void registrations(ItemelBuilder<Player, ItemStack> builder, ItemStack borrowed, Player player) {
        ItemSource<Player, ItemStack> resolver = (id, recipient, values) -> borrowed;
        ItemTemplate<Player, ItemStack> callback = (recipient, values) -> borrowed;
        ItemComponentCodec<Player, ItemStack> codec = (node, lexel, path) -> (recipient, values, item) -> {};
        reject(() -> builder.sources(Map.of("valid", resolver, "example", resolver)));
        reject(() -> builder.components(Map.of("extra", codec, "minecraft:extra", codec)));
        reject(() -> builder.templates(Map.of("extra", callback, "test", callback)));
        for (var component : ItemComponent.values()) {
            reject(() -> builder.component(component.id(), codec));
        }
        reject(() -> builder.component("damage", codec));
        reject(() -> builder.source("minecraft", resolver));
        reject(() -> builder.sourceProvider(" ", (node, context) -> callback));
        var engine = builder.sources(Map.of("valid", resolver))
            .components(Map.of("extra", codec))
            .templates(Map.of("extra", callback))
            .sourceProviders(Map.of("another", (node, context) -> callback))
            .componentCodecs(Map.of("fixture:other", (node, context) -> (recipient, values, item) -> {}))
            .create();
        if (requireNonNull(engine.registry().get("extra")).build(player) == borrowed) {
            throw new AssertionError("Callback result shared");
        }
    }

    private static void reject(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Registration accepted");
        } catch (IllegalArgumentException expected) {
            // The builder must remain usable after a rejected batch.
        }
    }

    static void localized(Itemel<Player, ItemStack> engine, Player player, ItemStack expected) {
        var line = new ComponentDefinition("Default", Map.of("ko_kr", new LocalizedDefinition("<italic>Local")));
        var item = engine.itemBuilder()
            .material("minecraft:stone")
            .name(line)
            .itemName(line)
            .lore(List.of(line))
            .build()
            .build(player);
        if (!item.equals(expected)) throw new AssertionError("Localized builder differs from YAML");
    }
}
