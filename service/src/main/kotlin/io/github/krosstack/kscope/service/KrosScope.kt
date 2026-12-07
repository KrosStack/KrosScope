package io.github.krosstack.kscope.service

import io.github.krosstack.kscope.engine.ScanEngine
import io.github.krosstack.kscope.engine.UpdateReport
import io.github.krosstack.kscope.engine.WorkspaceConfig
import io.github.krosstack.kscope.engine.indexLevel
import io.github.krosstack.kscope.engine.scope.isIndexedWith
import io.github.krosstack.kscope.engine.scope.isIndexedWithout
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.retrieval.AnalysisResult
import io.github.krosstack.kscope.retrieval.GraphQueries
import io.github.krosstack.kscope.retrieval.GraphResult
import io.github.krosstack.kscope.retrieval.GraphScope
import io.github.krosstack.kscope.retrieval.ImpactResult
import io.github.krosstack.kscope.retrieval.MlMode
import io.github.krosstack.kscope.retrieval.RelatedResult
import io.github.krosstack.kscope.retrieval.RetrievalStage
import io.github.krosstack.kscope.retrieval.SymbolResult
import io.github.krosstack.kscope.retrieval.TaskRetrieval
import io.github.krosstack.kscope.semantic.store.GenerationStore
import io.github.krosstack.kscope.service.context.RankedAnalysis
import io.github.krosstack.kscope.service.freshness.ScanTimeFile
import io.github.krosstack.kscope.service.freshness.dirtyPathsAtScan
import io.github.krosstack.kscope.service.graph.ImpactClosure
import io.github.krosstack.kscope.service.graph.repositoryEntries
import io.github.krosstack.kscope.service.level.LevelInForce
import io.github.krosstack.kscope.service.registry.ExternalCheckouts
import io.github.krosstack.kscope.service.registry.RepositoryRegistry
import io.github.krosstack.kscope.service.registry.ScannedCheckouts
import io.github.krosstack.kscope.service.semantic.SemanticComponents
import io.github.krosstack.kscope.service.semantic.SemanticIndexingMode
import io.github.krosstack.kscope.service.semantic.SemanticRuntime
import io.github.krosstack.kscope.service.semantic.SemanticScanGuard
import io.github.krosstack.kscope.service.semantic.SemanticWorkspace
import io.github.krosstack.kscope.service.semantic.query.withSemanticRanking
import io.github.krosstack.kscope.service.semantic.recovery.SemanticRecovery
import io.github.krosstack.kscope.service.semantic.recovery.withSemanticNotice
import io.github.krosstack.kscope.service.settings.FreshnessReading
import io.github.krosstack.kscope.service.settings.IndexedScope
import io.github.krosstack.kscope.service.settings.SettingsFile
import io.github.krosstack.kscope.service.settings.SettingsReport
import io.github.krosstack.kscope.service.settings.SettingsSource
import io.github.krosstack.kscope.service.settings.WorkspaceSettings
import io.github.krosstack.kscope.service.trust.TrustStore
import io.github.krosstack.kscope.service.wiring.DefaultCapabilities
import io.github.krosstack.kscope.service.wiring.SelectedRegistry
import io.github.krosstack.kscope.service.wiring.TokenCountFile
import io.github.krosstack.kscope.service.wiring.ToolVersion
import io.github.krosstack.kscope.service.wiring.WorkspaceLocation
import io.github.krosstack.kscope.service.wiring.toEngine
import io.github.krosstack.kscope.service.wiring.toEntry
import io.github.krosstack.kscope.service.wiring.toScanResult
import io.github.krosstack.kscope.service.wiring.toSummary
import io.github.krosstack.kscope.service.wiring.withNotice
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.search.SearchIndex
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant

public const val DEFAULT_FRESHNESS_LIMIT_MILLIS: Long = 300

/**
 * [trustBuild] asks for level [ScanLevel.EXACT], which executes the build logic of the workspace; so does [level] when
 * it is [ScanLevel.EXACT]. Either is the user's own request for that scan. Without one, a scan keeps the level of the
 * index and deepens to what `kscope.toml` asks for, and runs the build only in a workspace that the user trusted with
 * [TrustStore]. [progress] hears which step of a scan or query runs and how far it is; it never changes a result.
 * [tokenCache] keeps the token counts of `analyze` and `context` in the index directory between runs; it never
 * changes a result either. [settings] are the settings of the workspace
 * for a caller that must not depend on a file inside it, such as a benchmark, which passes
 * [WorkspaceSettings.DEFAULTS]; when null, a scan and `info` read `kscope.toml` in the workspace root, and a query
 * reads nothing. [workerMemoryMib] sets the allowance for the optional worker processes of the whole machine, in
 * MiB; when null, it is the larger of 1 GiB and a quarter of the physical memory.
 * [semanticRecovery] shares failure limits across a server's reopenings of the same workspace;
 * null gives a new session.
 */
public data class OpenOptions(
    public val trustBuild: Boolean = false,
    public val indexDirectory: Path? = null,
    public val progress: ProgressListener = ProgressListener.NONE,
    public val tokenCache: Boolean = true,
    public val settings: WorkspaceSettings? = null,
    public val level: ScanLevel? = null,
    public val semanticIndexing: SemanticIndexingMode = SemanticIndexingMode.OFF,
    public val workerMemoryMib: Long? = null,
    public val freshnessLimitMillis: Long = DEFAULT_FRESHNESS_LIMIT_MILLIS,
    public val semanticRecovery: SemanticRecovery? = null,
) {
    init {
        require(workerMemoryMib == null || workerMemoryMib >= 1) { "workerMemoryMib must be 1 or more." }
    }
}

/** The use-case API of KrosScope for one workspace. Frontends render its serializable results. */
public class KrosScope private constructor(
    internal val engine: ScanEngine,
    location: WorkspaceLocation,
    options: OpenOptions,
    private val levels: LevelInForce,
    semanticComponents: SemanticComponents,
) : AutoCloseable {
    internal val progress: ProgressListener = options.progress
    internal val tokenCounts: TokenCountFile? =
        TokenCountFile(location.indexDirectory.resolve(TokenCountFile.FILE_NAME)).takeIf { options.tokenCache }
    internal val semanticMode: SemanticIndexingMode = options.semanticIndexing
    private val settings: SettingsSource = levels.settings
    internal val workspaceRoot: Path = location.root
    internal val externalCheckouts: ExternalCheckouts = location.externalCheckouts

    /** The level that the settings of the workspace ask for, or null when they say nothing. */
    internal val levelAskedBySettings: ScanLevel? get() = settings.requestedLevel()

    /** Whether the user stored trust for this workspace on this machine; read from the file on every call. */
    internal val workspaceTrusted: Boolean get() = settings.isTrusted()
    private val indexFile = location.indexDirectory.resolve(INDEX_FILE_NAME)
    private val indexLocation = location.indexDirectory.toString().replace('\\', '/')
    internal val memory = IndexMemory(engine, progress, indexFile, indexLocation)
    internal val indexDirectory: Path = location.indexDirectory
    internal val freshnessLimitMillis: Long = options.freshnessLimitMillis
    private val scanGuard = SemanticScanGuard(indexDirectory, engine::createIndexDirectory)
    internal val semantic = SemanticRuntime(
        indexDirectory,
        semanticComponents::open,
        semanticComponents::unavailable,
        SemanticWorkspace(::isIndexed, memory::reader, { readWorkspaceFiles() }, { memory.revision }) {
            memory.refresh().also { if (it) tokenCounts?.reload() }
        },
        options.semanticRecovery ?: SemanticRecovery(),
    )

    /**
     * Builds the index, or updates it incrementally. A rebuild discards the existing index first. A settings file
     * that is not valid fails the scan with [io.github.krosstack.kscope.service.settings.InvalidSettingsException]
     * before anything is changed. A level that is not allowed fails it with [LevelRefusedException] in the same way.
     */
    public fun scan(rebuild: Boolean = false, verify: Boolean = false): ScanResult {
        val started = Instant.now()
        settings.prepareScan()
        val (run, report) = scanGuard.exclusively {
            val decided = levels.decide({ engine.indexLevel()?.let(ScanLevel::of) }, rebuild)
            levels.fix(decided.level)
            decided to runScan(rebuild, verify)
        }
        ScanTimeFile(indexDirectory).write(started, Instant.now(), dirtyPathsAtScan())
        if (semanticMode == SemanticIndexingMode.FOREGROUND) semantic.finish()
        val result = report.toScanResult(indexLocation, memory.levelMemory.level() ?: run.level)
        val withLevel = run.notice?.let(result::withNotice) ?: result
        return withLevel.withSemanticNotice(semantic)
    }

    /**
     * Whether the workspace has a current index with files in it. Asking opens nothing and creates nothing, so a
     * workspace that was never scanned stays as it is.
     */
    public fun isIndexed(): Boolean = engine.hasIndexedFiles()

    /**
     * Summarizes the index. A workspace that was never scanned yields an empty summary with `indexed` false. The
     * settings are read from their file each time, and a file that is not valid is reported, not raised.
     */
    public fun info(): InfoResult {
        val graph = memory.storeOrNull()
            ?: return emptyInfo(indexLocation, settings.report(IndexedScope.NOT_INDEXED))
        val coverage = graph.coverage()
        val counts = engine.indexCounts()
        return InfoResult(
            toolVersion = ToolVersion.value,
            indexLocation = indexLocation,
            indexed = true,
            structure = counts.toSummary(),
            artifactsByType = coverage.artifactsByType.toSortedMap(),
            symbolsByKind = coverage.symbolsByKind.toSortedMap(),
            coverage = coverage.cells.map { it.toEntry() },
            diagnostics = counts.diagnostics,
            metricsByName = coverage.metricsByName.toSortedMap(),
            searchIndexPopulated = coverage.searchDocuments.values.sum() > 0,
            settings = settings.report(IndexedScope(true, engine::isIndexedWith, engine::isIndexedWithout)),
            repositories = graph.structure().repositoryEntries(),
            indexLevel = memory.levelMemory.level()?.wireName,
        )
    }

    /**
     * Read access to the persisted graph for clients that measure the index in process, such as the benchmark. It is
     * valid until the next rebuild or [close].
     */
    public fun graph(): GraphReader = memory.reader()

    /** The lexical index that belongs to [graph]; valid as long as the graph is. */
    public fun searchIndex(): SearchIndex = memory.searchIndex()

    public fun analyze(
        task: String,
        stage: RetrievalStage = RetrievalStage.FULL,
        includeContextEstimates: Boolean = true,
        ml: MlMode = MlMode.ON,
        within: RepositoryId? = null,
    ): AnalysisResult = rankedAnalysis(task, stage, includeContextEstimates, ml, within).result

    public fun symbol(query: String, within: RepositoryId? = null): SymbolResult {
        memory.load()
        return progress.stage(QueryStages.SEARCH) { TaskRetrieval(graph(), searchIndex()).symbol(query, within) }
    }

    public fun impact(node: String): ImpactResult {
        memory.requireIndexed()
        val narrow = progress.stage(QueryStages.IMPACT) { ImpactClosure(graph(), searchIndex()).analyze(node) }
        if (narrow != null) return narrow
        memory.load()
        return progress.stage(QueryStages.IMPACT) { TaskRetrieval(graph(), searchIndex()).impact(node) }
    }

    public fun related(node: String): RelatedResult {
        memory.load()
        return progress.stage(QueryStages.RELATED) { GraphQueries(graph()).related(node) }
    }

    public fun graphView(
        scope: GraphScope = GraphScope.MODULES,
        node: String? = null,
        depth: Int = 1,
        limit: Int = GraphQueries.DEFAULT_LIMIT,
    ): GraphResult {
        memory.load()
        return progress.stage(QueryStages.GRAPH_VIEW) { GraphQueries(graph()).graph(scope, node, depth, limit) }
    }

    override fun close() {
        try {
            semantic.close()
        } finally {
            engine.close()
        }
    }

    public companion object {
        internal const val INDEX_FILE_NAME = "index.db"

        public fun toolVersion(): String = ToolVersion.value

        /**
         * The settings of the workspace at [root] as `info` shows them, read from their file now. It opens neither the
         * workspace nor its index, so it is safe to call while a scan runs.
         */
        public fun settingsReport(root: Path): SettingsReport =
            SettingsSource(root.toAbsolutePath().normalize(), null, System::getenv).report(IndexedScope.NOT_INDEXED)

        /** The freshness settings of the workspace at [root], read from their file now; it opens nothing. */
        public fun freshnessOf(root: Path): FreshnessReading =
            SettingsFile(root.toAbsolutePath().normalize()).freshness()

        /** Opens the workspace at [root] with the default capabilities; nothing is read until a use case runs. */
        public fun open(root: Path, options: OpenOptions = OpenOptions()): KrosScope =
            open(root, options, System::getenv)

        internal fun open(
            root: Path,
            options: OpenOptions,
            environment: (String) -> String?,
            trust: TrustStore = TrustStore.ofThisMachine(environment = environment),
            semanticComponents: SemanticComponents? = null,
        ): KrosScope {
            val absoluteRoot = root.toAbsolutePath().normalize()
            val index = (options.indexDirectory ?: absoluteRoot.resolve(WorkspaceConfig.DEFAULT_INDEX_DIRECTORY))
                .toAbsolutePath().normalize()
            val settings = SettingsSource(absoluteRoot, options.settings, environment, trust)
            val levels = LevelInForce(settings, if (options.trustBuild) ScanLevel.EXACT else options.level)
            val repositories = RepositoryRegistry.ofThisMachine(environment = environment)
            val registered = { repositories.registered(absoluteRoot) }
            val external = ExternalCheckouts(
                absoluteRoot,
                repositories,
                ScannedCheckouts.ofThisMachine(environment = environment),
            )
            val config = WorkspaceConfig(
                absoluteRoot,
                index,
                scope = settings::scope,
                disabledAnalyzers = { settings.analyzers().disabledKeys() },
                level = { levels.current().inEngine },
                registered = registered,
                checkoutsAccepted = external::accepted,
                artifactFolders = { repositories.artifactFolders(absoluteRoot) },
            )
            val registry = SelectedRegistry(settings::analyzers, levels::current) { analyzers, level ->
                DefaultCapabilities.registry(index, settings::workerSettings, analyzers, level)
            }
            val engine = ScanEngine(registry::get, config, options.progress.toEngine())
            val location = WorkspaceLocation(absoluteRoot, index, external)
            val installed = semanticComponents
                ?: SemanticComponents.installed(environment, options.workerMemoryMib) { settings.componentFlags }
            return KrosScope(engine, location, options, levels, installed)
        }
    }
}

internal fun KrosScope.rankedAnalysis(
    task: String,
    stage: RetrievalStage,
    includeContextEstimates: Boolean,
    ml: MlMode,
    within: RepositoryId? = null,
): RankedAnalysis {
    memory.load()
    val revision = memory.revision
    val retrieval = TaskRetrieval(graph(), searchIndex())
    val structural = progress.stage(QueryStages.RANK) {
        retrieval.analyze(task, stage, ml, within)
    }
    val result = withSemanticRanking(structural, stage, ml, retrieval, within)
    val estimated = if (includeContextEstimates && memory.revision == revision) {
        progress.stage(QueryStages.ESTIMATE) { withContextEstimates(result, retrieval, structural) }
    } else {
        result
    }
    if (memory.revision == revision) return RankedAnalysis(estimated, structural)
    semantic.invalidate()
    val fallbackRetrieval = TaskRetrieval(graph(), searchIndex())
    val fallback = progress.stage(QueryStages.RANK) {
        fallbackRetrieval.analyze(task, stage, ml, within)
    }
    val fallbackResult = if (includeContextEstimates) {
        progress.stage(QueryStages.ESTIMATE) { withContextEstimates(fallback, fallbackRetrieval) }
    } else {
        fallback
    }
    return RankedAnalysis(fallbackResult, fallback)
}

private fun emptyInfo(indexLocation: String, settings: SettingsReport) = InfoResult(
    toolVersion = ToolVersion.value,
    indexLocation = indexLocation,
    indexed = false,
    structure = StructureSummary(0, 0, 0, 0, 0, 0),
    artifactsByType = emptyMap(),
    symbolsByKind = emptyMap(),
    coverage = emptyList(),
    diagnostics = 0,
    metricsByName = emptyMap(),
    searchIndexPopulated = false,
    settings = settings,
)

internal fun KrosScope.runScan(rebuild: Boolean, verify: Boolean): UpdateReport {
    semantic.invalidate(reset = semanticMode != SemanticIndexingMode.OFF)
    memory.forget()
    if (rebuild) {
        tokenCounts?.discard()
        if (Files.isDirectory(indexDirectory)) GenerationStore(indexDirectory).rebuild()
    }
    return (if (rebuild) engine.rebuild(verify) else engine.update(verify)).also {
        memory.forget()
        tokenCounts?.prune(engine.graph().artifacts().map { hashed -> hashed.contentHash }.toSet())
    }
}
