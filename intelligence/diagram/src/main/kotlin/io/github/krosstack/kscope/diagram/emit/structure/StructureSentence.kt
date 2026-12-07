package io.github.krosstack.kscope.diagram.emit.structure

import io.github.krosstack.kscope.diagram.DiagramKind

public enum class StructureSentence(private val sentence: (Int, DiagramKind, Int) -> String) {
    CYCLE({ _, _, _ -> "Heavy arrow: part of a dependency cycle." }),
    TEST({ _, _, _ -> "Dashed arrow: only tests need it." }),
    SELECTED({ _, kind, _ -> "Heavy border: the ${nodeUnit(kind)} you named." }),
    GROUP({ _, _, _ -> "A box with a count is a group of modules; \"kscope diagram modules NAME\" opens it." }),
    REASON({ _, _, _ -> "Dotted box: dependencies that could not be resolved, with the reason and how many." }),
    LIKELY_KEY({ _, _, _ -> "Dashed arrow: likely, not certain." }),
    SHORTCUTS({ count, _, _ ->
        counted(count, "dependency", "{follows} from other dependencies and {is} left out; --all draws {them}.")
    }),
    TEST_ONLY({ count, _, _ ->
        counted(count, "dependency", "that only tests declare {is} left out; --tests draws {them}.")
    }),
    UNRESOLVED({ count, kind, _ ->
        counted(
            count,
            if (kind == DiagramKind.MODULES) "dependency" else "link",
            "could not be resolved and {is} left out; --unresolved draws {them}.",
        )
    }),
    UNRESOLVED_LIMIT({ count, kind, _ ->
        counted(
            count,
            if (kind == DiagramKind.MODULES) "dependency" else "link",
            "could not be resolved and {is} left out.",
        )
    }),
    LIKELY({ count, _, _ ->
        counted(count, "dependency", "{is} likely, not certain; --format json says which.")
    }),
    INSIDE_GROUPS({ count, _, _ ->
        counted(count, "dependency", "inside the groups {is} not drawn; name a group to see {them}.")
    }),
    INTO_GROUP({ count, _, _ ->
        counted(count, "dependency", "from other modules into this group {is} not drawn.")
    }),
    OUT_OF_GROUP({ count, _, _ ->
        counted(count, "dependency", "from this group to other modules {is} not drawn.")
    }),
    LINK_LIMIT({ count, kind, limit ->
        counted(count, lineUnit(kind), "{is} left out by the limit of ${counted(limit, "line")} (--links).")
    }),
    CHARACTER_LIMIT({ count, kind, limit ->
        counted(count, lineUnit(kind), "{is} left out by the limit of ${counted(limit, "character")} (--characters).")
    }),
    NODES({ count, kind, lines ->
        val pronoun = if (lines == 1) "it" else "them"
        counted(count, nodeUnit(kind), "without a drawn ${lineUnit(kind)} {is} left out with $pronoun.")
    }),
    WITHOUT_NODE({ count, kind, _ ->
        counted(
            count,
            "link",
            "{has} an end that is no ${nodeUnit(kind)}:" +
                " a library, a spec file or a target of another build system.",
        )
    }),
    WITHIN_NODE({ count, kind, _ -> counted(count, "link", "{is} inside one ${nodeUnit(kind)}.") }),
    ;

    public fun text(count: Int = 0, kind: DiagramKind = DiagramKind.MODULES, limit: Int = 0): String =
        sentence(count, kind, limit)
}

private fun nodeUnit(kind: DiagramKind): String = if (kind == DiagramKind.MODULES) "module" else "repository"

private fun lineUnit(kind: DiagramKind): String = if (kind == DiagramKind.MODULES) "dependency" else "connection"
