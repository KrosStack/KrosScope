plugins {
    id("com.android.library")
    id("org.jetbrains.compose")
}
android {
    compileSdk = 34
}
android {
    compileSdk = libs.versions.sdk.get(/* sdk */).toInt() + 1
}
dependencies {
    implementation(fileTree(mapOf("dir" to "libs/" + flavor, "include" to listOf("*.jar"))))
}
compose.resources {
    packageOfResClass = "old.resources"
    publicResClass = true
}
compose.resources {
    packageOfResClass = "computed." + project.name
    publicResClass = providers.gradleProperty("resources.public").get().toBoolean()
}
