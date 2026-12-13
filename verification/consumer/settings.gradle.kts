rootProject.name = "itemel-consumer"
dependencyResolutionManagement {
    repositories {
        maven {
            url = uri("../../build/verification-repo")
            if (providers.gradleProperty("pomOnly").isPresent) metadataSources {
                mavenPom()
                ignoreGradleMetadataRedirection()
            }
        }
        for (project in listOf("lexel", "gaml")) {
            val repository = maven("https://maven.pkg.github.com/toxicity188/$project") {
                credentials {
                    username = providers.environmentVariable("GITHUB_USERNAME").orNull
                    password = providers.environmentVariable("GITHUB_TOKEN").orNull
                }
            }
            exclusiveContent {
                forRepositories(repository)
                filter { includeGroup("io.github.toxicity188.$project") }
            }
        }
        mavenCentral()
        maven("https://repo.redlance.org/public") { content { includeGroup("org.redlance.mochafloats") } }
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}
