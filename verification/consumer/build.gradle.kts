plugins { java }
java.toolchain.languageVersion.set(JavaLanguageVersion.of(25))
tasks.compileJava { options.release.set(21) }
configurations.compileClasspath { attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 25) }
dependencies {
    implementation("io.github.toxicity188.itemel:itemel-paper:1.0.0")
    compileOnly("io.papermc.paper:paper-api:26.4.build.52-alpha")
}
tasks.register<Sync>("fixtureFiles") {
    into(layout.buildDirectory.dir("fixture"))
    from(sourceSets.main.get().output)
    from(configurations.runtimeClasspath) {
        exclude("adventure-*", "examination-*", "annotations-*")
        into("libraries")
    }
}
