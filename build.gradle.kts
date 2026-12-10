plugins {
    base
    id("dev.yumi.gradle.licenser")
}

group = "io.github.toxicity188.itemel"
version = property("project_version")!!

license {
    rule(file("LICENSE_HEADER"))
    registerTasks("verification", fileTree("verification") {
        include("agent/*.java", "consumer/src/**/*.java")
    })
}
