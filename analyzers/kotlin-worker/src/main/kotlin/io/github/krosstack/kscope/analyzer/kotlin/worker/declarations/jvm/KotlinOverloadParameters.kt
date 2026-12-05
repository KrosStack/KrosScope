package io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.jvm

import com.intellij.psi.PsiErrorElement
import com.intellij.psi.util.PsiTreeUtil
import io.github.krosstack.kscope.spi.jvm.JvmOverloadParameters
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtConstructor
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtFunction
import org.jetbrains.kotlin.psi.KtNamedFunction

internal object KotlinOverloadParameters {
    fun attributesOf(declaration: KtDeclaration, attributes: Map<String, String>): Map<String, String> {
        val function: KtFunction? = when (declaration) {
            is KtNamedFunction -> declaration
            is KtConstructor<*> -> declaration
            else -> null
        }
        return if (function != null && JvmOverloadParameters.isAnnotated(attributes)) {
            JvmOverloadParameters.attributesOf(defaultsOf(function))
        } else {
            emptyMap()
        }
    }

    private fun defaultsOf(function: KtFunction): List<Boolean>? {
        val parameters = function.valueParameterList ?: return null
        return if (
            ownsDefaults(function) &&
            PsiTreeUtil.findChildOfType(parameters, PsiErrorElement::class.java) == null
        ) {
            val receiver = listOfNotNull(false.takeIf { function.receiverTypeReference != null })
            receiver + function.valueParameters.map { it.hasDefaultValue() }
        } else {
            null
        }
    }

    private fun ownsDefaults(function: KtFunction): Boolean =
        !function.hasModifier(KtTokens.ACTUAL_KEYWORD) && !function.hasModifier(KtTokens.OVERRIDE_KEYWORD)
}
