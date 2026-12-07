plugins {
    id("kscope.kotlin-library")
}

dependencies {
    api(project(":core:model"))
    api(project(":core:spi"))
    implementation(libs.kotlinx.serialization.json)
}

tasks.test {
    inputs.file(rootProject.layout.projectDirectory.file("docs/cli.md"))
        .withPropertyName("cliDocumentation").withPathSensitivity(PathSensitivity.RELATIVE)
}
