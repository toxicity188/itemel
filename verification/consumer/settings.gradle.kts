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
        mavenCentral()
        maven("https://repo.redlance.org/public") { content { includeGroup("org.redlance.mochafloats") } }
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}
