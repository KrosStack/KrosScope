package io.github.krosstack.kscope.service.map.explorer.key

internal fun pictureKinds(vararg ids: String): List<ExplorerMark> = ids.map(kindWords::getValue)

private val kindWords = listOf(
    ExplorerMark("workspace", "Workspace", "The workspace holds the indexed repositories."),
    ExplorerMark("repository", "Repository", "A repository groups its modules and files."),
    ExplorerMark("group", "Folder", "A folder groups modules that share a path."),
    ExplorerMark("module", "Module", "A module of the build: a Gradle project or the like."),
    ExplorerMark("source-set", "Source set", "A source set groups sources compiled together."),
    ExplorerMark("directory", "Directory", "A directory groups files at their recorded paths."),
    ExplorerMark("file", "File", "A file of the project."),
    ExplorerMark("root-files", "Root files", "Root files have no owning module."),
    ExplorerMark("libraries", "Libraries", "Libraries are dependencies outside the project."),
    ExplorerMark("library-group", "Library group", "A library group collects related coordinates."),
    ExplorerMark("library", "Library", "A library is a dependency outside the project."),
).associateBy { it.id }
