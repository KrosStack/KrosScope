package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.HelperInheritance
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.SourceSymbols
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtDestructuringDeclarationEntry
import org.jetbrains.kotlin.psi.KtFunctionLiteral
import org.jetbrains.kotlin.psi.KtFunctionType
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtNullableType
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtTypeAlias
import org.jetbrains.kotlin.psi.KtTypeReference
import org.jetbrains.kotlin.psi.KtUserType
import org.jetbrains.kotlin.psi.psiUtil.getStrictParentOfType

internal class CallableDeclarations(
    private val symbols: SourceSymbols,
    private val inheritance: HelperInheritance,
    private val invokes: List<KtNamedFunction>,
    private val accessible: (KtDeclaration) -> Boolean,
) {
    fun accepts(declaration: KtNamedDeclaration, binding: CallBinding): Boolean = when (declaration) {
        is KtNamedFunction -> binding.bind(declaration, inheritance.defaults(declaration).keys) != null

        is KtClass -> acceptsConstructor(declaration, binding)

        is KtProperty -> invokes.any { binding.bind(it, inheritance.defaults(it).keys) != null } ||
            acceptsProperty(declaration, binding)

        is KtParameter -> invokes.any { binding.bind(it, inheritance.defaults(it).keys) != null } ||
            acceptsType(declaration.typeReference, binding, emptySet())

        is KtFunctionLiteral, is KtDestructuringDeclarationEntry -> true

        else -> false
    }

    private fun acceptsConstructor(declaration: KtClass, binding: CallBinding): Boolean {
        if (!instantiable(declaration)) return false
        val constructors = listOfNotNull(declaration.primaryConstructor) + declaration.secondaryConstructors
        return if (constructors.isEmpty()) {
            binding.bind(emptyList(), declaration.typeParameters.size) != null
        } else {
            constructors.filter(accessible).any {
                binding.bind(it.valueParameters, declaration.typeParameters.size) != null
            }
        }
    }

    private fun instantiable(declaration: KtClass): Boolean = !declaration.isInterface() && !declaration.isEnum() &&
        !declaration.hasModifier(KtTokens.ABSTRACT_KEYWORD) && !declaration.hasModifier(KtTokens.SEALED_KEYWORD)

    private fun acceptsProperty(declaration: KtProperty, binding: CallBinding): Boolean =
        if (declaration.typeReference == null && declaration.initializer is KtLambdaExpression) {
            binding.bind((declaration.initializer as KtLambdaExpression).valueParameters, 0) != null
        } else {
            acceptsType(declaration.typeReference, binding, emptySet())
        }

    private fun acceptsType(reference: KtTypeReference?, binding: CallBinding, seen: Set<KtTypeAlias>): Boolean {
        if (reference == null) return true
        val type = generateSequence(reference.typeElement) { (it as? KtNullableType)?.innerType }.lastOrNull()
        return when (type) {
            is KtFunctionType -> binding.bind(type) != null
            is KtUserType -> acceptsUserType(type, reference, binding, seen)
            else -> true
        }
    }

    private fun acceptsUserType(
        type: KtUserType,
        reference: KtTypeReference,
        binding: CallBinding,
        seen: Set<KtTypeAlias>,
    ): Boolean {
        val identity = symbols.typeIdentity(reference)
        val aliases = symbols.paths(
            type.text.substringBefore('<'),
            reference.containingKtFile,
            reference.getStrictParentOfType<KtClassOrObject>(),
        ).flatMap(symbols::named).filterIsInstance<KtTypeAlias>()
        return when {
            identity in noncallableTypes -> false
            aliases.isNotEmpty() -> aliases.any { it in seen || acceptsType(it.getTypeReference(), binding, seen + it) }
            else -> acceptsOwner(reference, binding)
        }
    }

    private fun acceptsOwner(reference: KtTypeReference, binding: CallBinding): Boolean {
        val owners = symbols.classes(reference)
        return owners.isEmpty() || owners.any { owner ->
            inheritance.opaque(owner) || inheritance.named(owner, "invoke").filterIsInstance<KtNamedFunction>()
                .filter(accessible)
                .filter(::mayBeOperator)
                .any { binding.bind(it, inheritance.defaults(it).keys) != null }
        }
    }

    private companion object {
        val noncallableTypes = setOf(
            "kotlin.Any", "kotlin.Unit", "kotlin.String", "kotlin.Int", "kotlin.Long", "kotlin.Boolean",
            "kotlin.Double", "kotlin.Float", "kotlin.Char", "kotlin.Byte", "kotlin.Short", "kotlin.Nothing",
        )
    }
}

/** An override inherits `operator` from the declaration it overrides without repeating the modifier. */
internal fun mayBeOperator(function: KtNamedFunction): Boolean =
    function.hasModifier(KtTokens.OPERATOR_KEYWORD) || function.hasModifier(KtTokens.OVERRIDE_KEYWORD)
