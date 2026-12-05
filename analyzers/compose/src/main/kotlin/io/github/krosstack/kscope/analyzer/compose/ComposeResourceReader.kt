package io.github.krosstack.kscope.analyzer.compose

import io.github.krosstack.kscope.model.TextRange

private const val BYTE_ORDER_MARK = '﻿'
private const val NEWLINE = '\n'.code.toByte()
private val fileStart = TextRange(1, 1, 1, 1)

/** Reads one resource file into the resources it defines. */
internal class ComposeResourceReader {
    private val scanner = ValuesScanner()

    fun read(location: ComposeResourceLocation, content: ByteArray, lineCount: Int): ParsedResourceFile =
        when (location.kind) {
            ResourceFolder.VALUES -> readValues(content)
            ResourceFolder.DRAWABLE -> fileResource(ResourceType.DRAWABLE, location, content, lineCount)
            ResourceFolder.FONT -> fileResource(ResourceType.FONT, location, content, lineCount)
            ResourceFolder.FILES -> ParsedResourceFile(emptyList())
        }

    private fun readValues(content: ByteArray): ParsedResourceFile {
        val text = content.toString(Charsets.UTF_8)
        val hasMark = text.startsWith(BYTE_ORDER_MARK)
        val scanned = scanner.scan(text.removePrefix("$BYTE_ORDER_MARK"))
        val definitions = scanned.elements.mapNotNull { element ->
            ResourceType.ofValuesElement(element.tag)?.let {
                ResourceDefinition(
                    ResourceKey(it, element.name),
                    element.declaration.afterMark(hasMark),
                    element.nameRange.afterMark(hasMark),
                )
            }
        }
        return ParsedResourceFile(definitions, scanned.problem)
    }

    // The name of a binary resource is its file name and the whole file declares it, as in the plugin.
    private fun fileResource(
        type: ResourceType,
        location: ComposeResourceLocation,
        content: ByteArray,
        lines: Int,
    ): ParsedResourceFile {
        val lastLine = lines.coerceAtLeast(1)
        val endsWithLineBreak = content.lastOrNull() == NEWLINE
        val whole = when {
            content.isEmpty() -> fileStart
            endsWithLineBreak -> TextRange(1, 1, lastLine + 1, 1)
            else -> TextRange(1, 1, lastLine, columnAfter(content))
        }
        return ParsedResourceFile(listOf(ResourceDefinition(ResourceKey(type, location.baseName), whole, fileStart)))
    }

    private fun columnAfter(content: ByteArray): Int {
        val lastLineStart = content.lastIndexOf(NEWLINE) + 1
        return String(content, lastLineStart, content.size - lastLineStart, Charsets.UTF_8).length + 1
    }

    // The scanned text has no byte order mark, but the consumer reads the file with it: first-line columns move by one.
    private fun TextRange.afterMark(hasMark: Boolean): TextRange = if (!hasMark) {
        this
    } else {
        TextRange(
            startLine,
            if (startLine == 1) startColumn + 1 else startColumn,
            endLine,
            if (endLine == 1) endColumn + 1 else endColumn,
        )
    }
}
