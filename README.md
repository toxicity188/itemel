# Itemel

Itemel compiles Java and YAML item definitions into reusable templates. Each render on Paper takes a player and a Lexel context and returns a fresh ItemStack.

## Install in a Paper plugin

Use JDK 25 when compiling against the Paper API below. Itemel emits Java 21 class files.

```kotlin
repositories {
    mavenCentral()
    // For a locally built version, also add the checkout's build/verification-repo.
    maven("https://repo.redlance.org/public") { content { includeGroup("org.redlance.mochafloats") } }
    maven("https://repo.papermc.io/repository/maven-public/")
}
dependencies {
    implementation("io.github.toxicity188.itemel:itemel-paper:1.1.0")
    compileOnly("io.papermc.paper:paper-api:26.4.build.52-alpha")
}
```

The generic artifact is `io.github.toxicity188.itemel:itemel-api:1.1.0`. Itemel Paper includes it transitively. Make the Itemel, Lexel and gaml runtime dependencies available to your plugin class loader. Share the host Adventure API. The Paper JAR embeds and relocates the standalone Item-NBT-API library.

## Use from a plugin

Call these methods on the Paper server thread. Pass the Lexel instance already configured by your plugin. To share your plugin's Gaml, use `PaperItemel.builder(gaml, lexel)`. Start with `ItemelGaml.builder()` to include the standard text, declaration and snapshot adapters before registering your own.

```java
import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.itemel.paper.PaperItemel;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class Rewards {
    private final ItemTemplate<Player, ItemStack> sword;

    public Rewards(Lexel<Player> lexel) {
        var engine = PaperItemel.builder(lexel).create();
        sword = engine.itemBuilder().material("minecraft:diamond_sword")
            .name("<gold>Reward").lore("Score: [context:score]").glint(true).build();
    }

    public void give(Player player, int score) {
        var item = sword.build(player, Context.builder().put("score", score).build());
        for (var remaining : player.getInventory().addItem(item).values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), remaining);
        }
    }
}
```

## Guides

- [API migration](docs/api.md#package-migration) lists the import changes required when recompiling plugins.
- [Java API](docs/api.md) covers template compilation, registry lookup, callbacks and snapshots.
- [YAML schema and binding](docs/schema.md) lists fields, component shapes and serialization rules.
- [Runtime verification](docs/verification.md) lists tested server versions and local build instructions.
