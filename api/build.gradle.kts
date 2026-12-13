plugins { id("itemel.library") }
dependencies {
    compileOnly(libs.annotations)
    api(libs.lexel.asProvider())
    api(libs.gaml)
    implementation(libs.lexel.gaml.adapter)
}
