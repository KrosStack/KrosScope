package io.github.krosstack.kscope.benchmark.agent.launch

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardWatchEventKinds.ENTRY_CREATE
import java.util.concurrent.TimeUnit
import javax.tools.ToolProvider
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class ProcessTreeFixture(val directory: Path) {
    private val java = Path.of(System.getProperty("java.home"), "bin", if (isWindows()) "java.exe" else "java")

    init {
        val source = directory.resolve("ProcessTree.java")
        Files.writeString(source, SOURCE)
        val compiler = assertNotNull(ToolProvider.getSystemJavaCompiler())
        assertEquals(0, compiler.run(null, null, null, "-d", directory.toString(), source.toString()))
    }

    fun spec(mode: String = "root"): ProcessSpec = ProcessSpec(
        listOf(java.toString(), "-cp", directory.toString(), "ProcessTree", mode, java.toString()),
        directory,
        System.getenv(),
        null,
        directory.resolve("stderr.txt"),
    )

    fun releaseParent() {
        Files.writeString(directory.resolve("start"), "")
    }

    fun awaitParentExit() {
        awaitFile("root.pid")
        handle("root").ifPresent { it.onExit().get(30, TimeUnit.SECONDS) }
        awaitFile("leaf.pid")
    }

    fun awaitOrphan() {
        awaitFile("orphaned")
        awaitFile("leaf.pid")
    }

    fun leafIsAlive(): Boolean {
        val leaf = handle("leaf")
        leaf.ifPresent { it.onExit().get(10, TimeUnit.SECONDS) }
        return leaf.map { it.isAlive }.orElse(false)
    }

    fun cleanUp() {
        listOf(
            "root",
            "timeout",
            "middle",
            "leaf",
        ).filter { Files.exists(directory.resolve("$it.pid")) }.forEach { name ->
            handle(name).ifPresent {
                it.destroyForcibly()
                it.onExit().get(10, TimeUnit.SECONDS)
            }
        }
    }

    private fun handle(name: String) = ProcessHandle.of(Files.readString(directory.resolve("$name.pid")).toLong())

    private fun awaitFile(name: String) {
        directory.fileSystem.newWatchService().use { watcher ->
            directory.register(watcher, ENTRY_CREATE)
            while (!Files.exists(directory.resolve(name))) {
                val key = assertNotNull(watcher.poll(30, TimeUnit.SECONDS), "Missing process signal: $name")
                key.pollEvents()
                key.reset()
            }
        }
    }

    private companion object {
        const val SOURCE = """
            import java.nio.file.*;
            import static java.nio.file.StandardWatchEventKinds.ENTRY_CREATE;
            public class ProcessTree {
                public static void main(String[] args) throws Exception {
                    String mode = args[0];
                    Path pending = Path.of(mode + ".pending");
                    Files.writeString(pending, Long.toString(ProcessHandle.current().pid()));
                    Files.move(pending, Path.of(mode + ".pid"), StandardCopyOption.ATOMIC_MOVE);
                    if (mode.equals("empty")) { System.out.println("empty"); return; }
                    if (mode.equals("leaf")) { await("stop"); return; }
                    boolean root = mode.equals("root") || mode.equals("timeout");
                    if (root) await("start");
                    String next = root ? "middle" : "leaf";
                    Process child = new ProcessBuilder(args[1], "-cp", ".", "ProcessTree", next, args[1])
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .redirectError(ProcessBuilder.Redirect.DISCARD).start();
                    if (mode.equals("middle")) { await("leaf.pid"); return; }
                    child.waitFor();
                    System.out.println("orphaned");
                    System.out.flush();
                    Files.createFile(Path.of("orphaned"));
                    if (mode.equals("timeout")) await("stop");
                }
                private static void await(String name) throws Exception {
                    try (WatchService watcher = FileSystems.getDefault().newWatchService()) {
                        Path.of(".").register(watcher, ENTRY_CREATE);
                        while (!Files.exists(Path.of(name))) {
                            WatchKey key = watcher.take(); key.pollEvents(); key.reset();
                        }
                    }
                }
            }
        """
    }
}
