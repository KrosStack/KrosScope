package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction

internal class ReadScope(
    val depth: Int,
    val stack: List<KtNamedFunction>,
    val subjects: Set<String>,
    val owner: KtClassOrObject?,
) {
    val file: KtFile? get() = stack.lastOrNull()?.containingKtFile ?: owner?.containingKtFile
}
