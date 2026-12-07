package io.github.krosstack.kscope.engine.discovery

import io.github.krosstack.kscope.engine.discovery.ContentScanner.FileContent

internal sealed interface ContentResult {
    class Read(val content: FileContent) : ContentResult

    class Unreadable(val reason: String) : ContentResult
}
