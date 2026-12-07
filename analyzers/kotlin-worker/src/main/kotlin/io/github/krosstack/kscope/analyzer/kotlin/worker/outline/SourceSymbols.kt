package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import org.jetbrains.kotlin.psi.KtCallableDeclaration
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtNullableType
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProjectionKind
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtTypeAlias
import org.jetbrains.kotlin.psi.KtTypeParameterListOwner
import org.jetbrains.kotlin.psi.KtTypeProjection
import org.jetbrains.kotlin.psi.KtTypeReference
import org.jetbrains.kotlin.psi.KtUserType
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject
import org.jetbrains.kotlin.psi.psiUtil.getStrictParentOfType

internal class SourceSymbols(files: List<KtFile>) {
    private val fileScopes = files.withIndex().associate { it.value to it.index }
    private val declarations = files.flatMap { descendants(it.declarations) }
        .filterIsInstance<KtNamedDeclaration>().groupBy(::qualifiedName)
    val declarationsByName: Map<String?, List<KtNamedDeclaration>> =
        declarations.values.flatten().flatMap { declaration ->
            val properties = (declaration as? KtClass)?.primaryConstructorParameters.orEmpty().filter {
                it.hasValOrVar()
            }
            listOf(declaration) + properties
        }.groupBy { it.name }

    val bodyMembersByName: Map<String?, List<KtNamedDeclaration>> = files.flatMap { file ->
        file.collectDescendantsOfType<KtCallableDeclaration> { it.containingClassOrObject != null }
    }.filter { it is KtNamedFunction || it is KtProperty || (it is KtParameter && it.hasValOrVar()) }
        .minus(declarationsByName.values.flatten().toSet()).groupBy { it.name }

    fun classes(reference: KtTypeReference): List<KtClassOrObject> =
        expanded(reference, emptySet()).filterIsInstance<KtClassOrObject>()

    fun named(path: String): List<KtNamedDeclaration> = declarations[path].orEmpty()

    fun paths(name: String, file: KtFile, owner: KtClassOrObject?): List<String> {
        val head = name.substringBefore('.')
        val tail = name.removePrefix(head)
        val lexical = generateSequence(owner) { it.containingClassOrObject }
            .map { qualifiedName(it) + "." + name }.firstOrNull { it in declarations }
        val imports = file.importDirectives.filter { !it.isAllUnder && it.importedName?.asString() == head }
        val local = qualify(file.packageFqName.asString(), name)
        return when {
            lexical != null -> listOf(lexical)

            imports.isNotEmpty() -> imports.mapNotNull { it.importedFqName?.asString()?.plus(tail) }

            local in declarations -> listOf(local)

            '.' in name -> listOf(name)

            else -> file.importDirectives.filter { it.isAllUnder }
                .mapNotNull { it.importedFqName?.asString()?.let { prefix -> "$prefix.$name" } }
        }
    }

    fun typeIdentity(reference: KtTypeReference?, seen: Set<KtTypeAlias> = emptySet()): String? {
        val type = reference?.userType() ?: return null
        return userIdentity(type, reference, seen)
    }

    fun isPlugin(reference: KtTypeReference): Boolean {
        val type = reference.userType() ?: return false
        val name = userName(type)
        val paths = paths(name, reference.containingKtFile, reference.getStrictParentOfType<KtClassOrObject>())
        val explicit = reference.containingKtFile.importDirectives
            .any { !it.isAllUnder && it.importedName?.asString() == "Plugin" }
        return type.typeArguments.size == 1 && (
            paths == listOf("org.gradle.api.Plugin") ||
                (name == "Plugin" && !explicit && paths.none { named(it).isNotEmpty() })
            )
    }

    fun isKnownBase(reference: KtTypeReference): Boolean =
        isPlugin(reference) || typeIdentity(reference) == "kotlin.Any"

    private fun expanded(reference: KtTypeReference, seen: Set<KtTypeAlias>): List<KtNamedDeclaration> {
        val type = reference.userType() ?: return emptyList()
        val matches = paths(
            userName(type),
            reference.containingKtFile,
            reference.getStrictParentOfType<KtClassOrObject>(),
        )
            .flatMap(::named)
        return matches.flatMap { declaration ->
            if (declaration is KtTypeAlias) {
                declaration.getTypeReference()?.takeUnless { declaration in seen }
                    ?.let { expanded(it, seen + declaration) }.orEmpty()
            } else {
                listOf(declaration)
            }
        }
    }

    private fun userIdentity(type: KtUserType, reference: KtTypeReference, seen: Set<KtTypeAlias>): String? {
        val name = userName(type)
        val file = reference.containingKtFile
        val parameter = generateSequence(reference.parent) { it.parent }.filterIsInstance<KtTypeParameterListOwner>()
            .flatMap { it.typeParameters }.firstOrNull { it.name == name }
        val paths = paths(name, file, reference.getStrictParentOfType<KtClassOrObject>())
        val path = parameter?.let { "<parameter:${fileScopes.getValue(file)}:${it.textOffset}>" }
            ?: paths.singleOrNull() ?: implicitType(name, file) ?: return null
        val alias = named(path).singleOrNull() as? KtTypeAlias
        val arguments = type.typeArguments.map { argument -> argument.identity { typeIdentity(it, seen) } }
        return when {
            alias != null && alias.typeParameters.isEmpty() -> aliasIdentity(alias, seen)
            arguments.any { it == null } -> null
            arguments.isEmpty() -> path
            else -> arguments.joinToString(",", "$path<", ">")
        }
    }

    private fun aliasIdentity(alias: KtTypeAlias, seen: Set<KtTypeAlias>): String? {
        val reference = alias.getTypeReference() ?: return null
        return reference.takeUnless { alias in seen || alias.typeParameters.isNotEmpty() }
            ?.let { typeIdentity(it, seen + alias) }
    }

    private fun implicitType(name: String, file: KtFile): String? = when {
        file.importDirectives.any { it.isAllUnder } -> "<scope:${fileScopes.getValue(file)}:$name>"
        name in kotlinTypes -> "kotlin.$name"
        '.' in name -> name
        else -> qualify(file.packageFqName.asString(), name)
    }

    private fun descendants(declarations: List<KtDeclaration>): List<KtDeclaration> = declarations.flatMap {
        listOf(it) + if (it is KtClassOrObject) descendants(it.declarations) else emptyList()
    }

    private companion object {
        val kotlinTypes =
            setOf("Any", "Unit", "String", "Int", "Long", "Boolean", "Double", "Float", "Char", "Byte", "Short")
    }
}

internal fun KtTypeReference.userType(): KtUserType? =
    generateSequence(typeElement) { (it as? KtNullableType)?.innerType }.lastOrNull() as? KtUserType

internal fun qualifiedName(declaration: KtNamedDeclaration): String {
    val owners = generateSequence(declaration.containingClassOrObject) { it.containingClassOrObject }
        .toList().asReversed().mapNotNull { it.name }
    val name = (owners + listOfNotNull(declaration.name)).joinToString(".")
    return qualify(declaration.containingKtFile.packageFqName.asString(), name)
}

private fun qualify(prefix: String, name: String): String = if (prefix.isEmpty()) name else "$prefix.$name"

private fun userName(type: KtUserType): String =
    generateSequence(type) { it.qualifier }.toList().asReversed().mapNotNull { it.referencedName }.joinToString(".")

private fun KtTypeProjection.identity(ofType: (KtTypeReference?) -> String?): String? =
    if (projectionKind == KtProjectionKind.STAR) "*" else ofType(typeReference)
