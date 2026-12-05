package io.github.krosstack.kscope.analyzer.jni.libraries

/** Reads the shared libraries that the text of one kind of native build file declares. */
internal interface LibraryTargetReader {
    fun read(text: String): List<LibraryTarget>

    /** What is wrong with [text] as a file of this kind, or null when it parses. */
    fun problemWith(text: String): String? = null
}
