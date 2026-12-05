# kscope commands

The full reference is `docs/cli.md` in the KrosScope repository, and `kscope <command> --help` prints the options
and examples of one command.

## Common options

They work before or after the command name.

| Option | Meaning |
|---|---|
| `--workspace DIR` | The workspace root. Without it, read commands look for an index in the current folder, then its parents. `scan` does not look in parents. |
| `--format text\|json\|markdown\|dot` | `text` (default) for reading, `json` for fields (`schemaVersion` is 3 for `analyze`, 1 for other versioned results; component listings are unversioned arrays), `markdown` for `context` packages, `dot` for `graph`. |
| `--format mermaid\|dot\|json` | `diagram` only; default `mermaid`. `text` and `markdown` exit with 2. |
| `--detail brief\|standard\|full` | `analyze`, `symbol`, `related` only: one screen, the default, or every relevant item. With `--format json` only `analyze` accepts it, to set how many symbols and files it lists. |
| `--sections LIST` | `analyze`, `symbol`, `related` only: print just these sections, for example `--sections tests`. |
| `-q`, `--quiet` | No progress on standard error; errors still appear. |
| `--progress auto\|always\|never` | Progress on standard error: automatic (default), forced live line, or none; also works for `diagram`. |
| `--no-server` | Answer without a running `kscope serve`. A scan is refused with it while a server runs. |
| `--no-ml`, `--ml on\|off` | `analyze` and `context`: keep structural ranking when off. `scan`: skip embedding. `serve`: control background embedding. MCP: control the session. Default `on`; `--no-ml` wins. |

Results go to standard output, and progress and errors to standard error.

## Index and freshness

`kscope status` checks every repository's commit and working tree without asking or starting a server. Exit 0
means the index is readable, including when it is behind or unchecked; 1 means absent, unreadable or another format.
It prints text by default; `--format json` has fields, and `--format markdown` prints the text line. Without a
readable index, JSON has `indexed: false`, the explanation goes to standard error, and the exit code is 1.

Read commands using a parent index print its location on standard error, or JSON `indexLocation`. In a workspace
of several repositories, task `analyze`, `context` and `symbol` search the repository of the current folder.
`narrowedTo` names it; `outsideNarrowing` names an explicitly requested declaration's repository outside the limit;
`widenedFrom` marks a widened symbol search. `incomplete` warns of the candidate cap. Pass `--workspace <root>` to
search every repository. File arguments may be relative to the current folder; answer paths use the workspace root.
Narrowing applies only through a parent index holding several repositories; an own index or explicit `--workspace`
does not narrow. A registered checkout outside the workspace needs `--workspace`; it cannot find that index by
walking its parents. Task tests, boundaries and risks can still name other repositories.

`analyze`, `context` and `impact` warn `Index is behind` or `Index may be behind` on standard error. JSON uses
`indexFreshness` with `state`, `changedFiles` and `reason`; `info` always includes it. Missing scan times or an
incomplete changed-file record mean freshness is unknown. Run `kscope scan --workspace <root>` to refresh it.
A watching server reports when it is behind; wait for its scan before trusting answers about changed code.

## Build the index

```
kscope scan [--rebuild] [--verify] [--level syntax|resolved|exact] [--trust-build] [--no-ml]
```

- **What it does.** Builds `.kscope`, or brings it up to date incrementally. Inside a Git work tree it indexes
  what `git ls-files` lists, honouring `.gitignore`.
- **The level.** The first scan runs at `resolved`. A plain scan deepens `syntax` to `resolved` and keeps a deeper
  index; a deeper level in `kscope.toml` can also apply.
- **`--rebuild`** starts from scratch.
- **`--verify`** compares the result with a clean rebuild and exits with 3 on a difference.
- **Incomplete index.** `scan` and its hidden alias `update` exit with 4 when the committed index holds failed
  units. The `Failed` summary names up to 10 producer/owner pairs and counts the rest; JSON `failedUnits` lists
  every `{producer, ownerKind, ownerKey}`, sorted by those fields, or `[]` when complete. The next scan retries
  them. Do not trust answers about failed units. Exit 4 wins over 3; verification is still printed. Exit 0 means
  no failed units or verification mismatch. Forwarding preserves the output and exit code.
- **Semantic index.** With both semantic components and ML on, a scan also embeds changed chunks and reuses the
  rest. Without a server it finishes before returning; a server finishes between requests. Embedding failure
  keeps the previous vectors and does not fail the graph scan. `--no-ml` skips embedding.
- **`--level exact` and `--trust-build`** run the project's Gradle build, which executes project code. Use them
  only when the user asks.

```
kscope trust [--revoke]
```

Lets later scans at level `exact` run the build of this workspace on this machine. Only at the user's request.

```
kscope workspace add LOCATION [--name NAME] [--ref REF] [--dir DIR]
kscope workspace remove NAME
kscope workspace list
```

- **What it does.** Registers a repository from elsewhere on the disk with the workspace. The next scan indexes it
  as one more repository, and its files print under its name, such as `native-core/src/checksum.cpp`.
- **`LOCATION`** is a directory in a Git work tree with a commit, outside the workspace, or a Git URL. A URL is cloned
  first, beside the workspace root or into `--dir`, at `--ref` when given.
- **`--name`** sets the name. It defaults to the folder name of the checkout or of the URL.
- **`remove`** forgets the registration and keeps the checkout. **`list`** shows each one and says `(missing)` when
  its checkout is gone.
- Nothing is scanned or built by these commands. A refusal exits with 1 and says why. Only at the user's request.
- **After registering,** run `kscope scan`. Links to JAR files, native libraries, specs and web bundles are made by
  that scan; the ones that need a build output appear once the user has built and you scan again.

## Ask about a task

```
kscope analyze [TASK] [--task-file FILE] [--as task|symbol] [--stage full|lexical] [--no-ml | --ml on|off]
```

- **A task in words** gives:
  - files to edit and to read, with scores and reasons;
  - documents, tests to run, modules and the scope of the change;
  - the context size per level, and a next step.
- **One token** is read as a name or file and gives a card: a CamelCase or snake_case identifier, a qualified
  name, a workspace path or `path:line`.
- **A symbol id** is read as a name too. Pass it as one argument, preserving its spaces.
- **`--format json`** is always the task analysis. It lists the top 50 symbols (10 with `--detail brief`, up to
  1,000 with `--detail full`) and the relevant files (all with `--detail full`); `symbolsOmitted` and `filesOmitted`
  appear only when entries were left out. Applied semantic ranking keeps its combined file list at every detail.
- **`--stage lexical`** uses word matches alone, without structural or semantic ranking. The default is `full`.
- **Applied semantic ranking** shows one `Ranked files` table: up to ten files at standard and full detail, five
  at brief. Use `--sections edit,read,documents` only when you need the separate views.
- **Sections** for `--sections`:
  - a task: `headline`, `top`, `query`, `edit`, `read`, `documents`, `cutoff`, `tests`, `scope`, `gaps`,
    `connectedness`, `context`, `next`;
  - a name: `headline`, `declaration`, `depends-on`, `referred-by`, `tests`, `impact`, `alternatives`, `next`.

```
kscope context [TASK] [--task-file FILE] [--budget TOKENS] [--level minimal|recommended|deep|full]
               [--estimator o200k_base|cl100k_base|chars] [--no-ml | --ml on|off]
```

- **What it compiles.** The source worth reading for the task, from the current files.
- **Formats.** `--format markdown` prints the package itself, `text` a summary of what was chosen, and `json` the
  fragments with their evidence and omissions.
- **The budget** covers the whole rendered Markdown.
- **Below 8000 tokens,** every level gives raw source in rank order, with no signatures or outlines. Tests appear
  there below `deep` only when they rank as files to edit.
- **Levels,** without a budget or from 8000 tokens on:
  - `minimal`: about 50% of the relevance;
  - `recommended`, the default: 80%, with boundary code and test signatures;
  - `deep`: adds direct neighbours and test bodies;
  - `full`: every relevant file.

## Optional semantic search

`analyze` and `context` combine structural and semantic file ranks when both components and usable vectors exist.
Otherwise they keep structural ranking. Queries never download components or build vectors.

```
kscope components list
kscope components install semantic --yes
kscope components install semantic-model --yes
kscope components status
kscope components remove semantic-model
```

Install or remove only at the user's request or agreement. `--yes` is required for installation without a terminal.
Without it, non-terminal input or declining the prompt exits with 2; unknown component names exit with 2 too.
`--from DIR|FILE` uses pinned local files without a download and still requires confirmation. Installation checks
sizes and SHA-256 hashes, then tests the worker when both components exist. A failed self-test keeps the files and exits with 1; run `doctor`
to retry it. `list` and `status` accept `--format json`.

`[components]` in `kscope.toml` disables either component with its name set to `false`. `KSCOPE_COMPONENTS_HOME`
chooses the installation directory; the Java property `kscope.components.home` wins over it.

Analysis JSON `semantic.state` is `used` or `behind` when ranking was applied. `behind` counts current chunks
without vectors. The other states are `off`, `not-installed`, `disabled`, `worker-unavailable` and the reserved
`static-fallback`; no static model ships. Text analysis and text context report `Semantic ranking: used` or
`Semantic ranking: behind N chunks` only when applied. Context JSON and Markdown carry no semantic status.

## Inspect the code

| Command | What it answers |
|---|---|
| `kscope status` | One line: which index answers, its level, how long ago it was scanned, how far behind it is (every repository, its commit and its working tree) and whether a server runs. It only reads, starts no server and exits with 0 for any index it can read, also a behind one. It exits with 1 for no index, a damaged one or another format. `--format json` has the same facts as fields. |
| `kscope info` | What the index holds: files, modules, symbols, relationships by state, the index level, the settings and whether the workspace is trusted. `--structure` describes the directory instead. |
| `kscope symbol NAME` | Declarations matching a simple or qualified name, a symbol id or `path:line`: exact matches first, then ranked ones. |
| `kscope impact NODE` | What a change to a file, `path:line`, symbol or module (`:core:model`) can affect, nearest first, with certainty, modules and covering tests. A member also accepts its enclosing type or extension receiver prefix, such as `Greeter.greet`. An ambiguous name exits with 2 and lists the values to pass. |
| `kscope related NODE` | The files and symbols closest to a node through the stored relationships, up to 50 of each. |
| `kscope graph [--scope modules\|workspace\|neighborhood] [--node NODE] [--depth 0-3] [--limit N]` | Module dependencies by default. `neighborhood` shows the surroundings of `--node`. `--format dot` prints Graphviz. |
| `kscope diagram modules [NODE] [--depth N] [--tests] [--all] [--unresolved] [--links N] [--characters N] [--format mermaid\|dot\|json]` | Use to understand declared module dependencies around a change: grouped top to bottom, reduced, with heavy cycle arrows. `NODE` names a module or opens a group such as `core` or `:core`; groups ignore depth. Above 40 modules, groups become counted boxes. `--tests` draws test-only lines, `--all` draws shortcuts, and `--unresolved` draws reason boxes. |
| `kscope diagram components [NODE] [--depth N] [--unresolved] [--links N] [--characters N] [--format mermaid\|dot\|json]` | Use to understand connections between repositories: one line per kind and sub-kind, in words, dashed when likely. `NODE` is a repository name or id. `--unresolved` draws unresolved links; `--tests` and `--all` are usage errors. |
| `kscope diagram symbol NODE [--depth N] [--boxes N] [--state] [--sequence] [--characters N] [--format mermaid\|dot\|json]` | The whole declaration flow in module bands, with roles and full names, or type flows aggregated from members. Use `--sequence` for call-site messages between homes; types have a flowchart only. Depth is unlimited by default, boxes default to 26. `--state` adds returning state; `--characters` tries descending caps, taking the largest that fits and skipping equivalent caps when fewer boxes are drawn. It needs one walk when the request fits, at most `--boxes` walks otherwise; if none fits, it reports the smallest source length across all caps. Omission text makes lengths nonmonotone. JSON retains ordered steps with or without `--sequence`; DOT sequences and symbol `--links` are usage errors. The three flow flags are symbol-only. |

Module and component depths default to 1; depth 0 keeps the named module or repository. `--links` defaults to 300
and `--characters` to 40,000. The line limit caps the stable order; the character limit measures prefixes from
that cap down to zero lines and takes the largest that fits. Each candidate includes its own sentences, which
can grow as lines drop. If none fits, the command reports the smallest measured length. A cut drops boxes without
a line too; the selection stays. Every format uses the Mermaid source length, including comments and its closing
newline. Comment lines after the picture hold the key and the nonzero counts. Boxes without lines stand together
when other boxes have lines; otherwise boxes stay in their groups or stand plain.
JSON requests every eligible test-only, shortcut and unresolved line within scope, grouping and budgets;
`--tests`, `--all` and `--unresolved` change no JSON bytes. Lines carry `isTest`, `isShortcut` and `isCycle`;
missing flags mean false. Evidence counts remain separate from `label`, which is the kind and sub-kind.
Component `words` read from source to target. Group boxes carry their module count in `modules`.

Flow titles begin `Flow of`; sequence titles begin `Sequence of`, followed by the same cut sentences. Every count
chooses singular or plural (`1 box`, `+1 call`, `1 test that starts it`, `1 implementation in test-support modules`).
The shape-first key uses shared role words: `rounded box = UI function`, `hexagon = view model`,
`cylinder = database access`, `box with double sides = interface`, `box = class`, `box with round ends = function`,
`slanted box = property`, `trapezoid = test`, `box with a point = generated or native`. DOT uses `tabbed box` for UI
functions and `rounded box` for functions. Only used shapes appear. Outside names have a dashed border and a plain
line to their owner, keyed `plain line = outside names of this box`. A root project band says `root project` in a
single-repository index, or its repository name in a multi-repository index.

Arrow words read from source to target: calls (unlabelled), passes on, implemented by, implemented natively by,
served by, loads, generates, generated from, queries, reads. Sequences use solid or dashed messages. A file of any extension
with one declaration in the flow uses its function name and suffix as the participant label; with several
declarations it keeps the file name. Class homes start with their simple name, using the walk's stable home keys,
kinds, bands and declaring types. Equal labels repeatedly add the first differing qualifier, keeping earlier
additions: types try band, enclosing types, package, repository; single-declaration files try band, file name, folder,
repository; other files try band, folder, repository; generators try band, repository.
When no remaining qualifier differs, number the group in first-appearance order from the second member:
`Fake`, `Fake (2)`, `Fake (3)`; keep numbers inside existing parentheses, as in `Fake (:core:data, 2)`.
Enclosing types precede the name; other additions share comma-separated parentheses, as in `read (Actions.kt, src)`.

An ambiguous name in `symbol`, `impact`, `related`, `graph --node` or `diagram symbol` prints a
`name / pass this to choose it` table and exits with 2. The analyze card uses the same table for its alternatives.
Each value is a declaration's `path:line` only when resolving that exact text from the original folder selects
that declaration alone; otherwise it is the symbol id. This includes shared lines, absent locations and ambiguous
or incomplete repository paths. A location that starts with `@` or `-` is one the command line would change, so it is
written with a leading `./` when that selects the declaration, else the id is printed. Narrowed searches check the
location again without carrying over the narrowed candidate list. JSON keeps the ids. A running server prints the same table.

Diagram no-match results exit with 0 (JSON has empty `candidates`); a missing index exits with 1. Invalid option
combinations, unsupported selections, type sequences and a character budget too small for any picture exit with 2.

## Keep it ready

```
kscope serve [--watch] [--map] [--idle-timeout MINUTES] [--no-ml | --ml on|off]
kscope serve --status
kscope serve --stop
```

- **What it does.** Keeps the index of one workspace in memory, so that `analyze`, `context`, `symbol`, `impact`,
  `related`, `graph`, `diagram`, `info` and `scan` in that workspace answer faster. The output is the same byte for byte.
- **It runs in the foreground** until `--stop`, Ctrl+C, or `--idle-timeout` minutes without a request (`0`, the
  default, never stops).
- **`--watch`** rescans changed files by itself, and says `Index is behind: ...` on standard error while it catches
  up. It runs the build only in a trusted workspace whose `kscope.toml` asks for `level = "exact"` or whose index
  is already `exact`.
- **`--map`** serves the code explorer locally and prints its token-bearing address on standard error at startup;
  open that address in a browser. `--status` prints it again. It cannot be combined with `--status` or `--stop`.
- **`--no-ml` / `--ml off`** initially stop background embedding; a later forwarded scan sets the mode again.
  Queries control learned ranking per request.
- **`--status`** exits with 0 when a server runs, and 1 when none does. Read the watcher's state before relying on
  answers about changed files; it may still be catching up or unable to update.

```
kscope mcp [--watch]
```

- **What it does.** Offers `context`, `analyze`, `symbol`, `impact`, `related`, `info` and `scan` as Model
  Context Protocol tools over standard input and output.
- **What it cannot do.** The `scan` tool never runs the build, and no tool writes files.
- **Setting it up.** Claude Code reads `.mcp.json` in the project:
  `{"mcpServers": {"kscope": {"command": "kscope", "args": ["mcp", "--watch"]}}}`.
- **ML controls.** `analyze` and `context` accept boolean `ml`. `analyze` also accepts `stage: "lexical"`.
  Starting MCP with `--no-ml` or `--ml off` overrides a tool's `ml: true`.

```
kscope service add|remove|run|start|stop|status|page|install|uninstall
```

One background process that serves several workspaces. `install` and `uninstall` change what starts with the
user's session, so run them only at the user's request.

## Diagnose and maintain

| Command | What it does |
|---|---|
| `kscope doctor` | Checks the JDK (17 or newer), the Kotlin analysis worker, Git, the Android SDK and the index. It reports missing optional parts with a remedy, and exits with 0 unless the index cannot be read. |
| `kscope skill install [--dir DIR]` | Installs this skill for the coding agents found in the home folder, or in `DIR`. Running it again updates it. |
| `kscope skill uninstall [--dir DIR]` | Removes this skill again. |
| `kscope skill show` | Prints this skill's `SKILL.md`. |

## Exit codes

| Code | Meaning |
|---|---|
| 0 | Success. |
| 1 | Failure. `No index found` or `kscope: no index in ...` means run `kscope scan`, and an unreadable index means `kscope scan --rebuild`. It also covers a scan refused because of its level, a workspace that cannot be read, an invalid `kscope.toml`, and a skill folder that kscope did not make. |
| 2 | A usage error: an unknown option, an invalid value, `--detail` or `--sections` where they do not apply, or a name that matches several declarations. |
| 3 | `scan --verify` found a difference from a clean rebuild. |
| 4 | `scan` or `update` left failed units: the index is incomplete and the next scan retries them. Takes precedence over 3. |
