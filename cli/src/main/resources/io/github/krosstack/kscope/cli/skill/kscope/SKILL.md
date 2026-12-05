---
name: kscope
description: Navigates Kotlin, Android and Kotlin Multiplatform Gradle codebases with the kscope command-line tool (KrosScope). Use it when the user mentions kscope or KrosScope. Also use it before non-trivial work in a large, multi-module or unfamiliar Kotlin, Android or KMP project, to find where a change or a bug fix goes, to gather the code to read within a token budget, to see what a change affects, or to pick the tests to run. Not for an edit in a file the user already pointed to, build or Gradle errors, or Kotlin questions outside a project.
---

# kscope

`kscope` indexes a Kotlin, Android or Kotlin Multiplatform Gradle workspace on this machine and answers questions
from that index. It tells you which files a task touches, what to read, what a change affects and which tests
cover it. At its default level it runs nothing from the project and sends nothing anywhere. This skill came with
kscope {{kscope-version}}; when `kscope --version` differs, `kscope <command> --help` is the authority.

## When to use it

- **The user mentions kscope or KrosScope.** Use it for the request, and say which commands you ran.
- **Before changing code you do not know well.** This is most useful in a large or multi-module project. Run
  `analyze` to find where the change goes and which tests to run, before opening files one by one.
- **Before changing something widely used**, such as a public class, an interface or a data model. Run `impact`
  to see what else the change can affect.
- **When you need the relevant source in one piece,** within a token budget. Run `context`.
- **When the project uses something built in another repository**, such as a library, a native library, a web
  bundle or a shared API spec. If that repository is on the disk, or the user gives its Git URL, offer to register
  it with `kscope workspace add`, then run `kscope scan`. Its files then answer with the project's own. Run
  `kscope workspace list` to see what is registered already. See "Several repositories".

Skip it, and the first call below, for an edit in a file you already know or that the user named. The project's
own pilots on small tasks found no gain over reading the files directly.

## First call

1. **Run `kscope status`.** It reads the index without replacing it and starts no server. If the command is not found, see
   "Not installed". Read the line:
   - `kscope: no index in <dir>; run kscope scan`: there is no index yet. Find the workspace root first.
     - **With an index:** the directory that holds the `.kscope` folder.
     - **Without one:** the directory with `settings.gradle.kts` or `settings.gradle`. For several repositories side
       by side, it is their common parent.
     - Run `scan` there, or pass `--workspace DIR`. Scanning a subdirectory of an indexed workspace makes a
       second, separate index.
     - `kscope info --structure` describes a directory without needing an index.
     - Then run `kscope scan`. The first scan of a large project can take several minutes: say so, and run it in
       the background if your environment allows long commands. Later scans are incremental.
   - `index <dir>/.kscope; level resolved; ...; up to date (N repositories)`: nothing was found behind. Read any
     `not checked` counts before relying on it.
   - `behind: ...`: a repository is at another commit, or working trees changed, since the scan. See "Keep the
     index current".
   - `not checked: <reason>`: the check could not compare. Treat the index as possibly behind.
   - `is of another format` or `cannot be read`: run `kscope scan` for another format, `kscope scan --rebuild` for
     an index that cannot be read.
   - **Read the level.** `syntax` has no references resolved; `exact` came from the project's own build. If the
     level is `exact` and the workspace is trusted, a plain `kscope scan` runs the project's Gradle build. Ask the
     user before scanning.
   - **Read the line, not the exit code.** A behind or unchecked index exits with 0. Exit 1 means there is no
     index, or it is damaged or of another format. Exit 2 means a usage error.
2. **Check what the index holds** with `kscope info` when you need the counts, the settings or the trust line.

`kscope status --format json` gives fields; `--format markdown` keeps the text line. Without a readable index,
JSON has `indexed: false`, the explanation goes to standard error, and the exit code is 1.

## Not installed

If the first call, `kscope status`, fails with command not found, tell the user. Do not install software unless they ask.

- **macOS or Linux:** `curl -fsSL https://raw.githubusercontent.com/KrosStack/KrosScope/main/install.sh | sh`
- **Windows PowerShell:** `irm https://raw.githubusercontent.com/KrosStack/KrosScope/main/install.ps1 | iex`

## Keep the index current

Answers come from the last scan.

- **Refresh before you ask.** When `kscope status` says `behind`, or you or the user edited code since the last scan,
  run `kscope scan` before you rely on an answer. It is incremental. At level `exact`, ask the user first.
- **A scan that exits with 4 left the index incomplete.** Read the `Failed` summary (up to 10 named units), or all
  `failedUnits` in JSON, for each producer and owner. The next scan retries them. Do not treat a partial index as
  complete or trust answers about those units. Exit 0 means the scan completed without failed units or a verification
  mismatch; 3 means `--verify` found a difference. Exit 4 takes precedence over 3, even when verification matches.
- **With `kscope serve --watch` running,** it rescans changes by itself. Read its freshness warning while it catches
  up; do not assume that a running watcher has finished. See "Many questions in a row".
- `analyze`, `context` and `impact` also end with `Index is behind: ...` on standard error when a repository is at
  another commit, or when files of the repository of the current folder changed since the scan. The other commands
  do not make that quick check. `Index may be behind: ...` means the check could not establish freshness.
  JSON uses `indexFreshness` instead of the line; read its `state`, `changedFiles` and `reason`. A changed-file
  count with a reason is a lower bound. Run `scan` in the index's workspace to refresh it.

If something fails in a way you do not understand, run `kscope doctor`. It checks the JDK (17 or newer), the
analysis worker, Git, the Android SDK and the index.

## Workflow for a task

1. **Find where it goes.** A task, in the user's words, goes to `analyze`. A name goes to `symbol`.
   ```
   kscope analyze "<the task, in the user's words>"
   kscope symbol <Name>
   ```
   - Use the default detail, `standard`, for the files, tests, scope and context size. When semantic ranking is
     applied, `Ranked files` shows the combined top ten instead of separate edit, read and document lists.
     `--detail brief` shows only the best five and hides the sections you need.
   - **Read the headline's last words.**
     - `one clear match`: the ranking is confident.
     - `several close candidates`: the top files score near each other. Read the leading candidates before
       choosing where to edit.
     - `no strong match`: rephrase the task with the project's own words, such as class, screen or feature names,
       or look up a name with `kscope symbol`.
   - **Open the files to edit first,** then the files to read as you need them. With `Ranked files`, start at the top.
2. **Read the source in one piece** when you would otherwise open many files:
   ```
   kscope context "<the same task>" --budget 8000 --format markdown
   ```
   - The package goes to standard output. Read it there; no temporary file is needed.
   - Use the budget the user gave. Otherwise choose one that fits your context; 4000 to 16000 suits most tasks.
     If your environment cuts long output, lower the budget.
   - Below 8000 tokens the package is raw source in rank order. From 8000 it also has signatures, outlines and
     the code at module boundaries.
3. **Check what a change affects** before changing a signature or a shared type, and again after editing:
   ```
   kscope impact <file, path:line, Name or :module>
   ```
   - It lists the affected files and modules, nearest first, and the tests that cover them.
   - When a name matches several declarations, it exits with 2 and prints `name / pass this to choose it`.
     Pass a value exactly as printed (in single quotes when it holds spaces): `path:line`, written for the folder you
     are in, when typing it there selects just that declaration, otherwise its symbol id. Shared lines, missing locations and paths that need a repository
     directory keep the id. A narrowed name search also checks the location against the original resolver.
     `symbol`, `impact`, `related`, `diagram symbol`, the analyze card and served commands share this table.
     JSON candidates remain symbol ids.
4. **Run the tests it names.** `Tests to run` lists test files. Run them with the project's own test tasks, for
   example `./gradlew :module:test --tests 'ClassName'`.
5. **Look up one thing:**
   - `kscope analyze <Name>`: a card with the declaration, what it depends on, what refers to it, its tests and
     its impact. A file path or `path:line` works too. A member accepts its enclosing type or extension receiver
     before its name, such as `Greeter.greet`.
   - `kscope symbol <Name>`: the declarations matching a name.
   - `kscope related <node>`: the closest collaborators, even ones that share no words with it.
   - `kscope graph`: how modules depend on each other. Add `--scope neighborhood --node <node>` for one node's
     surroundings.
   - Use `kscope diagram modules [NODE]` to see the declared module dependencies relevant to a change, grouped
     by path from top to bottom, with cycles marked and shortcuts left out. `NODE` can open a module's neighbourhood
     or a group such as `core` or `:core`; groups ignore depth. Above 40 modules, groups become counted boxes.
     Add `--tests` for test-only lines, `--all` for shortcuts, or `--unresolved` for reason boxes.
   - Use `kscope diagram components [NODE]` to see how repositories connect through dependencies and bindings,
     with words on each line and dashed lines for likely connections. `NODE` is a repository name or id.
     Add `--unresolved` for unresolved links. `--tests` and `--all` are modules-only.
     Both commands accept `--links N` (default 300), `--depth N` (default 1 for a module or repository) and
     `--characters N` (default 40,000). The Mermaid source, including comments and its closing newline, sets the
     character budget for every format. Comment lines after the picture hold the key and the nonzero counts.
     Boxes without lines stand together when other boxes have lines; otherwise boxes keep their groups. `--format json` holds every eligible test-only, shortcut and unresolved line within the selected
     scope, grouping and budgets, even without these options. The options change no JSON bytes. Missing `isTest`,
     `isShortcut` and `isCycle` flags mean false. Use `--format dot` for Graphviz.
   - `kscope diagram symbol <Name>`: the whole declaration flow, in module bands, or aggregated type flows.
     Titles start with `Flow of` or `Sequence of`, with singular/plural cut counts. Shape-first keys use role words
     such as `rounded box = UI function`. Outside names have a dashed border and a plain ownership line.
     Native bindings read `implemented natively by`; spec-to-route arrows read `served by`. A sequence file
     participant uses the function name when it holds one flow declaration, otherwise the file name.
     Participants use the walk's stable home identities, kinds, bands and declaring types; class homes start with the simple name.
     Equal labels repeatedly add the first differing qualifier, retaining earlier additions: types try band, enclosing
     types, package, repository; single-declaration files try band, file name, folder, repository; other files try band,
     folder, repository; generators try band, repository.
     When no remaining qualifier differs, number the group in first-appearance order from the second member:
     `Fake`, `Fake (2)`, `Fake (3)`; keep numbers inside existing parentheses, as in `Fake (:core:data, 2)`.
     Enclosing types precede the name; other additions share comma-separated parentheses, as in `read (Actions.kt, src)`.
     Sequence message keys say
     `solid message` or `dashed message`.
     Use `--sequence` to follow call-site messages between classes/files; types have a flowchart only. Add `--state`
     for returning state, `--boxes N` to cap the picture or `--depth N` to stop after N levels. There is no default
     symbol depth limit. JSON includes the flow and its ordered steps even with `--sequence`; DOT has no sequence form.
     `--links` is only for modules and components. `--characters` tries descending box caps and takes the largest
     that fits, skipping equivalent caps when fewer boxes are drawn. A fitting request needs one walk; at most `--boxes` walks are needed. If no cap fits, it reports
     the smallest source length across all caps. Omission text makes lengths nonmonotone, so binary search is invalid.
   - **Diagram output.** Mermaid is the default; only `mermaid`, `dot` and `json` are accepted formats.
     No match exits with 0 (JSON has empty `candidates`); unsupported selections, invalid options and a character
     budget too small for a picture exit with 2.

## Several repositories

- **Use a parent index.** Without `--workspace`, read commands use the nearest usable parent index if the current
  folder has none. Read the standard-error note or JSON `indexLocation` to see which workspace answered.
  Paths in answers are relative to that workspace; a file argument can still be typed from the current folder.
- **Read the search limit.** In a parent index holding several repositories, task `analyze`, `context` and `symbol`
  search the repository of the current folder. The note or JSON `narrowedTo` names it. To search every repository:
  `kscope analyze "<task>" --workspace <root>`.
  An own index or explicit `--workspace` does not narrow. A registered checkout outside the workspace needs
  `--workspace <root>`; walking its parents cannot find that index.
- **Read exceptions.** `symbol` can show an explicitly named declaration outside the limit (`outsideNarrowing`),
  or widen a simple-name search with no local match (`widenedFrom`). `incomplete: true` means the candidate cap
  was reached; an empty result then does not prove absence. `impact`, `related`, `graph`, name cards and the
  tests, boundaries and risks of task analysis can still reach other repositories.
- **Register one.** `kscope workspace add <path or Git URL>` registers a repository from elsewhere on the disk, then
  `kscope scan` indexes it. A URL is cloned first, beside the workspace root or into `--dir`, at `--ref` when
  given; `--name` sets the name. `kscope workspace list` shows what is registered. `kscope workspace remove <name>`
  forgets one and keeps its checkout. None of these builds anything. Do them only when the user asks or agrees.
- **Paths.** A file of a registered repository prints as `<name>/<path in it>`. Pass that workspace path to
  `impact`, `related` and `analyze`.
- **What is linked across repositories:**
  - **Maven coordinates.** A module that depends on coordinates that a module of another repository publishes.
  - **JAR files.** A `files(...)` or `fileTree(...)` dependency on a JAR, and the module of another repository that
    builds a JAR of that name.
  - **Native libraries.** `System.loadLibrary`, `System.load` or JNA `Native.load`, and the CMake, Cargo or
    ndk-build target that builds the library. Kotlin `external` and Java `native` declarations, and their `Java_`
    functions in C, C++ or Rust.
  - **Specs.** An OpenAPI Generator `inputSpec` or a Wire `sourcePath`, and the spec it names; code generated from
    it, and the operations, schemas and messages it stands for; an OpenAPI operation and the Ktor route that
    implements it.
  - **Web bundles.** A Gradle copy task (`Copy`, `Sync`, `processResources`) and the Vite, webpack, Rollup or
    Kotlin/JS or Wasm project that builds the files it copies; a file of the bundle and the source it came from.
- **What the answers look like.** `impact`, `related`, `analyze` and `context` follow these links, so a change to a
  library, a native function, a spec or a web source lists its consumers in the other repositories.
  - **Certainty.** `impact` prints `exact`, `probable` or `heuristic` for each item; a path is as certain as its
    weakest link. Treat a cross-repository item that is not `exact` as a lead to check in the source.
  - **In JSON** each relationship has `kind`, `subKind` (`maven-coordinates`, `jvm-library`, `native-library`,
    `generator-input`, `openapi-route`, `web-bundle` or `source-map` for these links), `evidenceClass` and
    `resolution`.
  - **The evidence class says how the link was found.** `compiler`: the compiler resolved it. `build-model`: a
    build file declares it. `convention`: a naming rule joins the two ends, such as the name of a library or of a JNI
    function. `content`: the content of a build output matches, such as the classes of a JAR or a source map.
- **Some links need build outputs.** A bundle file is linked to its source only from a built bundle with a source
  map, and a JAR link becomes `exact` only when a built JAR matches the module. These appear after the build has run
  and `kscope scan` has run again. Do not run the build to get them: say that the link is missing, and ask the user
  to build.
- **A producer that is missing or ambiguous is not guessed.** The consumer is `unresolved` with a reason such as
  `artifact.producer-not-in-workspace` or `artifact.ambiguous-producer`. Register the repository that builds it, or
  tell the user.

## Semantic search

- **It is optional.** `analyze` and `context` combine structural and semantic file rankings by default when the
  `semantic` runtime, `semantic-model` model and usable vectors are available. Otherwise they keep structural
  ranking. Queries never download components or build vectors.
- **Check availability.** Run `kscope components list`. Install only when the user asks or agrees:
  ```
  kscope components install semantic --yes
  kscope components install semantic-model --yes
  kscope scan
  ```
  A scan without a server finishes embedding before returning. A server finishes it between requests.
  `--yes` is required without a terminal; without it, non-terminal input or declining the prompt exits with 2.
  `--from DIR|FILE` installs pinned local files without a download and still requires confirmation.
  A failed worker self-test keeps the installed files and exits with 1; run `kscope doctor` to retry it.
- **Read what was used.** Analysis JSON has `semantic.state`; `used` and `behind` mean ranking was applied.
  `behind` counts current chunks without vectors, not changed files; scan to bring them up to date.
  Text analysis and text context say `Semantic ranking: used` or `Semantic ranking: behind N chunks` only when
  applied. Context JSON and Markdown have no semantic status.
- **Turn it off per request.** `kscope analyze "<task>" --no-ml` keeps structural ranking. `--ml off` does the same,
  and `--no-ml` wins over `--ml on`. These controls also work for `context` and `scan`; an off scan skips embedding.
  `analyze --stage lexical` uses word matches alone.

## Reading the results

- **Paths** are relative to the workspace root, and printed in full when captured.
- **Scores** compare items within one result only. They are not probabilities.
- **Structural lists stop at a relevance cut-off** (30% of the best score, and at least three items). They say how
  many they left out. `--detail full` lists every relevant item. Applied semantic ranking keeps its combined file
  list at every detail level. `--format json` has the fields and the evidence;
  `analyze` there lists the top 50 symbols (10 with `--detail brief`, up to 1,000 with `--detail full`) and the
  relevant files (every scored file with `--detail full`). `symbolsOmitted` and `filesOmitted` appear only when
  entries were left out. Text is shorter, so prefer it unless you need fields.
- **Task or name.** `analyze` says whether it read the argument as a task or a name. Force it with `--as task`
  or `--as symbol`.
- **The index level** shows in `kscope status` and `kscope info`, and as `indexLevel` in JSON.
  - `syntax`: declarations only, with no references resolved.
  - `resolved`: the default, with references resolved by the compiler inside the workspace.
  - `exact`: also the project's own build model.
  - Below `exact`, references into libraries stay unresolved, so a link that runs through a library can be
    missing.
- **Exit codes:**
  - 0: success.
  - 1: failure. `No index found` or `kscope: no index in ...` means run `kscope scan`; an unreadable index means
    `kscope scan --rebuild`. `kscope status` exits with 0 for an index that is behind.
  - 2: a usage error or an ambiguous name.
  - 3: `scan --verify` found a difference.
  - 4: `scan` or `update` left failed units in the index; incomplete, and the next scan retries them.

## Rules

- **Never make kscope run the project's build on your own.** The build executes code from the project.
  - Do not pass `--level exact` or `--trust-build`.
  - Do not run `kscope trust`: it lets later scans run the build.
  - In a trusted workspace at level `exact`, ask before `kscope scan` or `kscope serve --watch` (see
    "First call").
  - Also ask before scanning or watching a trusted workspace whose `kscope.toml` asks for `level = "exact"`.
  - Do any of these only when the user asks for it in so many words.
- **Change nothing outside the index unless asked.** Do not run `kscope service install`,
  `kscope service uninstall` or `kscope trust --revoke`; they change the user's machine or their trust settings.
  Run `kscope workspace add` or `remove` only when the user asks or agrees, and clone a URL only when the user
  gave it. Install or remove optional components only when the user asks or agrees.
- **`kscope scan --rebuild` discards the index.** Use it only when the index is unreadable or the user asks.
- **Pass the task as one quoted argument, not through a file.**
  - Only for text with non-ASCII characters on Windows, or very long text, write it to a UTF-8 file and pass
    `--task-file FILE`.
  - Put `--` before a task that starts with `-`.
- **`.kscope` holds derived data.** Do not edit or commit it. It can be deleted, and a scan recreates it.

## Many questions in a row

- **A warm server.** Start `kscope serve --watch --idle-timeout 30` in the background. It keeps the index in
  memory and rescans changed files. The same commands then answer faster and see your edits.
  - It runs until `kscope serve --stop`, or until 30 minutes pass without a request.
  - While it runs, `kscope scan` goes through it, and `scan --no-server` is refused.
- **A browser map.** Start `kscope serve --map --idle-timeout 30` and open the token-bearing address printed on
  standard error. It serves the code explorer on this machine only; add `--watch` for rescans.
  `kscope serve --status` prints the address again. `--map` cannot be combined with `--status` or `--stop`.
- **Server ML controls.** `serve --no-ml` or `serve --ml off` initially stops background embedding; a later
  forwarded scan sets the mode again. Queries control learned ranking per request.
- **MCP tools.** If your host already offers kscope tools over MCP (`context`, `analyze`, `symbol`, `impact`,
  `related`, `info`, `scan`), use them. They run the same commands. Set up `kscope mcp` for a host only if the
  user wants it. `analyze` and `context` accept a boolean `ml`; starting MCP with `--no-ml` or `--ml off` keeps it
  off for the session, even when a tool requests `ml: true`.

For every option of every command, read [references/commands.md](references/commands.md).
