package io.github.krosstack.kscope.semantic.worker.runtime

import com.sun.jna.Function
import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import java.nio.file.Path

internal sealed interface RuntimeModule {
    data object Missing : RuntimeModule
    data object Unreadable : RuntimeModule
    data class Loaded(val path: String) : RuntimeModule
}

internal class WindowsRuntimeVersion(
    private val loaded: () -> RuntimeModule = ::loadedModule,
    private val version: (String) -> RuntimeVersion? = ::fileVersion,
) {
    fun read(home: String): RuntimeVersion? = when (val module = loaded()) {
        RuntimeModule.Missing -> version(Path.of(home, "bin", "msvcp140.dll").toString())
        RuntimeModule.Unreadable -> null
        is RuntimeModule.Loaded -> version(module.path)
    }
}

private fun library(name: String): NativeLibrary = NativeLibrary.getInstance(
    name,
    mapOf(Library.OPTION_CALLING_CONVENTION to Function.ALT_CONVENTION),
)

private fun loadedModule(): RuntimeModule = library("kernel32").use { kernel ->
    val module = kernel.getFunction("GetModuleHandleW").invokePointer(arrayOf(WString("msvcp140.dll")))
        ?: return RuntimeModule.Missing
    val buffer = CharArray(MAX_PATH_CHARACTERS)
    val length = kernel.getFunction("GetModuleFileNameW").invokeInt(arrayOf(module, buffer, buffer.size))
    if (length == 0 || length >= buffer.size) {
        RuntimeModule.Unreadable
    } else {
        RuntimeModule.Loaded(
            String(buffer, 0, length),
        )
    }
}

private fun fileVersion(path: String): RuntimeVersion? = library("version").use { api ->
    val filename = WString(path)
    val size = api.getFunction("GetFileVersionInfoSizeW").invokeInt(arrayOf(filename, IntByReference()))
    if (size <= 0) return null
    Memory(size.toLong()).use { data ->
        if (api.getFunction("GetFileVersionInfoW").invokeInt(arrayOf(filename, 0, size, data)) == 0) return null
        val value = PointerByReference()
        val length = IntByReference()
        val found = api.getFunction("VerQueryValueW").invokeInt(arrayOf(data, WString("\\"), value, length))
        if (found == 0 || length.value < FIXED_INFO_BYTES) return null
        fixedVersion(value.value ?: return null)
    }
}

private fun fixedVersion(info: Pointer): RuntimeVersion? {
    if (info.getInt(0) != FIXED_INFO_SIGNATURE) return null
    val high = info.getInt(FILE_VERSION_HIGH_OFFSET)
    val low = info.getInt(FILE_VERSION_LOW_OFFSET)
    return RuntimeVersion(high ushr WORD_BITS, high and WORD_MASK, low ushr WORD_BITS, low and WORD_MASK)
}

private const val MAX_PATH_CHARACTERS = 32768
private const val FIXED_INFO_BYTES = 52
private const val FIXED_INFO_SIGNATURE = -17890115
private const val FILE_VERSION_HIGH_OFFSET = 8L
private const val FILE_VERSION_LOW_OFFSET = 12L
private const val WORD_BITS = 16
private const val WORD_MASK = 0xffff
