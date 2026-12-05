package io.github.krosstack.kscope.analyzer.gradle.tooling

import io.github.krosstack.kscope.analyzer.gradle.GradleToolingProvider
import io.github.krosstack.kscope.analyzer.gradle.ProviderWorkspace
import io.github.krosstack.kscope.analyzer.gradle.WorkspaceRequests
import io.github.krosstack.kscope.analyzer.gradle.documentsOf
import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.model.ArtifactCategory
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.ArtifactType
import io.github.krosstack.kscope.model.ContentHash
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.spi.BuildModelRequest
import io.github.krosstack.kscope.spi.BuildModelResult
import java.nio.file.Files
import java.security.MessageDigest
import java.util.HexFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class BuildLogicFileCacheProbeTest {
    private fun requestOf(workspace: ProviderWorkspace, path: String): BuildModelRequest {
        val request = WorkspaceRequests.of(workspace.root)
        val content = Files.readAllBytes(workspace.root.resolve(path))
        val hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content))
        val artifact = Artifact(
            ArtifactRef(request.repository.id, RepoPath(path)),
            ArtifactType("unknown", ArtifactCategory.OTHER),
            ContentHash(hash),
            content.size.toLong(),
            1,
            null,
            null,
        )
        return BuildModelRequest(request.repository, request.artifacts + artifact, request.files, request.trusted)
    }

    @Test
    fun `a changed file read by build logic refreshes the cached publication`() {
        ProviderWorkspace().use { workspace ->
            workspace.givenSimpleBuild()
            workspace.write("version.txt", "1.0")
            workspace.write(
                "app/build.gradle.kts",
                "plugins { kotlin(\"jvm\"); `maven-publish` }\n" +
                    "version = rootProject.file(\"version.txt\").readText().trim()",
            )
            val provider = GradleToolingProvider(
                workspace.index,
                fetcher = {
                    val version = Files.readString(workspace.root.resolve("version.txt"))
                    val publication = "\"publication\":{\"publications\":[" +
                        "{\"groupId\":\"org.example\",\"artifactId\":\"app\",\"version\":\"$version\"}]}"
                    val document = documentsOf(workspace.root)
                        .replace("\"errors\":{}", "$publication,\"errors\":{}")
                        .replace("\"java\"]", "\"java\",\"maven-publish\"]")
                    FetchOutcome.Fetched(document)
                },
            )
            val first = assertIs<BuildModelResult.Provided>(provider.provide(requestOf(workspace, "version.txt")))

            workspace.write("version.txt", "2.0")
            val second = assertIs<BuildModelResult.Provided>(provider.provide(requestOf(workspace, "version.txt")))

            assertEquals("org.example:app:1.0", first.model.modules.single().attributes["maven.publications"])
            assertEquals("org.example:app:2.0", second.model.modules.single().attributes["maven.publications"])
        }
    }
}
