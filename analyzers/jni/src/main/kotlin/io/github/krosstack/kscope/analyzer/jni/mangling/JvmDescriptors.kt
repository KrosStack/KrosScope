package io.github.krosstack.kscope.analyzer.jni.mangling

import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.spi.jvm.JvmParameterDescriptors

/** Reads only producer-resolved parameter descriptors; written type names never establish JVM identity. */
internal object JvmDescriptors {
    fun of(symbol: Symbol): List<String>? = JvmParameterDescriptors.read(symbol.attributes)
}
