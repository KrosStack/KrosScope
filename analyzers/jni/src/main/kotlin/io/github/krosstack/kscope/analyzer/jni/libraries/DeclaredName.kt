package io.github.krosstack.kscope.analyzer.jni.libraries

internal class DeclaredName(val written: String, val path: List<String>) {
    val library: String get() = if (path.first() == "lib") written else written.replace('-', '_')
}
