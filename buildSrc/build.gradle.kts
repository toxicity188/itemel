plugins { `kotlin-dsl` }
repositories { gradlePluginPortal(); mavenCentral() }
dependencies {
    constraints { implementation(libs.ant) }
    implementation(libs.publisher)
    implementation(libs.licenser)
    implementation(libs.shadow)
}
