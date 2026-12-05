package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import io.github.krosstack.kscope.spi.worker.PluginClassOutline
import io.github.krosstack.kscope.spi.worker.ScriptCall
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtFile

private const val APPLY = "apply"

/**
 * Finds the classes of a Kotlin source whose supertypes name `Plugin<...>` and reads the body of their `apply`
 * function. The functions of [index] that the body calls are inlined.
 */
internal class PluginClassOutliner(private val index: FunctionIndex) {
    private val entryPoints = PluginEntryPoint(index.symbols)

    fun outline(file: KtFile): List<PluginClassOutline> =
        pluginClasses(file.declarations, file.packageFqName.asString(), ".").mapNotNull(::outlineOf)

    private class Candidate(val declaration: KtClass, val qualifiedName: String)

    private fun pluginClasses(declarations: List<KtDeclaration>, prefix: String, separator: String): List<Candidate> =
        declarations.filterIsInstance<KtClassOrObject>().flatMap { declaration ->
            val name = declaration.name.orEmpty()
            val qualified = if (prefix.isEmpty()) name else prefix + separator + name
            val candidate = (declaration as? KtClass)?.takeIf(::implementsPlugin)?.let { Candidate(it, qualified) }
            listOfNotNull(candidate) +
                pluginClasses(declaration.declarations, qualified, "$")
        }

    private fun implementsPlugin(declaration: KtClass): Boolean {
        val supertypes = declaration.superTypeListEntries.mapNotNull { it.typeReference }
        return !declaration.isInterface() && supertypes.any(index.symbols::isPlugin)
    }

    private fun outlineOf(candidate: Candidate): PluginClassOutline {
        val file = candidate.declaration.containingKtFile
        val lines = index.lines(file)
        val range = lines.range(candidate.declaration.textRange.startOffset, candidate.declaration.textRange.endOffset)
        val function = entryPoints.find(candidate.declaration)
            ?: return PluginClassOutline(candidate.qualifiedName, emptyList(), range, listOf(APPLY))
        val target = function.namedParameters().single()
        val inliner = FunctionInliner(index)
        val scope = ReadScope(0, listOf(function), setOfNotNull(target.name, "this"), candidate.declaration)
        val reader = OutlineReader(lines, SourceForms(lines, inliner, scope))
        val statements = function.bodyBlockExpression?.statements ?: listOfNotNull(function.bodyExpression)
        val binding = valueBinding(target.name.orEmpty(), target.typeReference?.text, null, range)
        val calls: List<ScriptCall> = listOf(binding) + reader.readStatements(statements, nested = false).calls
        return PluginClassOutline(candidate.qualifiedName, calls, range, inliner.notInlined)
    }
}
