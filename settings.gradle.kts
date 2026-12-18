rootProject.name = "itemel"
include("api", "paper")
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://repo.redlance.org/public") { content { includeGroup("org.redlance.mochafloats") } }
        maven("https://repo.papermc.io/repository/maven-public/")
        maven("https://repo.codemc.io/repository/maven-public/") { content { includeGroup("de.tr7zw") } }
    }
}
