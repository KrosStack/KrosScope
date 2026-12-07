package io.github.krosstack.kscope.service.semantic.process

import java.io.IOException

internal class WorkerOperationFailure(cause: Exception, val startup: Boolean = false) :
    IOException(cause.message, cause)
