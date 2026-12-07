# Performance

How long `kscope` takes on a public project and on a private one. The figures were measured again on 5 December 2026
on release 0.2.0; the "before" and "after" columns of the earlier measurement, taken in October around a set of
optimisations, are kept next to them.

## In short

- Context compilation at 8,000 and 16,000 tokens no longer dominates a query: 2.3 s and 2.7 s on the public clone
  and 11.7 s and 11.3 s on the private codebase in release 0.2.0. This is the larger result.
- Scanning is not faster on the public clone, which is the smaller result: a fresh scan took 21.3 s before the
  optimisations, 21.6 s after them and 21.3 s in release 0.2.0. On the private codebase it took 231 s, 137 s and
  142 s.
- An update after one changed file takes 7.7 s on the public clone and 73.5 s on the private codebase. An edit
  inside a function body takes 8.6 s on the public clone, the same as in October; it redid 88 of 352 work units, a
  count that is not comparable with October's 12; [its section](#update-after-an-edit-inside-a-function-body) has the figures.
- Queries are faster through a server; see [queries through a server](#queries-through-a-server).
- Two things are slower than in the earlier measurement: a scan with nothing changed (2.3 s against 1.5 s) and the
  public clone's `context` at 2,000 and 4,000 tokens (2.3 s against 1.9 s).
- The output of every command was identical before and after each optimisation in the earlier measurement. For
  release 0.2.0 `scan --verify` matched a clean rebuild after each of the three timed edits inside a function body;
  the update after one changed file was timed without a verification.
- Every figure is a single run unless the table says otherwise, on one Windows machine that was idle, and the private
  codebase cannot be reproduced here.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="charts/speed.dark.svg">
  <img src="charts/speed.light.svg" width="820"
       alt="Bar charts of seconds on two workspaces. Clone of Now in Android: fresh scan 21.3, update after an edit inside a function body 15.3 before and 8.6 now, analyze 2.12 as a one-off command and 0.78 through a server, context 2.32 and 0.75. Private codebase about twelve times larger: fresh scan 142, update after one changed file 73.5, analyze 11.13 and 5.08, context 10.58 and 4.55.">
</picture>

## What was measured

| | |
|---|---|
| Workspaces | A clone of Now in Android (715 tracked files, of which 310 are Kotlin; see [real-repository validation](real-repository-validation.md#repositories)) and a private Kotlin codebase described only as roughly twelve times larger |
| Operations | A fresh scan, a scan with nothing changed, an update after one changed file, `analyze`, and `context` at 2,000, 4,000, 8,000 and 16,000 tokens and with no budget |
| Machine | One Windows machine, 16 threads and 31 GB. The earlier measurement ran on a machine shared with other builds; the 0.2.0 measurement ran one process at a time with the machine at most 5% busy before each step |
| Runs | One run per figure, except the edit inside a function body (three runs) and the queries (medians of five runs, one-off and through a server) |
| Correctness | In the earlier measurement, output was byte-identical before and after each optimisation and the index was identical for 1, 3 and 4 analyzer workers. In the 0.2.0 measurement `scan --verify` matched a clean rebuild after each of the three timed edits inside a function body; the update after one changed file was timed without a verification |

The commands are in [cli.md](../cli.md). The task for `analyze` and `context` was "Show an error message with a retry
button when loading the main feed fails". The update after one changed file appended a comment line to a Kotlin file
of the clone at the 60th percentile of file size, and the edit inside a function body inserted three statements into
`insertOrReplaceRecentSearch` of `DefaultRecentSearchRepository`.

## Public clone: Now in Android

| Operation | Before | After (October) | Release 0.2.0 |
|---|---:|---:|---:|
| Fresh scan | 21.3 s | 21.6 s | 21.3 s |
| Scan with nothing changed | not recorded | 1.5 s | 2.3 s |
| Update after one changed file | 10.3 s | 11.0 s | 7.7 s |
| `analyze` | 3.8 s | 2.4 s | 2.3 s |
| `context` at 2,000 and 4,000 tokens | 2.8 s | 1.9 s | 2.3 s |
| `context` at 8,000 tokens | 60.1 s | 2.4 s | 2.3 s |
| `context` at 16,000 tokens | 161.0 s | 2.9 s | 2.7 s |
| `context` with no budget | 2.9 s | 2.4 s | 2.3 s |

The stages of the fresh scan in release 0.2.0: discovery 0.4 s, build model 2.6 s, source-set analysis 14.6 s, API
digests 1.3 s, synthesis 0.2 s, linking 0.4 s and search index 0.4 s. Analysing the Kotlin and Java sources is most
of the scan.

A fresh scan took as long in release 0.2.0 as before the optimisations (21.3 s). The update after one changed file is
3.3 s faster than in October (7.7 s against 11.0 s). The scan with nothing changed (2.3 s against 1.5 s) and
`context` at 2,000 and 4,000 tokens (2.3 s against 1.9 s) are slower than in October. A single run cannot tell a few
tenths of a second from noise, but the scan with nothing changed also took 2.1 s in the validation run of the same
build. The earlier [validation](real-repository-validation.md#default-scan)
saw repeated runs of the same build on a shared machine differ by up to a factor of two.

## Private codebase, roughly twelve times larger than Now in Android

This codebase is not public, so these figures cannot be reproduced from this repository. They are here because
they show how the costs grow with size.

| Operation | Before | After (October) | Release 0.2.0 |
|---|---:|---:|---:|
| Fresh scan | 231 s | 137 s, with three analyzer workers | 142.1 s |
| Scan with nothing changed | not recorded | not recorded | 3.6 s |
| Update after one changed file | 158 s | 102 s | 73.5 s |
| `analyze` | 102 s | 17 s | 12.4 s |
| `context` at 2,000 tokens | 78 s | 11 s | 11.3 s |
| `context` at 4,000 tokens | 78 s | 11 s | 10.3 s |
| `context` at 8,000 tokens | 713 s | 14 s | 11.7 s |
| `context` at 16,000 tokens | more than 15 minutes (stopped) | 16 s | 11.3 s |

The fresh scan in release 0.2.0 is 5 s slower than in October, which is within the variation of single runs; the
number of analyzer workers was not recorded for this run.

## What changed

Six changes account for the differences. They were measured together, and the figures above are not attributed
change by change.

- **Incremental token accounting in context selection.** Selecting context under a budget counts tokens
  incrementally. The selection used at 8,000 tokens and above is where the time went: the
  [real-repository benchmark](real-repositories.md#small-budget-packing-realrepos-v2) found it to be the slow
  part of context scoring.
- **Set membership in graph ranking.** Graph ranking tests membership with sets.
- **One graph decode per command.** A query decodes the index once and keeps the result for the rest of the
  command ([query cost](../architecture.md#query-cost)).
- **Bounded parallel analyzer workers.** A scan with enough source shares its source sets over several worker
  JVMs, limited by `KSCOPE_WORKERS` and by memory ([cli.md](../cli.md#environment-variables)).
- **A shared serializer for the canonical sort key.** The store computes the key with one serializer for all
  facts and sorts on it ([query cost](../architecture.md#query-cost)).
- **Array-based ranking.** Ranking runs on arrays over the same neighbourhood, with the same sums in the same
  order.

## Update after an edit inside a function body

In October this was measured with the build before and the build after
[API digests](../decisions/0014-api-digests.md), one after the other on the same machine, with the same edit in
both: three statements inserted into the body of one function. In release 0.2.0 the edit was three statements
inserted into one function of a repository class in `core/data`, repeated three times, each time restored afterwards.

| Workspace | | Work units redone | Source sets analysed | `scan` |
|---|---|---:|---:|---:|
| Now in Android clone, a repository class in `core/data` | before API digests (October) | 48 | 37 | 15.3 s |
| | after (October) | 12 | 1 | 8.6 s |
| | release 0.2.0, three runs | 88 of 352 | not recorded | 8.6 s, 8.6 s, 8.6 s |
| Private codebase, a file most of the code depends on | before API digests (October) | 51 | 40 | 212 s |
| | after (October) | 12 | 1 | 20 s |
| | release 0.2.0 | not measured | not measured | not measured |

`scan --verify` reported after each of the two edits in October, and after each of the three edits in release 0.2.0
(22.1 s each), that the incremental index matches a clean rebuild.

The time is the same as in October. Release 0.2.0 re-produced 88 work units and skipped 264, but the units of the
two measurements are not comparable (the October validation counted 70 units for a full scan of the same clone, this
one 352), and the statements of the October edit were not recorded, so the two edits may differ. The number of source
sets analysed was not recorded for the new runs. The analysis stage took 5.3 s of the 8.6 s. After
a comment line appended to a file, 28 units were redone and 324 skipped.

The first scan with the new build analyses everything once, because the fingerprints are built differently: 19.7 s
on the public clone and 201 s on the private codebase in the October runs.

The machine was busier in October than for the tables above, which is why the "before" figures there are higher than
the update times in the tables. Compare each "after" with its own "before".

## Queries through a server

[`kscope serve`](../cli.md#serve) keeps the index and the decoded graph of a workspace in memory. In release 0.2.0
each command was run five times as a one-off command and, after a warm-up call, five times against a server, one
after the other on the same machine; the table gives the medians, with the fastest and slowest run in brackets:

| Workspace | Command | Without a server | Through a server |
|---|---|---:|---:|
| Now in Android clone | `analyze` of a task | 2.12 s (2.02 to 2.13) | 0.78 s (0.77 to 0.84) |
| | `context` at 8,000 tokens | 2.32 s (2.30 to 2.35) | 0.75 s (0.74 to 0.86) |
| Private codebase | `analyze` of a task | 11.13 s (11.02 to 11.21) | 5.08 s (5.04 to 5.31) |
| | `context` at 8,000 tokens | 10.58 s (10.48 to 10.72) | 4.55 s (4.52 to 4.63) |

In October, with a different method (single runs on a shared machine, output byte for byte the same with and without
a server):

| Workspace | Command | Without a server | Through a server |
|---|---|---:|---:|
| Now in Android clone | `analyze` of a task | 2.8 s | 1.6 s |
| | `context` at 8,000 tokens | 2.7 s | 1.2 s |
| | `symbol` of a name | 1.5 s | 0.7 s |
| | `impact` of a name | 1.6 s | 1.1 s |
| | `info` | 0.9 s | 0.6 s |
| Private codebase | `analyze` of a task | 21.1 s | 6.6 s, then 5.3 s |
| | `context` at 8,000 tokens | 15.2 s | 8.3 s |
| | `info` | 2.1 s | 1.7 s |

About 0.6 s of every figure through a server is the start of the `kscope` process that asks. What is left on the
private codebase is the work of the query itself, mostly token counting. `symbol`, `impact` and `info` were not
measured again for release 0.2.0.

## What remains slow, and why

- **An update re-analyses the dependent source sets when something they can see changed.**
  - The timed update after one changed file appended a comment line: 7.7 s of the 21.3 s a fresh scan takes on the
    public clone and 73.5 s of the 142.1 s on the private codebase. An edit to a signature, an expression body, a
    property initializer or a Java file changes what dependent source sets see, and its cost was not measured.
  - An edit inside a function body no longer does; see the section above.
  - [Real-repository validation](real-repository-validation.md#incremental-behaviour) shows the earlier behaviour.
- **Each analyzer worker has a fixed start-up cost.** A scan starts its worker JVMs when source sets have to be
  analysed and ends them when it is done ([cli.md](../cli.md#kotlin-and-java-analysis)), so every scan with
  source to analyse pays that start-up.
- **Token counting dominates what is left of `analyze` and `context` on the large codebase**, which is the 12 s
  and the 10 to 12 s above.

## Limits

- Every figure is a single run, except the three body edits and the medians of five queries. Differences of a few
  percent are noise, and so are small differences between the same operation in two tables.
- One Windows machine, idle during the 0.2.0 measurement and shared with other builds during the earlier one. Nothing
  was measured on Linux or macOS.
- During these runs the optional semantic component on the machine did not start (each scan logged one
  `semantic.worker.failed` warning), so the figures are those of scans without learned ranking. Why it did not start
  was not examined.
- The private codebase cannot be shared, so its figures are not reproducible here, and it is described only as
  roughly twelve times larger than the public clone.
- The task statement and the edits are named above, but query time and update time depend on both, and the body edit
  of October was not recorded, so it cannot be repeated exactly.
- These are wall-clock times of whole commands. They are not a distribution of query latency, and they say
  nothing about memory.

## Reproducing

Clone Now in Android at the commit in [real-repository validation](real-repository-validation.md#repositories),
build the distribution as described in the [development guide](../development.md#build-and-run-the-cli), and time
the commands from the root of the clone:

```shell
kscope scan --rebuild
kscope scan
kscope analyze "<task>"
kscope context "<task>" --budget 8000 --format markdown
```

Change one source file and run `kscope scan` again to time an update. `kscope scan --verify` compares an
incremental result with a clean rebuild. Set `KSCOPE_WORKERS` to fix the number of analyzer workers.
