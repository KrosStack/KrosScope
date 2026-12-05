package io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.jvm

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiMethod
import com.intellij.psi.PsiModifier
import io.github.krosstack.kscope.spi.jvm.JvmParameterDescriptors
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtNamedFunction

internal object ExternalJvmParameters {
    fun resolved(declaration: PsiElement): Map<String, String> = when {
        declaration is PsiMethod && declaration.hasModifierProperty(PsiModifier.NATIVE) ->
            JvmParameterDescriptors.attributesOf(JavaParameterDescriptors.of(declaration))

        declaration is KtNamedFunction && declaration.hasModifier(KtTokens.EXTERNAL_KEYWORD) ->
            JvmParameterDescriptors.attributesOf(KotlinParameterDescriptors.of(declaration))

        else -> emptyMap()
    }

    fun unresolved(declaration: PsiElement): Map<String, String> = when {
        declaration is PsiMethod && declaration.hasModifierProperty(PsiModifier.NATIVE) ->
            JvmParameterDescriptors.attributesOf(null)

        declaration is KtNamedFunction && declaration.hasModifier(KtTokens.EXTERNAL_KEYWORD) ->
            JvmParameterDescriptors.attributesOf(null)

        else -> emptyMap()
    }
}
