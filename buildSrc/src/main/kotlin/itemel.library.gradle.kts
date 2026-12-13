plugins {
    `java-library`
    id("com.vanniktech.maven.publish")
    id("dev.yumi.gradle.licenser")
}
group = "io.github.toxicity188.itemel"
version = property("project_version")!!
java.toolchain.languageVersion.set(JavaLanguageVersion.of(25))
tasks.withType<JavaCompile>().configureEach { options.release.set(21) }
val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")
dependencies {
    testImplementation(platform(catalog.findLibrary("junit").get()))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
tasks.test { useJUnitPlatform() }
license {
    rule(rootProject.file("LICENSE_HEADER"))
    include("**/*.java")
}
tasks.withType<org.gradle.jvm.tasks.Jar>().configureEach {
    from(rootProject.file("LICENSE.md")) { into("META-INF") }
}
val repositoryUrl = "https://github.com/toxicity188/itemel"
if (providers.gradleProperty("release").map(String::toBooleanStrict).getOrElse(false)) {
    // mavenPublishing.publishToMavenCentral()
    // mavenPublishing.signAllPublications()
    publishing.repositories.maven {
        name = "GitHubPackages"
        url = uri("https://maven.pkg.github.com/toxicity188/itemel")
        credentials {
            username = providers.environmentVariable("GITHUB_USERNAME").orNull
            password = providers.environmentVariable("GITHUB_TOKEN").orNull
        }
    }
}
mavenPublishing.pom {
    name.set("itemel-${project.name}")
    description.set("Contextual item templates for Java and Paper.")
    inceptionYear.set("2026")
    url.set(repositoryUrl)
    licenses {
        license {
            name.set("MIT License")
            url.set("https://opensource.org/license/mit")
            distribution.set("repo")
        }
    }
    developers {
        developer {
            id.set("toxicity188")
            name.set("toxicity188")
            url.set("https://github.com/toxicity188")
        }
    }
    scm {
        url.set(repositoryUrl)
        connection.set("scm:git:$repositoryUrl.git")
        developerConnection.set("scm:git:ssh://git@github.com/toxicity188/itemel.git")
    }
}
mavenPublishing.coordinates(group.toString(), "itemel-${project.name}", version.toString())
