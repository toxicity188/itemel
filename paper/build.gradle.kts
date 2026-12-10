import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins { id("itemel.library") }
val embedded = configurations.create("embedded")
configurations.compileClasspath {
    attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 25)
}
configurations.testCompileClasspath {
    attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 25)
}
dependencies {
    constraints {
        compileOnly(libs.log4j.api)
        compileOnly(libs.plexus.utils)
        compileOnly(libs.commons.lang3)
    }
    api(project(":api"))
    implementation(libs.lexel.gaml.adapter)
    compileOnlyApi(libs.paper)
    compileOnly(libs.nbt)
    embedded(libs.nbt) { isTransitive = false }
}

val relocated = tasks.register<ShadowJar>("relocated") {
    description = "Packages the standalone NBT library under Itemel's internal namespace."
    archiveFileName.set("itemel-relocated.jar")
    destinationDirectory.set(layout.buildDirectory.dir("relocated"))
    from(sourceSets.main.get().output)
    configurations.set(listOf(embedded))
    relocate("de.tr7zw.changeme.nbtapi", "io.github.toxicity188.itemel.paper.internal.nbt")
}

tasks.jar {
    val outputs = sourceSets.main.get().output.files.map { it.toPath() }
    eachFile {
        if (outputs.any { file.toPath().startsWith(it) }) exclude()
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    val archives = project.objects.newInstance<ArchiveAccess>().archives
    from(relocated.flatMap { it.archiveFile }.map { archives.zipTree(it) }) {
        exclude("META-INF/MANIFEST.MF")
    }
}

interface ArchiveAccess {
    @get:javax.inject.Inject
    val archives: ArchiveOperations
}

tasks.withType<org.gradle.jvm.tasks.Jar>().matching { it.name == "plainJavadocJar" }.configureEach {
    from("src/main/resources/META-INF/LICENSE-Item-NBT-API") { into("META-INF") }
}

publishing.publications.withType<MavenPublication>().configureEach {
    pom.withXml {
        val dependencies = asElement().getElementsByTagName("dependency")
        for (index in 0 until dependencies.length) {
            val dependency = dependencies.item(index) as org.w3c.dom.Element
            if (dependency.getElementsByTagName("groupId").item(0).textContent == "io.papermc.paper") {
                dependency.getElementsByTagName("scope").item(0).textContent = "provided"
            }
        }
    }
}
