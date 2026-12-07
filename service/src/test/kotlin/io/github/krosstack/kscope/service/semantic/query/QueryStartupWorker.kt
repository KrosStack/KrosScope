package io.github.krosstack.kscope.service.semantic.query

import io.github.krosstack.kscope.service.components.InstalledComponent
import java.nio.file.Files
import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import javax.tools.ToolProvider

internal fun installStartupWorker(root: Path) {
    val source = root.resolve("Main.java")
    Files.writeString(
        source,
        """
        package io.github.krosstack.kscope.semantic.worker;
        public class Main {
            public static void main(String[] args) throws Exception {
                java.nio.file.Files.writeString(java.nio.file.Path.of(args[0], "pid"),
                    Long.toString(ProcessHandle.current().pid()));
                var input = new java.io.BufferedReader(new java.io.InputStreamReader(System.in));
                input.readLine();
                System.err.println("Runtime initialized");
                System.out.println("{\"type\":\"ready\",\"protocolVersion\":1,\"identity\":{\"name\":\"fake\"," +
                    "\"revision\":\"test\",\"dimensions\":2,\"quantization\":\"int8-dynamic\",\"chunkBuilderVersion\":1}}");
                input.readLine();
                System.out.println("{\"type\":\"vectors\",\"requestId\":\"1\",\"vectors\":[[1.0,4.0]]}");
                input.readLine();
            }
        }
        """.trimIndent(),
    )
    check(ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", root.toString(), source.toString()) == 0)
    val library = Files.createDirectories(root.resolve("semantic/1/lib"))
    JarOutputStream(Files.newOutputStream(library.resolve("worker.jar"))).use { jar ->
        val resource = "io/github/krosstack/kscope/semantic/worker/Main.class"
        jar.putNextEntry(JarEntry(resource).apply { time = 0 })
        Files.copy(root.resolve(resource), jar)
        jar.closeEntry()
    }
    InstalledComponent.write(InstalledComponent("semantic", "1", library.parent, listOf("lib/worker.jar")))
    val model = Files.createDirectories(root.resolve("semantic-model/1/model"))
    Files.writeString(
        model.resolve("model.json"),
        """{"name":"fake","revision":"test","dimensions":2,"quantization":"int8-dynamic"}""",
    )
    InstalledComponent.write(InstalledComponent("semantic-model", "1", model.parent, listOf("model/model.json")))
}

internal fun startupReservations(root: Path): Long = Files.list(root.resolve("reservations")).use { files ->
    files.filter { it.toString().endsWith(".reservation") }.count()
}
