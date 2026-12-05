package io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.jvm

import com.intellij.psi.PsiArrayType
import com.intellij.psi.PsiClass
import com.intellij.psi.PsiClassType
import com.intellij.psi.PsiMethod
import com.intellij.psi.PsiPrimitiveType
import com.intellij.psi.PsiType
import com.intellij.psi.PsiTypeParameter

internal object JavaParameterDescriptors {
    fun of(method: PsiMethod): List<String?> = method.parameterList.parameters.map { descriptorOf(it.type) }

    private fun descriptorOf(type: PsiType): String? = when (type) {
        is PsiArrayType -> descriptorOf(type.componentType)?.let { "[$it" }
        is PsiClassType -> type.resolve()?.takeUnless { it is PsiTypeParameter }?.let(::binaryName)?.let { "L$it;" }
        is PsiPrimitiveType -> primitiveDescriptors[type.canonicalText]
        else -> null
    }

    private fun binaryName(type: PsiClass): String? {
        val name = type.name ?: return null
        val outer = type.containingClass
        return if (outer == null) type.qualifiedName?.replace('.', '/') else binaryName(outer)?.let { "$it\$$name" }
    }

    private val primitiveDescriptors = mapOf(
        "boolean" to "Z",
        "byte" to "B",
        "char" to "C",
        "short" to "S",
        "int" to "I",
        "long" to "J",
        "float" to "F",
        "double" to "D",
    )
}
