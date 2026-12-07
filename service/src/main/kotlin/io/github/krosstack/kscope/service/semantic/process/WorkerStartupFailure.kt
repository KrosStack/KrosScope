package io.github.krosstack.kscope.service.semantic.process

import java.io.IOException

internal class WorkerStartupFailure(message: String, cause: Throwable) : IOException(message, cause)
