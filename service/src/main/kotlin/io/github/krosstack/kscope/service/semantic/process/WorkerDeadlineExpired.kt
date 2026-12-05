package io.github.krosstack.kscope.service.semantic.process

import java.io.IOException

internal class WorkerDeadlineExpired(cause: Throwable? = null) :
    IOException("Semantic query deadline exceeded", cause)
