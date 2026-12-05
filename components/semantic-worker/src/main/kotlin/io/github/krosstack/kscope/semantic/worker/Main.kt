@file:JvmName("Main")

package io.github.krosstack.kscope.semantic.worker

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtProvider
import io.github.krosstack.kscope.semantic.worker.runtime.WindowsRuntimeCheck
import io.github.krosstack.kscope.semantic.worker.tokenizer.TokenizerFile
import io.github.krosstack.kscope.semantic.worker.tokenizer.WordPieceTokenizer
import io.github.krosstack.kscope.spi.embedding.EmbeddingProtocol
import io.github.krosstack.kscope.spi.embedding.EmbeddingResponse
import java.io.BufferedWriter
import java.io.FileDescriptor
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess

public fun main(args: Array<String>) {
    val protocol = FileOutputStream(FileDescriptor.out).bufferedWriter(Charsets.UTF_8)
    System.setOut(System.err)
    val exit = startWorker(WorkerArguments(args), protocol)
    if (exit != 0) exitProcess(exit)
}

internal fun startWorker(
    arguments: WorkerArguments,
    protocol: BufferedWriter,
    runtimeCheck: () -> WindowsRuntimeCheck.Verdict = WindowsRuntimeCheck::inspect,
    cudaAvailable: () -> Boolean = { OrtProvider.CUDA in OrtEnvironment.getAvailableProviders() },
    nativeDirectory: Path? = System.getProperty("onnxruntime.native.path")?.let(Path::of),
): Int {
    val missing = missingNativeLibrary(nativeDirectory)
    if (missing != null) {
        startupFailure(protocol, arguments.device, missing)
        return 0
    }
    val runtime = runtimeCheck()
    System.err.println(runtime.detail)
    return if (runtime.allowed) {
        runGuarded(arguments, protocol, cudaAvailable)
        0
    } else {
        protocol.write(EmbeddingProtocol.encode(EmbeddingResponse.Failed(null, runtime.detail)))
        protocol.newLine()
        protocol.flush()
        WindowsRuntimeCheck.UNSUPPORTED_RUNTIME_EXIT
    }
}

private fun runGuarded(arguments: WorkerArguments, protocol: BufferedWriter, cudaAvailable: () -> Boolean) {
    try {
        runWorker(arguments, protocol, cudaAvailable)
    } catch (failure: OrtException) {
        startupFailure(protocol, arguments.device, failure)
    } catch (failure: LinkageError) {
        startupFailure(protocol, arguments.device, failure)
    }
}

private fun missingNativeLibrary(directory: Path?): IOException? = listOf("onnxruntime", "onnxruntime4j_jni")
    .filterNot { System.getProperty("onnxruntime.native.$it.skip").equals("true", ignoreCase = true) }
    .takeIf { directory != null }
    .orEmpty()
    .firstNotNullOfOrNull { name ->
        val library = checkNotNull(directory).resolve(System.mapLibraryName(name).replace("jnilib", "dylib"))
        if (Files.isRegularFile(library)) null else IOException("Native library '$name' not found at $library")
    }

private fun runWorker(arguments: WorkerArguments, protocol: BufferedWriter, cudaAvailable: () -> Boolean) {
    if (arguments.device == "cuda" && !cudaAvailable()) {
        throw OrtException("CUDA provider is missing from this runtime")
    }
    val files = ModelFiles(arguments.model)
    val tokenizer = WordPieceTokenizer(TokenizerFile(files.tokenizer), files.descriptor.maxTokens)
    OnnxEmbedder(files, tokenizer, arguments.device).use { embedder ->
        WorkerLoop(
            System.`in`.bufferedReader(Charsets.UTF_8),
            protocol,
            files.descriptor.copy(revision = files.pipelineIdentity(arguments.device).revision),
            tokenizer,
        )
            .run(embedder::embed)
    }
}

private fun startupFailure(protocol: BufferedWriter, device: String, failure: Throwable) {
    val dependencies = if (device == "cuda") {
        " Requires onnxruntime_gpu, an NVIDIA driver, CUDA 13 (cublas/cudart) and cuDNN 9 on PATH or LD_LIBRARY_PATH."
    } else {
        ""
    }
    val causes = generateSequence(failure) { it.cause }.joinToString(": ") {
        "${it.javaClass.simpleName}: ${it.message.orEmpty()}"
    }
    val reason = "$device initialization failed.$dependencies $causes"
    protocol.write(EmbeddingProtocol.encode(EmbeddingResponse.Failed(null, reason)))
    protocol.newLine()
    protocol.flush()
}
