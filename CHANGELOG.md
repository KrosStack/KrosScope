# Changelog

All notable changes to KrosScope are recorded here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## 0.2.0 - 2026-12-05

### Upgrading

- The index format moves to version 7. An index made by an earlier version is discarded and rebuilt once by the next
  `kscope scan`, with a notice that says so. Nothing needs to be deleted by hand.
- The first scan or update also recomputes stored parts of an index (see **Rescan after upgrading** below).
- The semantic worker check on Windows needs the next release of the semantic components (see **Semantic worker on
  Windows** below).

### Added

- **Member names.** Commands that resolve a declaration accept its enclosing type or extension receiver before
  its name, such as `Greeter.greet`, when the existing name lookup finds nothing.
- **Semantic search.** Task analysis and context combine structural and semantic file rankings when the optional
  components and usable vectors are available. Analysis shows the top ten combined files, while context can also
  draw from the remaining structural matches. Analysis JSON reports `semantic.state`; text reports `Semantic
  ranking: used` or `Semantic ranking: behind N chunks` when semantic ranking was applied.
- **Optional components.** `kscope components install`, `remove`, `list` and `status` manage the `semantic` runtime
  and `semantic-model` model. Install both with `kscope components install semantic --yes` and
  `kscope components install semantic-model --yes`; downloads are checked against pinned sizes and SHA-256 hashes.
  Both support Windows x64, Linux x64, Linux aarch64 and macOS arm64. `--from <DIR_OR_ZIP>` installs the pinned
  files from a directory or a ZIP file, without network.
- **Component controls.** `[components]` in `kscope.toml` can disable a component with `semantic = false` or
  `semantic-model = false`. `KSCOPE_COMPONENTS_HOME` chooses the installation directory, and the Java property
  `kscope.components.home` takes precedence over it. Queries never download components.
- **Semantic worker checks.** Installing either semantic component tests the worker when both are installed;
  `doctor` can repeat the check. A failed check reports the cause and keeps the installed files, but installation
  exits with 1.
- **Lexical analysis.** `analyze --stage lexical` ranks word matches without structural or semantic ranking.
  The default remains `--stage full`.
- **Semantic worker memory.** `worker-memory-mib` in `service.toml` sets the memory allowance shared by semantic
  workers across kscope processes. It defaults to the larger of 1 GiB and a quarter of physical memory.
- **Diagrams.** `kscope diagram modules` draws declared dependencies from top to bottom, grouped by path.
  Production cycles have heavy arrows. Shortcuts and test-only dependencies are left out and counted;
  `--all` and `--tests` draw them. A group name opens its modules; above 40 modules, groups become counted boxes.
  `components` draws repository connections in words, with dashed lines for likely connections. Both accept
  `--unresolved` for reason boxes, put unconnected boxes together, and print keys and omissions as comments.
  Their JSON includes every eligible test-only, shortcut and unresolved line, flagged, within scope and budgets.
  `diagram symbol` draws the whole flow of a declaration in module bands, or aggregates its member flows for a type.
  `--sequence` prints declaration messages, `--state` adds returning state, and `--boxes` caps the picture (default 26).
  Symbol depth is unlimited unless `--depth` is given. Mermaid, DOT and JSON have full names and counted omissions;
  JSON includes ordered steps and has a [flow schema](docs/schemas/README.md). Sequences have no DOT or type form.
  Modules/components retain `--links`; `--characters` tries descending symbol box caps, skipping equivalent
  caps, and takes the largest that fits. It needs one walk when the request fits, at most `--boxes` walks otherwise;
  if none fits, it reports the smallest source length across all caps. A running server
  answers the same raw arguments and returns the same output as a one-shot command.
- **Code explorer.** `kscope serve --map` serves a page with a project tree, file members and pictures in tabs,
  and prints its address.
  Search by name or describe a task to find files; follow flows, ordered steps, dependencies, uses, type families
  and what a change affects. Each selection, tab and task has an address, and the page follows index updates.
  The code explorer replaces the circle map.
- **`kscope status`.** One line that says which index answers, its level, how long ago it was scanned, how far behind
  it is (every repository, its commit and its working tree, within 10 seconds, and at most 200,000 files in a folder
  that Git does not track) and whether a server runs. It reads the index file read-only and the files of Git, never
  opens the store, never starts a server and never asks one. An index of another format is named, not replaced. Exit
  code 0 for any index that can be read, also when it is behind; 1 for no index, a damaged one or another format.
  `--format json` has a schema, `docs/schemas/status.schema.json`.
- **Documentation website.** A documentation site with a start page and a getting-started guide is built from
  `docs/`, and the README is now a usage guide.
- **`processStart` in `serve.json`.** The server records the start time of its process, which `status` compares with
  the system's to tell a server from another process that has its number.

### Changed

- **Learned ranking controls.** Learned ranking is on by default for `analyze` and `context` when usable semantic
  data is available. `--no-ml` or `--ml off` keeps structural ranking, and `--no-ml` wins over `--ml on`.
  MCP `analyze` and `context` also accept a boolean `ml`; disabling ML for the MCP session overrides it. A server
  started with `--no-ml` does no semantic work and keeps that choice in its watch scans.
- **Semantic scans.** With both components installed and ML on, a scan also builds vectors and reuses unchanged
  chunks. A scan without a server finishes that work before returning; a server finishes it between requests.
  Failed or interrupted embedding keeps the previous vectors and does not fail the graph scan.
- **Semantic query limit.** A semantic query that is not answered within 10 seconds is skipped, and the analysis
  reports `semantic.state` as `worker-unavailable`.
- **Faster JSON output.** `analyze`, `context` and `info` print JSON without measuring and wrapping it for a
  terminal. Large answers spend less time preparing output.
- **Faster context packages.** Context selection reuses merged source and token counts instead of rendering and
  counting the same fragments repeatedly. The chosen source and token counts stay the same.
- **Incomplete scans exit with 4.** Scripts running `scan` (or `update`) now receive exit code 4 when the index
  holds failed units, including after a worker failure or timeout. The summary names up to 10 failed units and
  JSON lists them all in `failedUnits`; the next scan retries them. Exit 4 takes precedence over verification
  mismatch code 3, including through a running server.

- **Kotlin worker progress.** Completed files report progress at most every five seconds during declaration and
  relationship analysis. Advancing progress restarts the ten-minute silence limit, allowing slow source sets to
  finish while stalled workers still time out. The bundled client and worker now use protocol version 6.
- **A larger heap for large analysis shards.** Without an explicit heap, a Kotlin analysis worker whose shard
  analyses at least 16 MiB of source now gets 4 GiB instead of 2 GiB; the other workers keep 2 GiB, and the number of
  workers follows from the planned heaps and the free memory. Measured on a large Android app, a one-unit update of
  its largest source set took about a quarter less time at 4 GiB. `KSCOPE_WORKER_HEAP` or `resources.worker-heap-mib`
  still sets one heap for every worker; without one, `kscope info` shows the worker heap as automatic.
- **`analyze --format json` is capped.** `symbols` was every symbol with a score above 0, which made the JSON of one
  task on a large project 240 MB. It is now the top 50 symbols, the top 10 with `--detail brief` and up to 1,000 with
  `--detail full`, in ranking order. `files` follows the relevance cut-off of the text output (a score of at least 30%
  of the best, and the three best always), except that it is not cut when learned ranking is applied, and
  `--detail full` lists every scored file. `symbolsOmitted` and `filesOmitted` give how many entries were left out;
  each is present only when above 0. `--detail` is now accepted with `--format json` for `analyze`; `--sections` and
  the other commands still refuse it. The `schemaVersion` of the analysis JSON is 3; the other results keep theirs.
  The ranking behind `context`, the benchmark and the MCP tools is unchanged.
- **The skill.** It now starts with `kscope status`, says to run `kscope scan` when the index is behind, asks for
  `analyze` at `--detail standard`, and reads `context` from standard output, without a temporary file.

- **Index of a parent folder.** `info`, `analyze`, `context`, `impact`, `related`, `symbol`, `graph` and `diagram`, run without
  `--workspace` in a folder that has no index, use the index of the nearest parent folder and say so: one line on
  standard error, or the field `indexLocation` in JSON. A file argument can be typed from the current folder. A name
  that several repositories declare means the one declaration of the current repository, and the command says in one
  line that it chose it. When no index is found, the error names folders up to two levels below that have one. `scan`
  says when it makes an index in a folder that the index of a parent folder already covers.
- **Search limited to one repository.** Below a root of several repositories, `analyze` of a task, `context` and
  `symbol` run in a parent folder's index now search only the repository that holds the current folder, and the
  line on standard error says so and how to widen it (`--workspace <root>`). A repository at the workspace root is
  named as `info` lists it. In `symbol`, an id, qualified name or `path:line` outside the repository is shown with a
  line that says where it lies; a simple name that only another repository declares widens the search to the whole
  workspace, with a line that says so. A search that reaches its cap of 50,000 candidates says that the results may
  be incomplete and names `--workspace <root>`; a simple name in `symbol` is not widened when the search of the
  repository stopped at the cap without a hit. JSON adds the optional fields `narrowedTo`, `outsideNarrowing`, `widenedFrom` and `incomplete` to
  `analysis`, `context` and `symbol`. The tests, boundaries and risks of an analysis are not limited. Other commands,
  an index of one repository, a folder that belongs to no repository and `--workspace` answer as before. See ADR
  0026.
- **A shared simple name in `symbol` is narrowed first.** When several declarations in the current repository bear
  the name and others lie elsewhere, `symbol` now reports an ambiguity of the declarations inside that repository
  only, with `narrowedTo` in JSON and the limit line in text. Ids, qualified names and `path:line` are not narrowed.
- **Freshness.** `info` shows when the index was scanned and what a quick check finds behind since then. `analyze`,
  `context` and `impact` end with one line on standard error when a repository is at another commit than the scanned
  one, or when the repository of the current folder has changed files, and their JSON then has the object
  `indexFreshness`. The commit of every repository is read from the files of Git, without a process. Only the
  working tree of the repository of the current folder is compared. A scan writes its times to `.kscope/scan.json`.
  A reftable repository and a reference that the files cannot resolve are asked from Git. `packed-refs` is read up
  to the reference. An index without `scan.json` says `Index may be behind: the time of the scan is not known; the
  next scan records it.` In `analyze`, `context` and `impact` the field `indexFreshness` is absent when nothing is
  behind. A scan also records, for each Git repository, the paths that Git reports as changed or untracked, up to
  10,000. A path that was changed at the scan and is clean now (restored or reverted) counts as a change. A scan
  file without that list (also a missing one) or a list over the bound gives `Index may be behind` with its reason,
  never "not behind", also when the tree is clean. A path that is changed now and newer than the scan still makes
  the index behind; the line then says `at least` that many changed files and gives the reason.
- **Rescan after upgrading.** The first `kscope scan` or `kscope update` after this upgrade recomputes stored parts of
  an existing index: unit fingerprints (which now include repository identity and target definitions), the build
  model, Kotlin, Android, Compose, JNI, Room, SQLDelight, Wire, proto and web-bundle results, the links made from
  them, and the Git history signals. Semantic generation files and chunk records of the previous format are rejected
  and rebuilt. Linking runs once more in full. Nothing needs to be deleted by hand.
- **Helpers of convention plugins.** The static build reader follows a helper function called from a convention plugin
  only when exactly one source declaration of that name remains after argument binding, it has a source body, and the
  call provably reaches it. Before, helpers were chosen by name and argument shape, and a helper of the wrong class, an
  overload that could not take the call, or a base body instead of its override could be read as the plugin's own
  work. A call that is not followed stays an ordinary call read by its name, so `apply("...")` still counts, and the
  model gets a diagnostic that names the calls that were not read. Where an override and its base are both candidates,
  the call is reported as unread instead of choosing one. Through an explicit receiver (`this.setup(target)`), only
  an extension function is reached, never an unrelated top-level function.
- **Computed build values.** A value that a build script computes is reported as unresolved instead of as the exact
  value it starts with: a version-catalog accessor followed by a computation, a computed directory of `fileTree`, a
  `fileTree` block whose filters stand inside a conditional, loop, `try` or `switch` or that holds any other statement
  the reader does not model, and a computed override of a Compose resources setting or of an Android `namespace`,
  `compileSdk` or build feature. Only `get()`, `getOrNull()`, `asProvider()`, `orNull`, `pluginId` and a conversion to
  a number or a string keep a catalog value exact. Consumers then give no exact value and no default, name the setting
  in one diagnostic, and a later literal assignment resolves it again. A Compose module with computed resource
  settings gets a note and no `Res` class. When an inlined helper assignment and a setter call of the same setting
  disagree, the setting is unresolved.
- **Variant-scoped dependency edges.** A class that a dependency reaches only through `debugImplementation` is no
  longer bound from a release source set of the consumer. Where the model cannot prove which variant a consumer sees
  (flavored modules, unrecorded dimensions), the edge is followed as before. A dependency that another module declares
  for its own tests is not followed; test fixtures are.
- **Conditional dependencies.** A dependency declared inside a conditional, loop or `try` of a build script, or after
  a `return` or `throw` in its block, is an edge with the attribute `conditional` = `true` and at most heuristic
  certainty, in Groovy and in Kotlin scripts. Unconditional declarations are unchanged.
- **Cleared source directories.** A source kind that a build script clears (`java.setSrcDirs(emptyList<String>())`,
  `kotlin.srcDirs = []`) no longer gets its conventional `src/<set>/<kind>` root back from the static reader. A
  clearing under a condition, in a filtered or indirect source-set form, or next to a directory operation the reader
  cannot read changes nothing and gives the warning `gradle.static.source-directories-unresolved`.
- **Defaults of inlined build helpers.** A convention helper called without an argument whose parameter has a literal
  default (a plain string, a number, `true`, `false` or `null`) is inlined with that value, also when the default is
  declared on the base of an override, so `add("implementation", notation)` with a default notation is read.
- **Variant of a fact.** A fact of a source set that belongs to exactly one variant names that variant in its scope;
  facts of source sets shared by several variants keep no variant.
- **Classpath digests and failure reasons.** A compile classpath entry, and every archive looked up in a registered
  artifact folder, is identified by the SHA-256 of its content instead of its size and modification time, so a file
  replaced by other content of the same size is noticed. Every scan reads every classpath entry. In `scan --format
  json`, `failedUnits[].reasons` lists the sorted, distinct reason codes of the stored errors of a failed unit; a unit
  stored by an earlier version without an error reports `engine.retry.reason-unavailable` with a warning. Only
  producers and synthesizers are retried, and linkers downstream of a recovered unit run again.
- **Web bundle output.** When the default export of a bundler config is an identifier, it resolves to its declaration,
  not to the first `defineConfig(` call of the file. A script that holds only the `defineConfig` import, literal
  `const` declarations and `export default <name>` is read this way. In any other script a `defineConfig(` call counts
  only among the arguments of the exported expression. A config that declares its object before the export and fits
  neither form now reports a computed output, where it used to report the object of the first call. Source maps are
  read only as version 3, and a ternary operand before a colon is no longer taken for a property.
- **Context packages.** Merged fragments of one file keep the strongest role (edit, boundary, test, read) and every
  evidence note, at every budget. The serialized package can therefore differ from earlier versions at the legacy
  budgets; token totals do not. Every source read of the context path stops at 2 MiB: a larger file is omitted as
  oversized and an unreadable one as unreadable, and neither is quoted in part.
- **Resource linking on update.** An update links Android resources only when a unit the resource linker reads has
  changed, so an edit of only Kotlin or Java sources skips it. The index equals a rebuild either way. A unit that
  keeps failing on the same input leaves linkers current; one that fails again on other input counts as a change.
- **Semantic worker on Windows.** The worker checks the Microsoft C++ runtime that its JDK brought before ONNX Runtime
  loads, and an unusable one stops the start with a message that names the JDK and the remedy, instead of a native
  crash. `doctor` and the install check report it. A worker that failed to start is not started again until a scan with
  ML on or a restart of the server; `serve --status` and `status` show the cause. JVM crash logs of the worker go to a
  kscope directory outside the workspace, and the five newest are kept. The check reaches an installed worker with the
  next release of the semantic components.
- **SQLDelight result certainty.** Every set-operation result (`UNION` and the others) is heuristic, and each plain
  `SELECT` branch uses its own scope. A common table expression no longer borrows the type of a physical table it
  shadows, and a subquery in `FROM` is an unsupported source: a star over it has an unknown shape, so no truncated row
  or mapper is generated. A function keeps the uncertainty of an argument it cannot model, and an ordinary cast keeps
  its target type (`CAST(1 AS INTEGER)` is `Long?`).
- **Benchmark harness runs.** The agent benchmark (`agent-run`) runs every command it starts inside a container (a
  Windows job object, or a process group from a small supervisor on Unix), so cleanup ends detached descendants too.
  A command that finished keeps its exit status, and one that did not has none. A launch, cleanup or global-timeout failure marks the run
  FAILED, stays out of the task pass rate and is retried on resume. Programs are resolved once from the harness's
  `PATH`, never from the working directory. A shortened `@JvmOverloads` address resolves only to an overload that
  Kotlin generates, which needs the new parameter-default facts of this release. Gold paths outside the workspace
  earn no credit through a matching suffix, and timing includes preparation.

### Fixed

- **Build model.** The cached tooling model also tracks applied Groovy scripts, implicit `buildSrc` builds and every
  inventoried build-logic file by content. Android configuration blocks are processed in execution order, the last
  `buildFeatures` block that assigns a feature decides, and filter patterns count only when they are literals or
  standard collection factories. `includeBuild` names a build only for a complete constant string. Comments between
  `files(...)` arguments no longer drop both dependencies. Unit tests belong to release variants too, and inferred
  publications stay heuristic. A `kapt`, `ksp` or `annotationProcessor` dependency is no longer visible to compilation
  but still shown with the build.
- **Convention plugin hierarchies.** A helper lookup visits each class of a plugin's hierarchy once, so interfaces
  that share ancestors no longer exhaust the worker's memory or stall a scan, and a plugin declared as
  `Plugin<Box<*>>` no longer loses its `apply` body.
- **Links that leave the workspace.** The build reader and the semantic store no longer read, write or delete through
  a symbolic link or junction that points outside the workspace.
- **Android linking.** Inside one module, a class or resource in a source set that shares no variant with the consumer
  is not bound, and production code does not see the test source sets of its module. Flavor ties follow the
  source-set precedence of the variant. `Parcelable` matching, resource and AIDL lookup respect repository, source-set
  and variant boundaries. Style items produce attribute references, generated binding classes implement `ViewBinding`,
  and each method of a binding class (`inflate`, `bind`, `getRoot`) is generated from the layout like the class.
  Resource ranges end at the exclusive end of their content, and ranges on the first line of a file that starts with a
  byte order mark no longer sit one column early.
- **Unreadable input.** An unreadable resource file, manifest, `gradle.properties`, layout or Compose resource
  definition no longer gives a successful, silently incomplete result. The module keeps the last good R, binding or
  resource class, the unit is listed in `failedUnits` with the cause, and the next update retries it; after recovery the
  index equals a rebuild. A missing file is not a failure. Diagnostics for unreadable files name the path inside the
  repository, not an absolute one.
- **JNI.** Parameter descriptors come from the types the Java and Kotlin analyzers resolved, so a workspace class
  named `List` or `String` is not mistaken for the platform class; a method whose types are not established gets no
  exact binding and no guessed long name. Module preference runs before short or long name precedence. Descriptors
  handle annotations, arrays, nested platform classes and type aliases. Only an unambiguous `kotlin.jvm.JvmName`
  renames a native method, and a top-level Kotlin function has an unknown owner instead of a guessed one. Java octal
  escapes and text blocks, raw strings with non-ASCII template names, CMake line continuations and bracket arguments,
  and the source range of a Cargo library name are read as their languages define them. A cut name gives a note, not a
  link by its prefix.
- **Kotlin and history analysis.** The subject of a test is chosen among reached symbols and is exact only for the same
  symbol or related `expect` and `actual` declarations. Guessed dependencies stay heuristic, and annotations with the
  same simple name keep their arguments apart. Compound assignment distinguishes mutation from reassignment, and Java
  library methods use Java declaration identities. A source deleted after planning is reported missing, and an
  artifact that changed after the inventory is not outlined under the old hash. Git history uses the captured
  revision, handles file names with a space or a record separator, and treats a missing Git executable or a failing
  `git log` as a retried error, while a repository without history is only a note.
- **Room and schema files.** A Room query is matched only with entities of the databases that own its DAO, its tables
  are read from parsed SQL (not from strings and comments), and a query cut by the analyzer gives a note instead of
  links from its prefix. SQLDelight tables and queries keep their database identity, and a file with no known database
  is not linked against any. In SQLDelight, an aliased table no longer matches its physical name, columns merged by
  `USING` or `NATURAL` are expanded once, table-level primary key names compare case-insensitively, and a statement that
  writes a table keeps the reads of a same-named table. A proto type resolves in its declaring file first, then in the
  inputs of its module. OpenAPI reference chains are followed to the concrete component, with nullability kept.
- **Impact, context and diagrams.** Module impact includes the files the module owns, and an affected set that is
  empty with unresolved relationships reports incomplete analysis instead of no impact. Impact certainty follows the
  weakest edge of each production path. Semantic context keeps the requested repository scope, and a boundary promoted
  twice keeps its edit role. Follow-up commands after `analyze` on one of several overloads carry the exact location,
  and callers with identical labels from different repositories or source sets show them. Diagram names keep receivers
  (`String.read`), decode escaped parameter types, and give JNI and generated groups their roles and proofs.
- **Scan and index freshness.** A scan that leaves failed units, or whose verification finds differences, is recorded
  as such in the scan record, not as a successful one. Edits below an ignored output directory that a detector declares
  change the workspace stamp. Scan trust and level decisions run under the scan lock, and the first scan is fenced across
  processes. A directory whose listing is denied no longer counts as completely inspected, a Git executable that failed
  to start once is tried again, and a symlink at the root of an archive directory is not followed into another repository.
- **Server and service.** Request heads of the status page have a total deadline of five seconds and a limit of
  32 KiB, and a stalled component download times out. Service install and uninstall are serialized, a denied or
  unreadable Windows registry entry is no longer reported as absent, and a refused stop is no longer reported as
  stopped. A clone made for a refused repository registration is removed, and when that fails the error names the
  cause, the directory and the need to delete it before the next attempt.
- **Installers.** Both installers keep a backup of the previous installation until replacement succeeds, also when the
  installation path ends in a separator, and `install.sh` escapes the bin directory in the shell startup file for POSIX
  shells and fish.
- **Diagrams count what they leave out.** `kscope diagram modules` and `kscope diagram components` dropped every link
  with an end that is no module or repository (a library, a spec file, a target of another build system) and every
  link inside one module or repository, and reported that nothing was left out. A components diagram of a single
  repository was empty without a reason. Both kinds of link are now counted: in the total of the title, in the line
  of omitted links, and in JSON as `withoutNode` and `withinNode`.
- **Choosing between declarations with one name.** When a name matches several declarations, the table of candidates
  printed a symbol id of up to 200 characters as the value to pass. It now prints `path:line` wherever that leads back
  to exactly one declaration, and the symbol id otherwise. The analyze card lists its other declarations the same way.
- **Java visibility.** Java references and package imports resolve only within the modules and libraries their
  module can see. Unrelated modules sharing a worker no longer make hidden declarations appear resolved.
- **Linux worker errors.** A stopped semantic worker keeps its last error lines in the reported failure instead
  of losing the cause when its error stream closes.
- **Links after a failed scan.** Links are recomputed when a failed unit is retried successfully. An existing
  index with stale links is corrected by the next scan.
- **SQLDelight databases.** With several databases, query files are assigned by configured source directory or an
  unambiguous database directory name. Files with no clear owner are left unassigned instead of going to the first
  database.
- **SQLDelight generated names.** Shared row classes, queries classes and database properties no longer stop a
  scan with duplicate symbols. Repeated query labels are reported, and SQLite integer functions such as
  `last_insert_rowid()` return non-null `Long` values without a duplicate row class.
- **View binding for flavors.** Bindings belong to the source set of their layout. Flavors with the same layout
  name no longer produce duplicate symbols, and each flavor resolves its own binding.
- **Proto names.** A `oneof` and a field with the same name no longer produce the same symbol and stop the scan.
- **Duplicate Kotlin declarations.** A settings file that includes its own root project no longer indexes the
  root's declarations twice.
- **Version catalog names.** Entries in different catalog files remain distinct even when builds use the same
  catalog name and alias. A shared catalog file still declares each entry once.
- **Generated-code certainty.** Links from a schema to generated code preserve uncertain types as heuristic
  instead of reporting them as exact.
- **JSON strings.** A Unicode line separator inside a JSON string is preserved instead of being changed into an
  unescaped newline.
- **Background service.** `kscope service start` detaches from its launching console on Windows. On Linux and
  macOS it uses a separate session when `setsid` is available, or redirects its streams otherwise.
- **Line counts of binary files.** An image, a font, an archive or any other file that holds a NUL byte was counted
  in lines by its newline bytes, which inflated every sum of lines in a project with binary assets. Such a file now
  has 0 lines. Text that starts with a UTF-16 or UTF-32 byte-order mark is counted in the code units of its
  encoding. An index made before this fix gets the corrected counts with its next `kscope scan` or `kscope update`.

## 0.1.0 - 2026-10-25

First release.

### Added

- **Index.** `kscope scan` builds a graph from Kotlin and Java sources, Gradle files, Android resources and manifests,
  AIDL, proto, SQLDelight, Room and JNI declarations, plus a text search index and signals from Git history. Scans are
  incremental, and `--verify` checks the result against a clean rebuild. Three levels: `syntax`, `resolved` and `exact`.
- **Questions.** `analyze` ranks the files, modules and tests of a task or describes one name, `context` compiles
  source within a token budget, and `info`, `symbol`, `impact`, `related` and `graph` inspect the index.
- **Output.** Text, JSON with published [schemas](docs/schemas/README.md), Markdown and Graphviz DOT, with `--detail`
  and `--sections` to control how much is printed.
- **Several repositories.** Checkouts side by side, or registered with `kscope workspace add`, are indexed together
  and linked through Maven coordinates, JAR and AAR files, native libraries, specs and web bundles.
- **Always ready.** `kscope serve`, with `--watch` and a browser `--map`; `kscope service`, which keeps several
  workspaces ready in the background and can start with your session.
- **Coding agents.** `kscope mcp` offers the commands as tools, and `kscope skill` installs a skill that teaches agents
  to use them.
- **Settings and safety.** `kscope.toml` per workspace; `kscope trust` for what may run a workspace's build.
- **Distribution.** Installers for macOS, Linux and Windows, and release workflows that publish archives with their
  SHA-256 sums.
- **Evidence.** 23 relationship classes scored against gold data, and benchmarks on real repositories with
  [published results](docs/benchmarks/README.md).
