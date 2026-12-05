package io.github.krosstack.kscope.benchmark.agent.launch.containment

import com.sun.jna.Native
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessSpec
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardWatchEventKinds.ENTRY_CREATE
import java.util.concurrent.TimeUnit
import javax.tools.ToolProvider
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class UnixProcessTreeFixture(private val directory: Path) {
    private val java = Path.of(System.getProperty("java.home"), "bin", "java").toString()
    private val nativeClasspath = Path.of(Native::class.java.protectionDomain.codeSource.location.toURI()).toString()
    private val classpath = listOf(directory.toString(), nativeClasspath).joinToString(File.pathSeparator)

    init {
        val source = directory.resolve("UnixProcessTree.java")
        Files.writeString(source, SOURCE)
        val compiler = assertNotNull(ToolProvider.getSystemJavaCompiler())
        assertEquals(0, compiler.run(null, null, null, "-cp", nativeClasspath, source.toString()))
    }

    fun spec(mode: String = "detached"): ProcessSpec = ProcessSpec(
        listOf(java, "-cp", classpath, "UnixProcessTree", mode, java, classpath),
        directory,
        System.getenv(),
        null,
        directory.resolve("stderr.txt"),
    )

    fun signal(name: String) {
        Files.createFile(directory.resolve(name))
    }

    fun await(name: String) {
        directory.fileSystem.newWatchService().use { watcher ->
            directory.register(watcher, ENTRY_CREATE)
            while (!Files.exists(directory.resolve(name))) {
                val key = assertNotNull(watcher.poll(30, TimeUnit.SECONDS), "Missing process signal: $name")
                key.pollEvents()
                key.reset()
            }
        }
    }

    fun handle(name: String): ProcessHandle = assertNotNull(
        ProcessHandle.of(Files.readString(directory.resolve("$name.pid")).toLong()).orElse(null),
    )

    fun awaitStopped(handle: ProcessHandle) {
        handle.onExit().get(10, TimeUnit.SECONDS)
    }

    fun cleanUp() {
        listOf("root", "middle", "leaf", "worker").forEach { name ->
            val file = directory.resolve("$name.pid")
            if (Files.exists(file)) {
                ProcessHandle.of(Files.readString(file).toLong()).ifPresent {
                    it.destroyForcibly()
                    awaitStopped(it)
                }
            }
        }
    }

    private companion object {
        const val SOURCE = """
            import com.sun.jna.NativeLibrary;
            import java.nio.file.*;
            import static java.nio.file.StandardWatchEventKinds.ENTRY_CREATE;
            public class UnixProcessTree {
                public static void main(String[] args) throws Exception {
                    String mode = args[0];
                    if (mode.endsWith("leaf") || mode.equals("worker")) {
                        if (!mode.equals("attached-leaf")) {
                            int session = NativeLibrary.getInstance("c").getFunction("setsid")
                                .invokeInt(new Object[0]);
                            if (session < 0) throw new IllegalStateException("setsid failed");
                        }
                        if (mode.equals("worker")) {
                            publish("worker.pid", Long.toString(ProcessHandle.current().pid()));
                        } else {
                            if (!mode.equals("attached-leaf")) {
                                new ProcessBuilder(args[1], "-cp", args[2], "UnixProcessTree", "worker", args[1], args[2])
                                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                                    .redirectError(ProcessBuilder.Redirect.INHERIT).start();
                                await("worker.pid");
                            }
                            publish("leaf.pid", Long.toString(ProcessHandle.current().pid()));
                        }
                        await("stop");
                        return;
                    }
                    boolean middle = mode.endsWith("middle");
                    publish(middle ? "middle.pid" : "root.pid", Long.toString(ProcessHandle.current().pid()));
                    String next = middle ? "detached-leaf"
                        : mode.equals("attached") ? "attached-leaf" : mode + "-middle";
                    Process child = new ProcessBuilder(args[1], "-cp", args[2], "UnixProcessTree", next, args[1], args[2])
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .redirectError(ProcessBuilder.Redirect.INHERIT).start();
                    await("leaf.pid");
                    if (middle) {
                        if (mode.equals("observed-middle")) await("release-middle");
                        return;
                    }
                    if (!mode.equals("attached")) child.waitFor();
                    publish("ready", "");
                    await("finish");
                    System.out.println("completed");
                }
                private static void publish(String name, String value) throws Exception {
                    Path pending = Path.of(name + ".pending");
                    Files.writeString(pending, value);
                    Files.move(pending, Path.of(name), StandardCopyOption.ATOMIC_MOVE);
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
