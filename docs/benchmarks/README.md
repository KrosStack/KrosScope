# Results

What was measured, on what data, and where KrosScope loses as well as where it wins. Each section has one chart,
the numbers behind it, and a link to the page with the method and every table.

KrosScope is ahead of both BM25 baselines on most task sets and metrics, and behind on some. Most clearly, at
8,000 and 16,000 tokens less of its package is source of the changed files. Compared with the previous release,
packages of 2,000 tokens hold fewer of the changed files (32.4% against 38.9%), and the scan of an unchanged tree and
the scans of the benchmark are a little slower.
[Where it is behind](#where-it-is-behind) and [Limits](#limits) list the rest.

| What a user gets | KrosScope | Better BM25 baseline | |
|---|---:|---:|---|
| Changed files in the first ten results | 46.5% | 43.4% | ahead |
| Changed files in a 2,000-token package | 32.4% | 14.7% | ahead |
| Changed files in a 16,000-token package | 67.6% | 40.4% | ahead |
| Share of a 2,000-token package that is their source | 13.6% | 9.4% | ahead |
| Share of a 16,000-token package that is their source | 3.7% | 4.5% | **behind** |
| Update after an edit inside a function body | 8.6 s | | 715 files |
| `analyze` through `kscope serve` | 0.8 s | | 715 files |

The first five rows are means over the 60 test-half tasks of two public repositories. All figures on this page were
measured again on 5 December 2026 on the build of release 0.2.0, one process at a time on an idle machine; the
coding-agent pilot, the recorded semantic-ranking results and the reading of workspace links in sampled files date
from the earlier measurement. Where a
figure is lower than in the previous release, the section says so.

## Context: the right files within a token budget

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="charts/context-budget.dark.svg">
  <img src="charts/context-budget.light.svg" width="820"
       alt="Two bar charts over token budgets of 2,000 to 16,000. Changed files in the package: KrosScope 32.4, 39.9, 53.0 and 67.6 percent; BM25 at most 14.7, 24.3, 36.0 and 40.4 percent. Share of the package that is their source: KrosScope 13.6, 10.0, 4.1 and 3.7 percent; BM25 at most 9.4, 8.3, 7.2 and 4.5 percent.">
</picture>

| Budget | Changed files in the package: KrosScope | BM25, English | BM25, raw | Share that is their source: KrosScope | BM25, English | BM25, raw | Ahead of both on both |
|---:|---:|---:|---:|---:|---:|---:|---|
| 2,000 | 0.3240 | 0.1474 | 0.1377 | 0.1355 | 0.0945 | 0.0849 | yes |
| 4,000 | 0.3988 | 0.2432 | 0.2432 | 0.0998 | 0.0834 | 0.0724 | yes |
| 8,000 | 0.5297 | 0.3599 | 0.3210 | 0.0409 | 0.0722 | 0.0700 | **no**: behind on share |
| 16,000 | 0.6758 | 0.4043 | 0.3752 | 0.0372 | 0.0452 | 0.0431 | **no**: behind on share |

A 2,000-token package holds about as many of the changed files as a BM25 package of 8,000 tokens. At 8,000
tokens and above the packages hold more of the files but spend more of their tokens elsewhere. In the previous
release the 2,000-token package held 0.3893 of the files and 0.1642 of its tokens were their source; the cause of the
drop was not isolated. From 4,000 tokens up recall is unchanged to within 0.002 and precision moved by less than
0.003. Pooled test half, 60 tasks. Full results: [real-repository benchmark](real-repositories.md).

## Localization: finding the files

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="charts/localization.dark.svg">
  <img src="charts/localization.light.svg" width="820"
       alt="Bar chart of the changed files found by the ranking. In the first five results: KrosScope 37.2 percent, its lexical-only ranking 37.7, BM25 33.8 and 30.4. In the first ten: 46.5, 46.3, 43.4 and 39.2. Ranking quality: 34.6, 35.3, 27.9 and 25.7.">
</picture>

| Method | Recall@5 | Recall@10 | NDCG@10 |
|---|---:|---:|---:|
| KrosScope | 0.3717 | 0.4650 | 0.3464 |
| KrosScope, lexical ranking only | 0.3774 | 0.4627 | 0.3529 |
| BM25, English stop words removed | 0.3377 | 0.4335 | 0.2785 |
| BM25, raw text | 0.3043 | 0.3918 | 0.2567 |

KrosScope beats both baselines in five of six task sets and loses recall in one, the test half of the
KotlinConf app. Its graph and history signals have not been shown to add to its own lexical ranking, which is
level with the full ranking here. Pooled test half, 60 tasks; the figures differ from the previous release by at most
0.003. Full results: [real-repository benchmark](real-repositories.md).

## Semantic ranking

The optional local semantic search was measured on a development split and then once on a test split; the results
are in the [decision record](../decisions/0023-semantic-search.md) and stand, because they were not measured again
for release 0.2.0. What was repeated is the replay of the frozen development ranking: the build of 0.2.0 reproduces
1,184 of the 1,200 saved top-ten lists exactly, and every list of 110 of the 120 tasks. The ten other tasks, seven in
Anuken.Arc and three in guardianproject.tor-android, differ because of analyzer changes in this release. Two runs of the replay on the final build gave identical lists, so
the difference is not noise. Over the 120 tasks of the replay, hit@10 and recall@10 are the same for every ranking, and
so is NDCG@10 on the paraphrased queries; NDCG@10 on the original queries moved by less than 0.005. See
[the replay](semantic-ranking-protocol.md#replay-of-the-frozen-development-lists).

| NDCG@10 on the original queries, 120 tasks | Saved lists | Release 0.2.0 |
|---|---:|---:|
| Lexical search | 0.4088 | 0.4119 |
| Structural ranking | 0.4504 | 0.4546 |
| Hybrid search | 0.5051 | 0.5020 |
| Structural and semantic ranking | 0.5251 | 0.5219 |

## Task level: how far a change reaches

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="charts/levels.dark.svg">
  <img src="charts/levels.light.svg" width="820"
       alt="Bar charts by task level. Changed files in the first ten results: level 1 KrosScope 61.1 percent against 53.6 for BM25, level 2 35.8 against 38.3, level 3 39.7 against 44.8. Changed files in a 4,000-token package: level 1 41.0 against 33.6, level 2 36.0 against 22.6, level 3 10.7 against 34.1. Levels 4 and 5 are not measured yet.">
</picture>

KrosScope leads on changes inside one module. On changes across several modules its ranking falls behind
BM25, while its packages still hold more of the files. On the six tasks that cross a build boundary it loses, and
no real change across repositories has been measured. All 120 tasks. Numbers and method:
[results by task level](task-levels.md).

## On its own repository

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="charts/self-context-budget.dark.svg">
  <img src="charts/self-context-budget.light.svg" width="820"
       alt="Two bar charts over token budgets of 2,000 to 16,000 on the KrosScope repository. Changed files in the package: KrosScope 11.8, 20.3, 34.8 and 41.2 percent; BM25 zero up to 8,000 tokens and at most 4.8 percent at 16,000. Share of the package that is their source: KrosScope 5.4, 11.4, 5.3 and 4.5 percent; BM25 zero up to 8,000 tokens and at most 0.8 percent at 16,000.">
</picture>

| | KrosScope | Better BM25 baseline |
|---|---:|---:|
| Changed files in the first ten results | 27.2% | 5.9% |
| Changed files in a 4,000-token package | 20.3% | 0.0% |
| Changed files in a 16,000-token package | 41.2% | 4.8% |
| Fresh scan, median | 68.7 s | |
| Update to the next commit, median | 31.1 s | |

The same benchmark on the history of this repository, 19 tasks. KrosScope is ahead of both baselines in both
halves, but they return the repository's documentation instead of its source, so the margin flatters it. Compared
with the previous release, packages of 2,000 and 4,000 tokens hold fewer of the changed files (0.1175 and 0.2026
against 0.1456 and 0.2198), and the median fresh scan and update take longer (57.9 s and 28.4 s before). Full
results: [self benchmark](self-benchmark.md).

## Time

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="charts/speed.dark.svg">
  <img src="charts/speed.light.svg" width="820"
       alt="Bar charts of seconds on two workspaces. Clone of Now in Android: fresh scan 21.3, update after an edit inside a function body 15.3 before and 8.6 now, analyze 2.12 as a one-off command and 0.78 through a server, context 2.32 and 0.75. Private codebase about twelve times larger: fresh scan 142, update after one changed file 73.5, analyze 11.13 and 5.08, context 10.58 and 4.55.">
</picture>

| Operation | Now in Android clone, 715 files | Private codebase, about twelve times larger |
|---|---:|---:|
| Fresh scan | 21.3 s | 142.1 s |
| Update after an edit inside a function body | 8.6 s (15.3 s before API digests) | not measured again |
| Update after one changed file | 7.7 s | 73.5 s |
| `analyze`, through a server | 0.78 s (2.12 s without) | 5.08 s (11.13 s without) |
| `context` at 8,000 tokens, through a server | 0.75 s (2.32 s without) | 4.55 s (10.58 s without) |

One process at a time on a Windows machine that was otherwise idle. Scans and updates are single runs; the function
body edit was repeated three times with the same time each, and queries are medians of five runs. The private codebase
cannot be shared, so its column cannot be reproduced, and its update after an edit inside a function body was not
measured for this release. A scan with nothing changed takes 2.3 s, against 1.5 s in the previous release. Full
results: [performance](performance.md).

## Coding agent

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="charts/agent-pilot.dark.svg">
  <img src="charts/agent-pilot.light.svg" width="820"
       alt="Five small bar charts for three ways to brief a coding agent: statement only, statement and BM25 context, statement and KrosScope context. Tasks solved 17, 17 and 17 of 18. Turns 20.3, 19.3 and 14.3. Files read 8.5, 7.4 and 4.9. Tokens 288 thousand, 329 thousand and 236 thousand. Seconds 67, 71 and 56.">
</picture>

| The agent is given | Solved | Turns | Files read | Tokens | Reported cost | Time |
|---|---:|---:|---:|---:|---:|---:|
| The task statement | 17/18 | 20.3 | 8.5 | 287,682 | $0.180 | 67 s |
| The statement and BM25 context | 17/18 | 19.3 | 7.4 | 328,623 | $0.218 | 71 s |
| The statement and KrosScope context | 17/18 | 14.3 | 4.9 | 235,880 | $0.176 | 56 s |

A pilot, not a result: 54 runs on six small tasks of the reference workspace, which the model solves unaided.
It cannot show that context helps an agent succeed, and with three repeats per task no difference is
statistically established. Full results: [coding-agent pilot](agent-pilot.md).

The table and chart above are from the October build and were not repeated. A second pilot with Codex, repeated on release 0.2.0 (36 runs, 35 completed), solved every completed task in every arm and saved neither tokens nor time: tokens per run were 0.91 (BM25 context) and 0.98 (KrosScope context) of the statement-only arm, and nothing is statistically established at two repeats; see the [second pilot](agent-pilot.md#second-pilot-codex).

## Correctness of the links

On the reference workspace, which was built to contain every kind of link KrosScope claims, precision is 1.00
in all 23 classes and recall is 1.00 in all but one (Kotlin calls Java, 0.94 without `--trust-build`); this was
measured again for release 0.2.0 and is unchanged. On six
sampled files of the two public repositories, all 306 `exact` links to declarations of the workspace were
correct, and 16 of the 183 such references in the three Now in Android files were missing. Full results: [support matrix](../support-matrix.md) and
[real-repository validation](real-repository-validation.md).

## Where it is behind

- How much of a large package (8,000 tokens and more) is source of the changed files.
- The ranking for changes across several modules.
- Both ranking and packages for changes across several builds, measured on six tasks.
- Recall in one of the six task sets, the held-out half of the KotlinConf app.
- Packages of 2,000 tokens, which hold fewer of the changed files than in the previous release (0.3240 against
  0.3893 on the test half). On the development half, packages of 2,000 and 4,000 tokens trail the better BM25
  baseline on recall and on token precision.
- Some scans are slower than in the previous release: a scan with nothing changed takes 2.3 s instead of 1.5 s, the
  scans of the real-repository benchmark take 1 to 2 s longer on average, and the self benchmark's median fresh scan
  takes 68.7 s instead of 57.9 s.
- Its graph and history signals have not been shown to add to its own lexical ranking.
- On the reference workspace, test selection and symbol recall miss their targets, and the context gate fails at
  8,000 tokens on token precision.

## Limits

- **Library code.** Without `--trust-build`, references into libraries stay unresolved; on the two public
  repositories that was more than half of the compiler relationships (55.5% and 56.9% in the latest run).
- **Several repositories are new.** Links between repositories are scored against gold data on a small constructed
  fixture only ([support matrix](../support-matrix.md#links-between-repositories)), and no real task across
  repositories has been measured.
- **Updates after a signature change.** An edit inside a function body is cheap; a changed signature still
  re-analyses the code that depends on it.
- **Kotlin and Java only**, and no dependency-injection graphs or Compose navigation routes
  ([full list](../support-matrix.md#not-supported-or-not-analysed)).
- **No benefit to an agent on small tasks.** In two pilots on small tasks inside one small repository, an agent given
  KrosScope context did not succeed more often, and Codex spent as many tokens and as much time. Large applications
  and work across repositories are what KrosScope is aimed at, and that has not been measured.
- **Non-ASCII task text on Windows.** With JDK 17, the command line can replace non-ASCII characters; pass such text
  with `--task-file`.

## All pages

| Page | Data | Outcome |
|---|---|---|
| [Real-repository benchmark](real-repositories.md) | 120 tasks from the commits of two public repositories | Ahead at small budgets on the test half, behind on token precision at large ones and on the development half at small ones; ranking ahead in five of six task sets |
| [Results by task level](task-levels.md) | The same 120 tasks, grouped by how far the change reaches | Ahead inside one module, mixed across modules, behind across builds; across repositories not measured on real commits |
| [Self benchmark](self-benchmark.md) | 19 tasks from the commits of this repository | Ahead of both baselines in both halves, which return documentation; packages of 2,000 tokens smaller than before |
| [Real-repository validation](real-repository-validation.md) | The two repositories at pinned commits | No scan failed; over half of the compiler relationships stay unresolved without `--trust-build` |
| [Performance](performance.md) | A public clone and a private codebase, single runs on an idle machine | Body edits and served queries are fast; a change to one file still costs 7.7 s on the clone and 73.5 s on the private codebase |
| [Coding-agent pilot](agent-pilot.md) | 54 runs on six tasks of the reference workspace | At its ceiling: equal success, less exploration, nothing established |

## Reading the numbers

- **Changed files**, or **gold**, are the answer key of a task: the source files that the real commit changed.
  The task statement is the commit's message with paths removed.
- **Recall@5 and recall@10** are the share of the changed files among the first five or ten results.
  **NDCG@10** scores the order of the first ten from 0 to 1.
- **Gold recall** of a context package is the share of the changed files that appear in it with source.
  **Token precision** is the share of its tokens that is source from those files, so it is small for every
  method.
- **BM25** is a standard text-ranking function. One baseline ranks the raw text of the files, the other removes
  English stop words first.
- **Ahead of both** means strictly better than both baselines on that task set and metric; a tie does not
  count. The [method](../benchmark.md) also compares the full ranking with KrosScope's own lexical-only ranking.
- **Development and test halves** are split by time. The code is frozen before the test half is scored, once
  per freeze; the frozen manifests are in [`benchmark/freezes`](https://github.com/KrosStack/KrosScope/blob/main/benchmark/freezes/README.md).

Measurements were taken on Windows 11 with JDK 17 unless a page says otherwise. The
[method](../benchmark.md) defines the metrics and the policy, the
[development guide](../development.md#running-the-benchmarks) has the commands, and the charts are drawn by
[`charts/charts.py`](https://github.com/KrosStack/KrosScope/blob/main/docs/benchmarks/charts/charts.py) from [`charts/data.json`](https://github.com/KrosStack/KrosScope/blob/main/docs/benchmarks/charts/data.json).
