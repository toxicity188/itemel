/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

package verification;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.gaml.tree.YamlScalar;
import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.itemel.definition.ItemDefinition;
import io.github.toxicity188.itemel.exception.ItemParseException;
import io.github.toxicity188.itemel.exception.ItemRenderException;
import io.github.toxicity188.itemel.exception.UnsupportedItemFeatureException;
import io.github.toxicity188.itemel.gaml.ItemelGaml;
import io.github.toxicity188.itemel.paper.PaperItemel;
import io.github.toxicity188.itemel.paper.PaperItemelGaml;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Proxy;

/**
 * Invoke run on a server thread from an external verification host.
 * @since 1.0.0
 */
public final class Probe {
    public static void schedule(Class<?> hostClass) throws InterruptedException {
        var plugin = JavaPlugin.getProvidingPlugin(hostClass);
        while (!plugin.isEnabled()) Thread.sleep(250);
        Bukkit.getScheduler().runTask(plugin, () -> {
            try {
                run();
                System.out.println("ITEMEL FIXTURE PASS");
            } catch (Throwable failure) {
                failure.printStackTrace();
                System.out.println("ITEMEL FIXTURE FAIL");
            } finally {
                Bukkit.shutdown();
            }
        });
    }

    private static Player recipient() {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class[]{Player.class},
            (proxy, method, arguments) -> {
                throw new AssertionError(method);
            });
    }

    public static void run() {
        var player = recipient();
        var english = recipient();
        var lexel = Lexel.<Player>builder().localeProvider(p -> p == player ? java.util.Locale.KOREA : java.util.Locale.US)
            .dictionary(d -> d.put("reward", "Reward")).registerQuery("points", (p, c) -> 3.0F).create();
        var engine = PaperItemel.builder(lexel).create();
        var gaml = ItemelGaml.registerDefinitions(new GamlBuilder()).create();
        var context = Context.builder().put("count", 2).build();
        verifyOrder(engine, player, context);
        var declaration = gaml.fromYaml("""
            material: minecraft:stone
            amount: {context: count}
            name: '<gold>Stone'
            lore: []
            glint: false
            custom-data-snbt: '{nested:{values:[I;1,2]}}'
            """, ItemDefinition.class);
        var template = engine.parse(declaration);
        var first = template.build(player, context);
        first.setAmount(7);
        var next = template.build(player, context);
        if (next.getAmount() != 2 || next == first) throw new AssertionError("render ownership");
        var snapshot = engine.snapshot(next);
        if (!snapshot.data().contains("[I;1,2]") || !next.equals(engine.restore(snapshot)))
            throw new AssertionError("NBT and meta snapshot: " + snapshot);
        var staticTemplate = engine.itemBuilder().material("minecraft:stone").amount(2).build();
        var built = staticTemplate.build(player);
        if (built.getAmount() != next.getAmount() || built.getType() != next.getType())
            throw new AssertionError("material and amount");
        built.setAmount(9);
        if (staticTemplate.build(english).getAmount() != 2) throw new AssertionError("static prototype shared");
        var equivalent = engine.itemBuilder().material("minecraft:stone").amountFromContext("count")
            .name("<gold>Stone").lore().glint(false)
            .customDataSnbt("{nested:{values:[I;1,2]}}")
            .build().build(player, context);
        if (!next.equals(equivalent)) throw new AssertionError("builder and YAML differ");

        var localized = engine.parse(gaml.fromYaml("""
            material: minecraft:stone
            name: {value: Default, lang: {ko_kr: {value: '<italic>Local'}}}
            lore: [{value: Default, lang: {ko_kr: {value: '<italic>Local'}}}]
            item-name: {value: Default, lang: {ko_kr: {value: '<italic>Local'}}}
            """, ItemDefinition.class));
        var expected = lexel.parse("<italic>Local").build(player);
        var korean = localized.build(player);
        HostBindings.localized(engine, player, korean);
        HostBindings.verify(lexel, player, next);
        var fallback = localized.build(english);
        if (!expected.equals(korean.getItemMeta().customName()) || !expected.equals(korean.getItemMeta().itemName())
            || !java.util.List.of(expected).equals(korean.lore())
            || !lexel.parse("Default").build(english).equals(fallback.getItemMeta().customName()))
            throw new AssertionError("localized style");
        var styled = engine.itemBuilder().material("minecraft:stone")
            .name("[dict:reward] [context:literal]").lore("[molang:q.points]").build();
        var unsafe = Context.builder().put("literal", "<red>text").build();
        var rendered = styled.build(player, unsafe);
        if (!rendered.getItemMeta().customName().equals(lexel.parse("[dict:reward] [context:literal]").build(player, unsafe))
            || !rendered.lore().equals(java.util.List.of(lexel.parse("[molang:q.points]").build(player, unsafe))))
            throw new AssertionError("Lexel delegation");

        for (Object bad : new Object[]{0, -1, 65, 1.5, "2", Double.NaN, Long.MAX_VALUE}) {
            try {
                template.build(player, Context.builder().put("count", bad).build());
                throw new AssertionError("Accepted amount " + bad);
            } catch (ItemRenderException expectedFailure) {
            }
        }
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        var builder = engine.newBuilder().source("fixture", (id, p, c) -> {
            calls.incrementAndGet();
            return next;
        }).component("fixture:set", (node, shared, path) -> {
            if (shared != lexel) throw new AssertionError("Lexel identity");
            int value = node.asScalar().asInt();
            return (p, c, i) -> i.setAmount(value);
        });
        var dynamic = gaml.fromYaml("""
            source: {type: fixture, id: stone}
            components: {fixture:set: 3}
            """, ItemDefinition.class);
        var registered = builder.put("test", dynamic).create();
        builder.remove("test");
        if (calls.get() != 0 || !registered.registry().contains("test")) throw new AssertionError("registration");
        var result = registered.newBuilder().create().registry().get("test").build(player);
        if (calls.get() != 1 || next.getAmount() != 2 || result.getAmount() != 3) throw new AssertionError("borrowed source");

        var pick = engine.parse(gaml.fromYaml("""
            material: minecraft:diamond_pickaxe
            components-snbt: '{"minecraft:max_damage":8192,"minecraft:damage":4}'
            custom-data-snbt: '{bytes:[B;1b,2b]}'
            remove-components: [minecraft:tool]
            name: Pick
            """, ItemDefinition.class)).build(player);
        var saved = engine.snapshot(pick);
        var patched = engine.itemBuilder()
            .material("minecraft:diamond_pickaxe")
            .componentsSnbt("{\"minecraft:max_damage\":8192}")
            .build()
            .build(player);
        if (!engine.snapshot(patched).data().contains("8192")) throw new AssertionError("Builder SNBT");
        if (!saved.data().contains("!minecraft:tool") || !saved.data().contains("8192") || !pick.equals(engine.restore(saved)))
            throw new AssertionError("raw patch and removal: " + saved);
        var reset = engine.newBuilder().source("fixture", (id, p, c) -> pick).create().parse(gaml.fromYaml("""
            source: {type: fixture, id: pick}
            reset-components: [minecraft:tool]
            """, ItemDefinition.class)).build(player);
        if (engine.snapshot(reset).data().contains("!minecraft:tool")) throw new AssertionError("reset");

        var model = engine.parse(gaml.fromYaml("""
            material: minecraft:stone
            item-model: fixture:stone
            custom-model-data: {floats: [1.5], flags: [false], strings: [test], colors: ['#123456']}
            """, ItemDefinition.class)).build(player);
        if (!model.getItemMeta().getCustomModelDataComponent().getStrings().equals(java.util.List.of("test")))
            throw new AssertionError("model data");
        var partial = engine.parse(gaml.fromYaml("""
            material: minecraft:stone
            custom-model-data: {strings: [test]}
            """, ItemDefinition.class)).build(player);
        var data = partial.getItemMeta().getCustomModelDataComponent();
        if (!data.getFloats().isEmpty() || !data.getFlags().isEmpty() || !data.getColors().isEmpty()
            || !data.getStrings().equals(java.util.List.of("test"))) {
            throw new AssertionError("Omitted model lists");
        }
        var concrete = PaperItemelGaml.registerItems(new GamlBuilder(), engine).create();
        var serialized = concrete.toYaml(pick, ItemStack.class);
        if (!pick.equals(concrete.fromYaml(serialized, ItemStack.class))) throw new AssertionError("stack YAML");

        for (String fields : new String[]{
            "name: Pick\namount: 2",
            "amount: {context: count, extra: 1}",
            "damage: {context: 4}",
            "max-damage: 5\ndamage: 6",
            "components: {unknown: 1}",
            "components: {damage: 1, minecraft:damage: 2}",
            "components: {tooltip_display: false}\nhide-tooltip: true",
            "components: {food: {nutrition: 1.5, saturation: 1}}",
            "components: {food: {nutrition: 1, saturation: 1, typo: true}}",
            "components: {consumable: {seconds: -1}}",
            "components: {profile: {texture: 'e30='}}",
            "components: {profile: {name: 'invalid name'}}",
            "custom-model-data: {flags: ['false']}",
            "custom-model-data: {floats: ['1.5']}",
            "custom-model-data: {strings: [true]}",
            "glint: false\ncomponents: {enchantment_glint_override: true}",
            "components-snbt: '{\"minecraft:damage\":\"not an integer\"}'",
            "components-snbt: '{\"minecraft:unknown_fixture_key\":1}'",
            "damage: 1\nreset-components: [damage]",
            "components-snbt: '{\"minecraft:custom_data\":{}}'\ncustom-data-snbt: '{}'",
            "remove-components: [damage]\nreset-components: [minecraft:damage]"}) {
            try {
                engine.parse(gaml.fromYaml("material: minecraft:diamond_pickaxe\n" + fields, ItemDefinition.class));
                throw new AssertionError("Invalid declaration accepted: " + fields);
            } catch (ItemParseException expectedFailure) {
            }
        }
        var sword = engine.parse(gaml.fromYaml("""
            material: minecraft:diamond_sword
            item-name: Sword
            unbreakable: true
            hide-tooltip: true
            max-damage: 1234
            damage: {context: count}
            enchantments: {minecraft:sharpness: 5}
            """, ItemDefinition.class)).build(player, context);
        if (!sword.getItemMeta().isUnbreakable() || !sword.getItemMeta().isHideTooltip()
            || ((org.bukkit.inventory.meta.Damageable) sword.getItemMeta()).getDamage() != 2)
            throw new AssertionError("typed sword modifiers");
        if (Bukkit.getMinecraftVersion().equals("26.4")) {
            for (String patch : new String[]{
                "\"minecraft:dyed_color\":16711680",
                "\"minecraft:potion_contents\":{potion:\"minecraft:healing\"}",
                "\"minecraft:food\":{nutrition:2,saturation:0.5f}",
                "\"minecraft:consumable\":{}",
                "\"minecraft:equippable\":{slot:\"head\"}",
                "\"minecraft:attribute_modifiers\":[{type:\"minecraft:attack_damage\",id:\"fixture:bonus\",amount:1.0d,operation:\"add_value\"}]"
            }) {
                var rawItem = engine.parse(gaml.fromYaml("material: minecraft:stone\ncomponents-snbt: '{" + patch + "}'", ItemDefinition.class)).build(player);
                if (!engine.restore(engine.snapshot(rawItem)).equals(rawItem)) throw new AssertionError(patch);
            }
        }
        var advanced = engine.parse(gaml.fromYaml("""
            material: minecraft:player_head
            components:
              profile: {uuid: '00000000-0000-0000-0000-000000000001', name: Fixture, texture: 'e30='}
              dyed_color: '#123456'
              potion_contents: {potion: 'minecraft:healing'}
              food: {nutrition: 2, saturation: 0.5, can-always-eat: true}
              consumable: {seconds: 1.5, particles: false}
              equippable: {slot: head}
              attribute_modifiers:
                - {type: 'minecraft:attack_damage', id: 'fixture:bonus', amount: 2.5, operation: add_value, slot: mainhand}
            """, ItemDefinition.class)).build(player);
        var advancedData = engine.snapshot(advanced);
        if (!advancedData.data().contains("e30=")) throw new AssertionError("Missing texture: " + advancedData);
        var restoredAdvanced = engine.restore(advancedData);
        if (!engine.snapshot(restoredAdvanced).equals(advancedData)) throw new AssertionError("advanced data: " + advancedData);
        var bundle = engine.parse(gaml.fromYaml("""
            material: minecraft:bundle
            components-snbt: '{"minecraft:bundle_contents":[{id:"minecraft:stone",count:2}]}'
            """, ItemDefinition.class)).build(player);
        if (!bundle.equals(engine.restore(engine.snapshot(bundle)))) throw new AssertionError("nested item");
        var tooltip = gaml.fromYaml("""
            material: minecraft:stone
            components:
              tooltip_display: {hidden-components: [minecraft:enchantments]}
            """, ItemDefinition.class);
        if (Bukkit.getMinecraftVersion().equals("1.21.4")) {
            try {
                engine.parse(tooltip);
                throw new AssertionError("Expected unsupported tooltip");
            } catch (UnsupportedItemFeatureException expectedFailure) {
            }
        } else if (!engine.snapshot(engine.parse(tooltip).build(player)).data().contains("hidden_components"))
            throw new AssertionError("tooltip display");

        var token = new io.github.toxicity188.gaml.reflect.TypeToken<ItemTemplate<Player, ItemStack>>() {
        };
        var binding = ItemelGaml.registerTemplates(new GamlBuilder(), engine, token).create();
        try {
            binding.toYaml(template, token);
            throw new AssertionError("Executable template was serialized");
        } catch (RuntimeException expectedFailure) {
            // gaml may wrap the adapter's unsupported-operation diagnostic.
        }
        var nested = binding.fromYaml("items: {test: [{material: 'minecraft:stone'}]}", Nested.class);
        if (!nested.items().get("test").getFirst().build(player).getType().equals(built.getType()))
            throw new AssertionError("nested generic binding");
    }

    private static void verifyOrder(Itemel<Player, ItemStack> engine, Player player, Context values) {
        var calls = new StringBuilder();
        var extended = engine.newBuilder()
            .component("test:z", (node, context) -> (recipient, data, item) -> {
                calls.append('z');
                item.setAmount(3);
            })
            .component("test:a", (node, context) -> (recipient, data, item) -> {
                if (item.getItemMeta().customName() == null || item.getAmount() != 1 || item.getMaxStackSize() != 8) {
                    throw new AssertionError("Expected native data and text before callbacks, amount after callbacks");
                }
                calls.append('a');
            })
            .create();
        var template = extended.itemBuilder()
            .material("stone")
            .component("test:z", new YamlScalar(true))
            .component("test:a", new YamlScalar(true))
            .maxStackSize(8)
            .amount(4)
            .name("Order")
            .build();
        if (!calls.isEmpty()) throw new AssertionError("Callback ran while compiling");
        if (template.build(player).getAmount() != 4 || template.build(player).getAmount() != 4
            || !calls.toString().equals("azaz")) {
            throw new AssertionError("Callback order or count");
        }
        var dynamic = engine.itemBuilder()
            .material("diamond_pickaxe")
            .damageFromContext("count")
            .maxDamage(5000)
            .hideTooltip(true)
            .itemModel("fixture:pick")
            .build();
        var fixed = engine.itemBuilder()
            .material("diamond_pickaxe")
            .maxDamage(5000)
            .damage(2)
            .hideTooltip(true)
            .itemModel("fixture:pick")
            .build();
        if (!fixed.build(player).equals(dynamic.build(player, values))) {
            throw new AssertionError("Literal and context damage differ");
        }
    }

    public record Nested(java.util.Map<String, java.util.List<ItemTemplate<Player, ItemStack>>> items) {
    }
}
