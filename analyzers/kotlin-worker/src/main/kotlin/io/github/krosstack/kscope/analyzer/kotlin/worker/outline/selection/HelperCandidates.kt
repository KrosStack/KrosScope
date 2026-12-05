package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.HelperInheritance
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.ReadScope
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.SourceSymbols
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.sourceCall
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.visibleDeclarations
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtDestructuringDeclarationEntry
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFunctionLiteral
import org.jetbrains.kotlin.psi.KtImportDirective
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtObjectDeclaration
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject

internal class HelperCandidates(private val symbols: SourceSymbols, private val inheritance: HelperInheritance) {
    fun named(name: String, statement: KtExpression, scope: ReadScope): List<KtNamedDeclaration> {
        val local = (sourceCall(statement)?.calleeExpression as? KtNameReferenceExpression)
            ?.let { visibleDeclarations(it, name) }.orEmpty().toList()
        val declared = symbols.declarationsByName[name].orEmpty() + symbols.bodyMembersByName[name].orEmpty()
        val aliased = imported(name, scope)
        return (declared + local + aliased).distinct().filter { callable(it) && accessible(it, scope) }
    }

    fun unresolvedImport(name: String, scope: ReadScope): Boolean {
        val declarations = imports(name, scope).map(::imported)
        return declarations.any { imported ->
            imported.isNotEmpty() && imported.none { callable(it) && accessible(it, scope) }
        }
    }

    fun externalImport(name: String, scope: ReadScope): Boolean = imports(name, scope).any { imported(it).isEmpty() }

    fun imported(name: String, scope: ReadScope): List<KtNamedDeclaration> = imports(name, scope).flatMap(::imported)

    fun opaque(name: String, function: KtNamedFunction, scope: ReadScope): Boolean {
        val owners = generateSequence(scope.owner) { it.containingClassOrObject }.toList() +
            listOfNotNull(function.containingClassOrObject)
        return owners.distinct().any { owner ->
            (inheritance.named(owner, name) + inheritance.named(owner, function.name.orEmpty())).isNotEmpty() &&
                inheritance.opaque(owner)
        }
    }

    fun accessible(declaration: KtDeclaration, scope: ReadScope): Boolean =
        generateSequence(declaration) { it.containingClassOrObject }.all {
            !it.hasModifier(KtTokens.PRIVATE_KEYWORD) || privateAccessible(it, scope)
        }

    private fun imports(name: String, scope: ReadScope): List<KtImportDirective> =
        scope.file?.importDirectives.orEmpty().filter { !it.isAllUnder && it.importedName?.asString() == name }

    private fun imported(directive: KtImportDirective): List<KtNamedDeclaration> {
        val path = directive.importedFqName?.asString() ?: return emptyList()
        val inherited = symbols.named(path.substringBeforeLast('.', "")).filterIsInstance<KtClassOrObject>()
            .flatMap { inheritance.named(it, path.substringAfterLast('.')) }
        return (symbols.named(path) + inherited).distinct()
    }

    private fun callable(declaration: KtNamedDeclaration): Boolean =
        declaration is KtNamedFunction || declaration is KtProperty || declaration is KtParameter ||
            declaration is KtFunctionLiteral || declaration is KtDestructuringDeclarationEntry || declaration is KtClass

    private fun privateAccessible(declaration: KtDeclaration, scope: ReadScope): Boolean {
        val owner = declaration.containingClassOrObject
        val companion = (owner as? KtObjectDeclaration)?.takeIf { it.isCompanion() }?.containingClassOrObject
        return if (owner == null) {
            declaration.containingKtFile == scope.file
        } else {
            generateSequence(scope.owner) { it.containingClassOrObject }.any { it == owner || it == companion }
        }
    }
}
