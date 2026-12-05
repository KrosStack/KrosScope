package io.github.krosstack.kscope.cli.diagram

import io.github.krosstack.kscope.cli.inTwoRepositories
import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.lookup.git
import io.github.krosstack.kscope.cli.runKscopeWith
import io.github.krosstack.kscope.cli.writeFile
import java.nio.file.Path

internal fun <T> inStructureWorkspace(block: (Path) -> T): T = inWorkspace { root ->
    writeFile(root, "settings.gradle.kts", "include(\":app\", \":core:api\", \":core:base\", \":testkit\")\n")
    writeFile(
        root,
        "app/build.gradle.kts",
        "dependencies {\n" +
            "    implementation(project(\":core:api\"))\n" +
            "    implementation(project(\":core:base\"))\n" +
            "    testImplementation(project(\":testkit\"))\n" +
            "    implementation(project(\":missing\"))\n}\n",
    )
    writeFile(
        root,
        "core/api/build.gradle.kts",
        "dependencies {\n    implementation(project(\":core:base\"))\n}\n",
    )
    writeFile(root, "core/base/build.gradle.kts", "")
    writeFile(root, "testkit/build.gradle.kts", "")
    for (module in listOf("app", "core/api", "core/base", "testkit")) {
        writeFile(root, "$module/src/main/kotlin/Marker.kt", "class Marker\n")
    }
    val scanned = runKscopeWith(listOf("scan", "--workspace", root.toString(), "--level", "syntax", "--quiet"))
    check(scanned.statusCode == 0) { scanned.output }
    block(root)
}

internal fun <T> inConnectedRepositories(block: (Path) -> T): T = inTwoRepositories { root ->
    writeFile(
        root,
        "library/model/build.gradle.kts",
        "plugins {\n    kotlin(\"jvm\")\n    `maven-publish`\n}\n" +
            "group = \"org.example\"\nversion = \"1.0\"\n" +
            "publishing {\n    publications {\n        create<MavenPublication>(\"maven\") {\n" +
            "            from(components[\"java\"])\n        }\n    }\n}\n",
    )
    writeFile(
        root,
        "application/app/build.gradle.kts",
        "dependencies {\n    implementation(\"org.example:model:1.0\")\n" +
            "    implementation(project(\":missing\"))\n}\n",
    )
    val scanned = runKscopeWith(listOf("scan", "--workspace", root.toString(), "--level", "syntax", "--quiet"))
    check(scanned.statusCode == 0) { scanned.output }
    block(root)
}

internal fun <T> inStructureBudgetWorkspace(block: (Path) -> T): T = inTwoRepositories { root ->
    val dependencies = (1..8).joinToString("\n") { position ->
        val repository = "support$position"
        writeFile(root, "$repository/settings.gradle.kts", "include(\":model\")\n")
        writeFile(
            root,
            "$repository/model/build.gradle.kts",
            "plugins {\n    kotlin(\"jvm\")\n    `maven-publish`\n}\n" +
                "group = \"org.example.$repository\"\nversion = \"1.0\"\n" +
                "publishing {\n    publications {\n        create<MavenPublication>(\"maven\") {\n" +
                "            from(components[\"java\"])\n        }\n    }\n}\n",
        )
        writeFile(root, "$repository/model/src/main/kotlin/Marker.kt", "class Marker\n")
        val directory = root.resolve(repository)
        git(directory, listOf("init", "-q"))
        git(directory, listOf("add", "-A"))
        git(directory, listOf("-c", "user.name=test", "-c", "user.email=test@example.org", "commit", "-qm", repository))
        "    implementation(\"org.example.$repository:model:1.0\")"
    }
    writeFile(root, "application/app/build.gradle.kts", "dependencies {\n$dependencies\n}\n")
    val scanned = runKscopeWith(listOf("scan", "--workspace", root.toString(), "--level", "syntax", "--quiet"))
    check(scanned.statusCode == 0) { scanned.output }
    block(root)
}
