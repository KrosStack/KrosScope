package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtObjectDeclaration
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject

internal class HelperInheritance(private val symbols: SourceSymbols) {
    fun named(
        owner: KtClassOrObject,
        name: String,
        seen: MutableSet<KtClassOrObject> = mutableSetOf(),
    ): List<KtNamedDeclaration> {
        if (!seen.add(owner)) return emptyList()
        val own = owner.declarations.filterIsInstance<KtNamedDeclaration>().filter { it.name == name }
        val constructor = (owner as? KtClass)?.primaryConstructorParameters.orEmpty()
            .filter { it.hasValOrVar() && it.name == name }
        val inherited = bases(owner).flatMap { named(it, name, seen) }
        return (own + constructor + inherited).distinct()
    }

    fun reachable(owner: KtClassOrObject, name: String): List<KtNamedDeclaration> {
        val seen = mutableSetOf<KtClassOrObject>()
        return chain(owner, mutableSetOf()).flatMap { listOf(it) + companions(it) }
            .flatMap { named(it, name, seen) }.distinct()
    }

    private fun companions(owner: KtClassOrObject): List<KtObjectDeclaration> =
        owner.declarations.filterIsInstance<KtObjectDeclaration>().filter { it.isCompanion() }

    private fun chain(owner: KtClassOrObject, seen: MutableSet<KtClassOrObject>): List<KtClassOrObject> =
        if (!seen.add(owner)) emptyList() else listOf(owner) + bases(owner).flatMap { chain(it, seen) }

    fun opaque(
        owner: KtClassOrObject,
        path: MutableSet<KtClassOrObject> = mutableSetOf(),
        results: MutableMap<KtClassOrObject, Boolean> = mutableMapOf(),
    ): Boolean = results[owner] ?: (owner in path || resolveOpaque(owner, path, results))

    private fun resolveOpaque(
        owner: KtClassOrObject,
        path: MutableSet<KtClassOrObject>,
        results: MutableMap<KtClassOrObject, Boolean>,
    ): Boolean {
        path.add(owner)
        val result = owner.superTypeListEntries.mapNotNull { it.typeReference }.filterNot(symbols::isKnownBase).any {
            val base = symbols.classes(it).singleOrNull()
            base == null || opaque(base, path, results)
        }
        path.remove(owner)
        results[owner] = result
        return result
    }

    fun defaults(
        function: KtNamedFunction,
        seen: MutableSet<KtNamedFunction> = mutableSetOf(),
    ): Map<Int, KtParameter?> {
        if (!seen.add(function)) return emptyMap()
        val own = function.namedParameters().withIndex().filter { it.value.hasDefaultValue() }
            .associate { it.index to it.value }
        return if (function.hasModifier(KtTokens.OVERRIDE_KEYWORD)) own + inheritedDefaults(function, seen) else own
    }

    private fun inheritedDefaults(
        function: KtNamedFunction,
        seen: MutableSet<KtNamedFunction>,
    ): Map<Int, KtParameter?> {
        val owners = mutableSetOf<KtClassOrObject>()
        return function.containingClassOrObject?.let(::bases).orEmpty()
            .flatMap { named(it, function.name.orEmpty(), owners) }.filterIsInstance<KtNamedFunction>()
            .filter { mayOverride(function, it) }
            .flatMap { defaults(it, seen).entries }
            .groupBy({ it.key }, { it.value })
            .mapValues { (_, declared) -> declared.distinct().singleOrNull() }
    }

    private fun bases(owner: KtClassOrObject): List<KtClassOrObject> =
        owner.superTypeListEntries.mapNotNull { it.typeReference }.flatMap(symbols::classes)

    private fun mayOverride(first: KtNamedFunction, second: KtNamedFunction): Boolean = first == second || (
        first.namedParameters().size == second.namedParameters().size &&
            first.typeParameters.size == second.typeParameters.size &&
            (first.receiverTypeReference == null) == (second.receiverTypeReference == null)
        )
}
