package io.github.krosstack.kscope.detekt

import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDeclarationContainer
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtTypeAlias
import org.jetbrains.kotlin.psi.KtTypeParameterListOwner

internal fun KtParameter.hasUnresolvedLiteralType(name: String?): Boolean = containingKtFile.importDirectives.any {
    it.isAllUnder || (it.aliasName ?: it.importedFqName?.shortName()?.asString()) == name
} || hasDeclaredLiteralType(name)

private fun KtParameter.hasDeclaredLiteralType(name: String?): Boolean =
    generateSequence(parent) { it.parent }.any { scope ->
        val types = (scope as? KtDeclarationContainer)?.declarations.orEmpty().filterIsInstance<KtNamedDeclaration>()
        val parameters = (scope as? KtTypeParameterListOwner)?.typeParameters.orEmpty()
        types.any { (it is KtClassOrObject || it is KtTypeAlias) && it.name == name } ||
            parameters.any { it.name == name }
    }
