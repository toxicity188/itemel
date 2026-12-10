# Itemel

Itemel compiles declarative item definitions into reusable Java templates. On Paper, a template takes a player and a Lexel context and returns a fresh ItemStack. A future Dialog engine can consume the same item and text templates.

## Install

Use JDK 25 to build. The library emits Java 21 class files. Releases target Maven Central and GitHub Packages. To verify a development checkout using a local Maven repository, run:

```sh
./gradlew clean test check build javadoc
./gradlew "-Dmaven.repo.local=$PWD/build/verification-repo" publishToMavenLocal
./gradlew -p verification/consumer fixtureFiles
```

In the consumer's Gradle Kotlin build, configure:

```kotlin
repositories {
    mavenCentral()
    // For a locally built version, also add the checkout's build/verification-repo.
    maven("https://repo.redlance.org/public") { content { includeGroup("org.redlance.mochafloats") } }
    maven("https://repo.papermc.io/repository/maven-public/")
}
dependencies {
    implementation("io.github.toxicity188.itemel:itemel-paper:1.0.0")
    compileOnly("io.papermc.paper:paper-api:26.4.build.52-alpha")
}
```

The generic artifact is `io.github.toxicity188.itemel:itemel-api:1.0.0`. Itemel Paper includes it transitively. Make the Itemel, Lexel and gaml runtime dependencies available to your plugin class loader. Share the host Adventure API. The Paper JAR embeds and relocates the standalone Item-NBT-API library.

## Publication

CI builds both modules, checks MIT source headers, generates Javadoc, and compiles an independent consumer against the staged artifacts using both Gradle metadata and the Maven POM. Run `./gradlew applyLicenses` to update Java headers from `LICENSE_HEADER`.

Publishing a stable GitHub Release triggers signed publication of both artifacts. Its tag must exactly match `project_version` in `gradle.properties`, for example `1.0.0`. Configure the verified Central Portal namespace and repository secrets `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD`, `SIGNING_KEY` (an ASCII-armored OpenPGP private key), and `SIGNING_PASSWORD`. Publish the corresponding public signing key for Central verification. The release job uses its package-write `GITHUB_TOKEN` for `https://maven.pkg.github.com/toxicity188/itemel`. GitHub Packages consumers need credentials with package-read access.

The release workflow enables remote repositories and signing with `-Prelease=true`. Ordinary builds and local consumer verification run without release credentials.

## Use from a plugin

Call these methods on the Paper server thread. Pass the Lexel instance already configured by your plugin.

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

See the [schema and binding guide](docs/schema.md) and [runtime verification](docs/verification.md).
