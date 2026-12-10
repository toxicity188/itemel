plugins { id("itemel.library") }
dependencies {
    compileOnlyApi(libs.annotations)
    api(libs.lexel.asProvider())
    api(libs.gaml)
}
