package io.github.krosstack.kscope.cli.diagram

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.UsageError
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.optional
import com.github.ajalt.clikt.parameters.groups.provideDelegate
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.choice
import com.github.ajalt.clikt.parameters.types.int
import com.github.ajalt.clikt.parameters.types.restrictTo
import io.github.krosstack.kscope.cli.CommandGroup
import io.github.krosstack.kscope.cli.OutputFormat
import io.github.krosstack.kscope.cli.RootOptions
import io.github.krosstack.kscope.cli.forward
import io.github.krosstack.kscope.cli.help.FormatGuide
import io.github.krosstack.kscope.cli.help.SharedOption
import io.github.krosstack.kscope.cli.resolveReading
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.flow.FlowRequest

internal class DiagramCommand : CliktCommand(name = "diagram") {
    private val common by RootOptions(SharedOption.QUERY, FormatGuide.DIAGRAM)
    private val kind by argument("KIND", help = "What to draw: modules, components or symbol.").choice(
        "modules" to DiagramKind.MODULES,
        "components" to DiagramKind.COMPONENTS,
        "symbol" to DiagramKind.SYMBOL,
    )
    private val node by argument(
        "NODE",
        help = "Where to start. For modules a path such as :core:model, a module id or a group such as core; " +
            "for components a repository name or id; for symbol a name, an id or a file location such as " +
            "path/File.kt:42, which " +
            "symbol requires. Without it, modules and components cover the whole index.",
    ).optional()
    private val depth by option(
        "--depth",
        help = "How many levels to draw. Modules and components default to 1; 0 draws NODE alone; " +
            "--depth is ignored for a group. " +
            "Symbol has no default depth limit; --depth N cuts after N levels, within the box and read limits.",
    ).int().restrictTo(0..Int.MAX_VALUE)
    private val links by option(
        "--links",
        help = "The most lines to draw for modules and components (default 300). For symbol, use --boxes.",
    ).int().restrictTo(0..Int.MAX_VALUE)
    private val tests by option("--tests", help = "Modules only: draw dependencies declared only by tests.").flag()
    private val all by option("--all", help = "Modules only: draw dependencies that other paths already give.").flag()
    private val unresolved by option(
        "--unresolved",
        help = "Modules and components only: draw unresolved dependencies as dotted lines to reason boxes.",
    ).flag()
    private val sequence by option("--sequence", help = "Symbol only: print the declaration flow as a sequence.").flag()
    private val state by option("--state", help = "Symbol only: add the state that comes back.").flag()
    private val boxes by option("--boxes", help = "Symbol only: the most boxes to draw (default 26, at least 1).")
        .int()
    private val characters by option(
        "--characters",
        help = "The most characters the Mermaid text of the diagram may have. It limits every format alike, so " +
            "comments and the closing newline count. JSON includes all structural lines within this budget.",
    ).int().restrictTo(1..Int.MAX_VALUE).default(DEFAULTS.characters)

    override val helpTags = CommandGroup.tag(CommandGroup.INSPECT)

    override fun help(context: Context) = "Draws the modules, the repositories or one symbol as a diagram.\n\n" +
        "modules draws declared dependencies from top to bottom, grouped and reduced; --tests draws test-only " +
        "dependencies, --all draws shortcuts and --unresolved draws unresolved ones. components shows how " +
        "repositories connect. JSON holds every line within the budgets. symbol shows the " +
        "whole flow of a declaration, in bands by module. Use --sequence for its sequence, --state for returning " +
        "state and --boxes to cap the picture. Types have a flowchart only. Use --format dot for Graphviz, " +
        "or --format json for programs. --characters limits the Mermaid text of every format. " +
        "Run `kscope scan` first."

    override fun helpEpilog(context: Context) = listOf(
        "Examples:",
        "  kscope diagram modules",
        "  kscope diagram modules core --tests --all --unresolved",
        "  kscope diagram components --format dot > components.dot",
        "  kscope diagram symbol KrosScope --depth 2 --format json",
    ).joinToString("\n")

    override fun run() {
        val options = resolveReading(common, defaultFormat = OutputFormat.MERMAID)
        val format = DiagramFormat.of(options.format)
        requireOptions(format)
        val symbol = if (kind == DiagramKind.SYMBOL) {
            val flow = FlowRequest(checkNotNull(node), depth = depth, withState = state)
            val form = if (sequence) DiagramForm.SEQUENCE else DiagramForm.FLOWCHART
            SymbolDiagram(flow.copy(boxes = boxes ?: flow.boxes), characters, form)
        } else {
            null
        }
        symbol?.requireSequence(this, options)
        forward(options)
        if (symbol != null) {
            symbol.run(this, options, format)
            return
        }
        val request = DiagramRequest(
            kind,
            node,
            depth ?: DEFAULTS.depth,
            links ?: DEFAULTS.links,
            characters,
            withTests = tests,
            withShortcuts = all,
            withUnresolved = unresolved,
        )
        StructureDiagram(StructureDiagram.request(request, format)).run(this, options, format)
    }

    private fun requireOptions(format: DiagramFormat) {
        requireStructureOptions()
        if ((boxes ?: 1) < 1) throw UsageError("--boxes must be at least 1.")
        if (kind == DiagramKind.SYMBOL) requireSymbolOptions(format) else requireNoSymbolOptions()
    }

    private fun requireStructureOptions() {
        val refusal = when {
            tests && kind != DiagramKind.MODULES -> "--tests is available for diagram modules only."

            all && kind != DiagramKind.MODULES -> "--all is available for diagram modules only."

            unresolved && kind == DiagramKind.SYMBOL ->
                "--unresolved is available for diagram modules and components only."

            else -> null
        }
        if (refusal != null) throw UsageError(refusal)
    }

    private fun requireNoSymbolOptions() {
        val used = listOfNotNull(
            "--sequence".takeIf { sequence },
            "--state".takeIf { state },
            "--boxes".takeIf { boxes != null },
        ).firstOrNull()
        if (used != null) throw UsageError("$used is available for diagram symbol only.")
    }

    private fun requireSymbolOptions(format: DiagramFormat) {
        requireNodeForSymbol()
        if (links != null) throw UsageError("--links is not available for symbol; use --boxes.")
        if (sequence && format == DiagramFormat.DOT) {
            throw UsageError("--sequence has no DOT form; use --format mermaid or json.")
        }
    }

    private fun requireNodeForSymbol() {
        if (kind == DiagramKind.SYMBOL && node.isNullOrBlank()) {
            throw UsageError(
                "diagram symbol needs a node: a symbol name, a symbol id or a file location such as path/File.kt:42.",
            )
        }
    }

    private companion object {
        val DEFAULTS = DiagramRequest(DiagramKind.MODULES)
    }
}
