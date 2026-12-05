# Real-repository benchmark

This page compares KrosScope's localization and context compilation with two BM25 baselines on 120
tasks from two public repositories. It reports the measurement of release 0.2.0, taken on 5 December 2026; the
first measurement, from October 2026, is kept where a comparison helps.

## In short

- **Not ahead of both baselines everywhere** ([Tier 1](../benchmark.md#analyzer-benchmark)). All 120 tasks were
  measured; the run is complete and valid.
- **Localization** beats both BM25 baselines in five of six groups and loses recall in one,
  kotlinconf-app TEST. The pooled test figures are within 0.003 of the first measurement.
- **Context compilation** beats both BM25 baselines on gold recall and token precision at 2,000 and 4,000
  tokens on the test split in five of six cells. At 8,000 and 16,000 tokens it loses token precision in every
  group, and on the development split it trails the better baseline on token precision at every budget, so KrosScope
  is still not ahead everywhere.
- **Lower than before at 2,000 tokens.** On the pooled test split a 2,000-token package now holds 0.3240 of the
  changed files and 0.1355 of its tokens are their source, against 0.3893 and 0.1642 in the first measurement of the
  small-budget packing. On the test split at 4,000 tokens and above the figures are within 0.003 of it, but on the
  development split the 4,000-token package holds 0.108 less of the changed files (0.3742 against 0.4825). See
  [Small-budget packing](#small-budget-packing-realrepos-v2).
- **Reported as measured.** No threshold or gold set was changed after scoring.
- **Limits.** Two repositories, 30 tasks per group. Coding-agent task success has not been measured here.
  See [Limitations](#limitations).

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="charts/context-budget.dark.svg">
  <img src="charts/context-budget.light.svg" width="820"
       alt="Two bar charts over token budgets of 2,000 to 16,000. Changed files in the package: KrosScope 32.4, 39.9, 53.0 and 67.6 percent; BM25 at most 14.7, 24.3, 36.0 and 40.4 percent. Share of the package that is their source: KrosScope 13.6, 10.0, 4.1 and 3.7 percent; BM25 at most 9.4, 8.3, 7.2 and 4.5 percent.">
</picture>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="charts/localization.dark.svg">
  <img src="charts/localization.light.svg" width="820"
       alt="Bar chart of the changed files found by the ranking. In the first five results: KrosScope 37.2 percent, its lexical-only ranking 37.7, BM25 33.8 and 30.4. In the first ten: 46.5, 46.3, 43.4 and 39.2. Ranking quality: 34.6, 35.3, 27.9 and 25.7.">
</picture>

## How it was measured

The freeze was written before any task was scored, the development split ran before the test split,
and the test split was scored once in the first measurement. This run measures all 120 tasks again on the
final build of release 0.2.0, with all four context budgets in one run, so the test half is a re-measurement after
the code changed and not a new held-out score. Commands and protocol: [benchmark.md](../benchmark.md).

<details>
<summary>Date, machine, implementation and freeze manifest</summary>

- **Date and machine:** measured on 2026-12-05 on Windows 11, JDK 17, 16 threads, 31 GB, with JTokkit
  `o200k_base`. One benchmark process ran at a time, and the machine was otherwise idle (at most 10% busy before each step). The first measurement, on 2026-10-06, ran two processes at once on a shared machine.
- **Implementation:** release 0.2.0.
- **Freeze manifest SHA-256:** `573b4d41030b6396999e5108a6e5390fa1d6565bc6246c0ca795dde5c83551ce`
  ([realrepos-v2](https://github.com/KrosStack/KrosScope/blob/main/benchmark/freezes/realrepos-v2.json)), the key the
  run was bound to. The first measurement used
  [realrepos-v1](https://github.com/KrosStack/KrosScope/blob/main/benchmark/freezes/realrepos-v1.json), SHA-256
  `37e33469d9d191b82f91971ec609db0cf00b3fcd6cb2017f1e56ff210a6983b4`, and the later small-budget measurement
  realrepos-v2.
- **Tasks:** the same 120 tasks as in the first measurement, from the same pinned commits. The task manifest was
  regenerated and has the same tasks, repositories and exclusions; only its policy text, and with it the hash, differs.
- **Run time:** 65 minutes for all 120 tasks.

</details>

## Corpus

Two public repositories, pinned: `nowinandroid` at `a49ed253d75e61a2b6ab80a8da677b57437b08eb`
and `kotlinconf-app` at `248474dd27e1f84dadf309618a4e0fa82d7e9bfb`.

| | kotlinconf-app | nowinandroid |
|---|---:|---:|
| Candidate commits (most recent, non-merge) | 400 | 400 |
| Eligible | 244 | 184 |
| Selected (newest 60) | 60 | 60 |
| Development / test, chronological | 30 / 30 | 30 / 30 |

A commit is eligible when it changes one to eight source files that exist at its parent and is
not a merge, a bot commit, a pure rename, a formatting-only or a whitespace-only change.

How a task is built:

- The task statement is the commit message with paths, file names and pull-request numbers removed.
- Gold is the set of changed source files that exist at the parent; added files are not gold.
- For every task the index is built from a scratch checkout of the parent commit, so the index and
  the history signals contain nothing from the commit itself or from later commits.
- The original checkouts are never modified; their HEAD and working tree were unchanged after the
  run.

## Localization

Macro averages over tasks. Tier 1 requires KrosScope full to strictly beat both BM25 baselines
on R@5, R@10 and NDCG@10.

| Group | Method | R@5 | R@10 | NDCG@10 |
|---|---|---:|---:|---:|
| Pooled DEV (60) | BM25 raw | 0.4004 | 0.4982 | 0.3575 |
| Pooled DEV (60) | BM25 English | 0.4546 | 0.5756 | 0.4222 |
| Pooled DEV (60) | Lexical only | 0.4696 | 0.5927 | 0.4319 |
| Pooled DEV (60) | KrosScope full | 0.4946 | 0.6468 | 0.4454 |
| Pooled TEST (60) | BM25 raw | 0.3043 | 0.3918 | 0.2567 |
| Pooled TEST (60) | BM25 English | 0.3377 | 0.4335 | 0.2785 |
| Pooled TEST (60) | Lexical only | 0.3774 | 0.4627 | 0.3529 |
| Pooled TEST (60) | KrosScope full | 0.3717 | 0.4650 | 0.3464 |

| Group | Full vs best BM25: R@5 | R@10 | NDCG@10 | Localization Tier 1 |
|---|---|---|---|---|
| kotlinconf-app DEV | 0.5187 vs 0.4520 | 0.7262 vs 0.6123 | 0.4811 vs 0.4485 | pass |
| nowinandroid DEV | 0.4706 vs 0.4571 | 0.5675 vs 0.5389 | 0.4097 vs 0.3960 | pass |
| Pooled DEV | 0.4946 vs 0.4546 | 0.6468 vs 0.5756 | 0.4454 vs 0.4222 | pass |
| kotlinconf-app TEST | 0.3500 vs 0.3742 | 0.4484 vs 0.4659 | 0.3136 vs 0.2912 | **fail** (R@5, R@10) |
| nowinandroid TEST | 0.3933 vs 0.3011 | 0.4817 vs 0.4011 | 0.3792 vs 0.2657 | pass |
| Pooled TEST | 0.3717 vs 0.3377 | 0.4650 vs 0.4335 | 0.3464 vs 0.2785 | pass |

Against the first measurement, the pooled test figures are R@5 0.3717 (was 0.3744), R@10 0.4650 (unchanged) and
NDCG@10 0.3464 (was 0.3476). Lexical-only ranking is now ahead of the full ranking on pooled test R@5 and NDCG@10
(0.3774 and 0.3529), as it was before (0.3802 and 0.3553).

Tier 2, full against lexical only, paired bootstrap 95% intervals:

- **Pooled DEV:** a significant win on R@10 and inconclusive on R@5 and NDCG@10.
- **Pooled TEST:** inconclusive on all three.
- **kotlinconf-app TEST:** inconclusive on all three. The significant loss on NDCG@10 of the first measurement is
  gone (-0.0208, interval -0.0512 to 0.0023).

On the test split the graph, projection and history signals add nothing measurable over the lexical
ranker.

## Context compilation

Gold recall / token precision, macro averages. Recall counts gold files with source content in
the package. Precision is deduplicated source tokens from gold files divided by all tokens of
the rendered package. Tier 1 requires the full compiler to strictly beat both BM25 baselines on
both metrics.

| Group | Budget | Full compiler | BM25 raw | BM25 English | Lexical compiler | Tier 1 |
|---|---:|---|---|---|---|---|
| Pooled DEV | 2000 | 0.3127 / 0.1416 | 0.2341 / 0.1803 | 0.3129 / 0.2451 | 0.3044 / 0.1468 | FAIL |
| Pooled DEV | 4000 | 0.3742 / 0.1515 | 0.3171 / 0.1615 | 0.3903 / 0.1969 | 0.3946 / 0.1698 | FAIL |
| Pooled DEV | 8000 | 0.4081 / 0.0350 | 0.4194 / 0.1135 | 0.4700 / 0.1294 | 0.4442 / 0.0495 | FAIL |
| Pooled DEV | 16000 | 0.6323 / 0.0393 | 0.5014 / 0.0719 | 0.5895 / 0.0826 | 0.6865 / 0.0527 | FAIL |
| Pooled TEST | 2000 | 0.3240 / 0.1355 | 0.1377 / 0.0849 | 0.1474 / 0.0945 | 0.3324 / 0.1395 | pass |
| Pooled TEST | 4000 | 0.3988 / 0.0998 | 0.2432 / 0.0724 | 0.2432 / 0.0834 | 0.3373 / 0.1002 | pass |
| Pooled TEST | 8000 | 0.5297 / 0.0409 | 0.3210 / 0.0700 | 0.3599 / 0.0722 | 0.5103 / 0.0522 | FAIL |
| Pooled TEST | 16000 | 0.6758 / 0.0372 | 0.3752 / 0.0431 | 0.4043 / 0.0452 | 0.5873 / 0.0449 | FAIL |

Per repository, test split, the cells at 2,000 and 4,000 tokens:

| Group | Budget | Full compiler | BM25 raw | BM25 English | Lexical compiler | Tier 1 cell |
|---|---:|---|---|---|---|---|
| kotlinconf-app TEST | 2000 | 0.3798 / 0.1326 | 0.0964 / 0.0651 | 0.1075 / 0.0776 | 0.3298 / 0.1352 | pass |
| kotlinconf-app TEST | 4000 | 0.3825 / 0.0774 | 0.2742 / 0.0816 | 0.2603 / 0.0903 | 0.3179 / 0.0837 | **fail** (precision) |
| nowinandroid TEST | 2000 | 0.2683 / 0.1385 | 0.1789 / 0.1046 | 0.1872 / 0.1114 | 0.3350 / 0.1438 | pass |
| nowinandroid TEST | 4000 | 0.4150 / 0.1223 | 0.2122 / 0.0633 | 0.2261 / 0.0765 | 0.3567 / 0.1168 | pass |

- **Token precision.** On the test split the full compiler beats both BM25 baselines at 2,000 and 4,000 tokens in
  five of six cells (the exception is kotlinconf-app at 4,000) and loses to both at 8,000 and 16,000 in every
  group. On the development split it is below the better BM25 baseline at every budget in every group.  - The BM25 baselines pack whole top-ranked files. Why the compiler's token precision is lower at 8,000 tokens and
    above was not examined in this run.
  - At 2,000 tokens on pooled TEST its packages hold 270 gold source tokens on average against 189 for BM25 English.
- **Recall is split by split.** On DEV the full compiler loses recall to the better BM25 baseline at 2,000 (by 0.0002),
  4,000 and 8,000 tokens and wins at 16,000. On TEST it wins recall at every budget in both repositories.
- **Tier 2, full against the lexical compiler.** Pooled TEST: significant recall wins at 4,000 and 16,000 tokens;
  significant precision losses at 8,000 and 16,000; the rest inconclusive. Pooled DEV: a significant recall loss at
  16,000 and significant precision losses at 8,000 and 16,000.

## Small-budget packing (realrepos-v2)

The first measurement showed that at small budgets the compiler spent most of the package on
signatures, outlines and maps. One improvement attempt followed: below 8000 tokens the compiler
now packs raw source only, in rank order, as whole files and declarations.

The tables below, "Test split" and "Development split", are the scores of that change as measured in October 2026.
A later correction to merged roles and evidence applies at every budget and deliberately changed the package
bytes, and the run of release 0.2.0 above measures it; which change caused the differences below was not isolated. Pooled, compared with the first measurement of the packing
(gold recall / token precision):

| Group | Budget | October 2026 | Release 0.2.0 |
|---|---:|---|---|
| Pooled TEST | 2000 | 0.3893 / 0.1642 | 0.3240 / 0.1355 |
| Pooled TEST | 4000 | 0.4002 / 0.1017 | 0.3988 / 0.0998 |
| Pooled TEST | 8000 | 0.5297 / 0.0434 | 0.5297 / 0.0409 |
| Pooled TEST | 16000 | 0.6758 / 0.0362 | 0.6758 / 0.0372 |
| Pooled DEV | 2000 | 0.3683 / 0.1708 | 0.3127 / 0.1416 |
| Pooled DEV | 4000 | 0.4825 / 0.1907 | 0.3742 / 0.1515 |
| Pooled DEV | 8000 | 0.4026 / 0.0347 | 0.4081 / 0.0350 |
| Pooled DEV | 16000 | 0.6323 / 0.0393 | 0.6323 / 0.0393 |

At 2,000 tokens recall and precision are lower than in October on both splits, and at 4,000 tokens the development
split lost 0.108 of recall and 0.039 of precision. The test split at 4,000 tokens and both splits at 8,000 and 16,000
tokens are within 0.003 of October in precision and within 0.006 in recall. Packing at small budgets still reverses the first measurement on the test split, where
the compiler beats both baselines on both metrics in five of six cells at 2,000 and 4,000 tokens, as in October.

<details>
<summary>How the change was evaluated, and a disclosure</summary>

How it was evaluated:

- Developed on the development split and the fixture's original statements only.
- The rule for keeping the change was written down before any measurement: no passing Tier 1 cell
  may fail, token precision must rise at 2000 and 4000 on both development sets, and recall must
  not drop. All three held.
- The implementation was then frozen as
  [realrepos-v2](https://github.com/KrosStack/KrosScope/blob/main/benchmark/freezes/realrepos-v2.json), SHA-256
  `573b4d41030b6396999e5108a6e5390fa1d6565bc6246c0ca795dde5c83551ce`, and the test split was
  scored once at 2000 and 4000.
- Disclosure: the pooled test rows of the first measurement were already on this page while the
  change was developed. The packing rule was specified before those rows existed, and both
  development iterations were chosen on development evidence.

</details>

Test split, as measured in October 2026, gold recall / token precision:

| Group | Budget | Full, first | Full, v2 | Lexical, v2 | BM25 raw | BM25 English | Tier 1 cell |
|---|---:|---|---|---|---|---|---|
| kotlinconf-app TEST | 2000 | 0.2694 / 0.0238 | 0.4103 / 0.1684 | 0.3964 / 0.1829 | 0.0964 / 0.0651 | 0.1075 / 0.0776 | pass |
| kotlinconf-app TEST | 4000 | 0.3833 / 0.0283 | 0.3853 / 0.0812 | 0.3651 / 0.1054 | 0.2742 / 0.0816 | 0.2603 / 0.0903 | **fail** (precision) |
| nowinandroid TEST | 2000 | 0.3367 / 0.0317 | 0.3683 / 0.1600 | 0.4017 / 0.1607 | 0.1789 / 0.1046 | 0.1872 / 0.1114 | pass |
| nowinandroid TEST | 4000 | 0.3650 / 0.0445 | 0.4150 / 0.1223 | 0.3900 / 0.1195 | 0.2122 / 0.0633 | 0.2261 / 0.0765 | pass |
| Pooled TEST | 2000 | 0.3031 / 0.0278 | 0.3893 / 0.1642 | 0.3990 / 0.1718 | 0.1377 / 0.0849 | 0.1474 / 0.0945 | pass |
| Pooled TEST | 4000 | 0.3742 / 0.0364 | 0.4002 / 0.1017 | 0.3775 / 0.1124 | 0.2432 / 0.0724 | 0.2432 / 0.0834 | pass |

Development split, as measured in October 2026, gold recall / token precision:

| Group | Budget | Full, first | Full, v2 | BM25 raw | BM25 English | Tier 1 cell |
|---|---:|---|---|---|---|---|
| kotlinconf-app DEV | 2000 | 0.0944 / 0.0504 | 0.3325 / 0.1968 | 0.1722 / 0.1810 | 0.2853 / 0.2965 | **fail** (precision) |
| kotlinconf-app DEV | 4000 | 0.2667 / 0.0494 | 0.4603 / 0.2316 | 0.3111 / 0.2016 | 0.3909 / 0.2595 | **fail** (precision) |
| nowinandroid DEV | 2000 | 0.2214 / 0.0283 | 0.4040 / 0.1448 | 0.2960 / 0.1795 | 0.3405 / 0.1937 | **fail** (precision) |
| nowinandroid DEV | 4000 | 0.2921 / 0.0373 | 0.5048 / 0.1499 | 0.3230 / 0.1213 | 0.3897 / 0.1344 | pass |
| Pooled DEV | 2000 | 0.1579 / 0.0394 | 0.3683 / 0.1708 | 0.2341 / 0.1803 | 0.3129 / 0.2451 | **fail** (precision) |
| Pooled DEV | 4000 | 0.2794 / 0.0433 | 0.4825 / 0.1907 | 0.3171 / 0.1615 | 0.3903 / 0.1969 | **fail** (precision) |

What the October measurement showed:

- Token precision rose by a factor of 2.7 to 7.1 in every group at both budgets, and recall rose
  everywhere.
- On the test split the compiler now beats both baselines on both metrics in five of six cells.
  On the development split it beats them on recall everywhere but still trails BM25 English on
  precision in five of six cells.
- Against the lexical compiler the full compiler is inconclusive on pooled test at both budgets.
  It shows two significant precision losses: nowinandroid at 2000, by 0.0008, and kotlinconf-app
  at 4000.
- Recall is not monotonic in the budget: on kotlinconf-app test it is lower at 4000 than at 2000,
  because greedy whole-file packing can spend a larger budget on one large file.
- Scoring five methods at these two budgets took 2.5 seconds per task on average, against 361
  seconds for four budgets in the first measurement. The slow part is the selection used at 8000
  and above.
- Tier 1 still failed overall: precision at 8000 and 16000 in every group, precision in the cells
  marked above, and localization recall on kotlinconf-app test.

## Scan and update time

Per task, pooled over both repositories, measured with one benchmark process at a time on an idle machine.

| Phase | DEV mean / median / p95 | TEST mean / median / p95 |
|---|---|---|
| Full scan at the parent | 19.1 s / 18.9 s / 21.8 s | 18.0 s / 17.1 s / 22.2 s |
| Incremental update to the commit | 9.8 s / 10.5 s / 14.8 s | 8.6 s / 10.1 s / 14.8 s |
| Context scoring, five methods at four budgets | 2.8 s / 1.8 s / 5.2 s | 2.1 s / 1.8 s / 3.7 s |

In the first measurement the full scan took 16.9 s and 16.8 s on average and the update 9.0 s and 8.5 s, with two
processes running at once. By mean the full scan is therefore 1 to 2 seconds slower now, although the machine was idle.
Context scoring took 397 s and 361 s per task then, mostly in the selection used at 8,000 tokens and above, which later
changes made much faster; it is no longer the dominant cost.

Verify mode ran on five tasks; in all five the incremental result equalled a clean rebuild, with
no differing ownership unit and no differing search document. No task failed and no gold file
was absent from a parent index.

## Limitations

- Two repositories, 30 tasks per group. Intervals are wide and most Tier 2 comparisons are
  inconclusive.
- Commit-derived gold is file-level only. Symbol and test targets are unmeasured, and files a
  change needed to read but did not modify are not gold.
- Commit messages are short and uneven as task statements. Eleven statements keep trailer lines
  or a commit hash, and one is a single word.
- Context was scored for five methods: the full and lexical compilers, both BM25 packers and
  path-order packing. Three further compiler ablations were left out because they made each task
  2.8 times slower. Localization was scored for all eight methods.
- The test half was scored once in the first measurement and again in this run, on a build that had changed; it
  is a re-measurement and not a held-out score.
- The run is one pass at one point in time. Timing is a single run per task, with one process at a time on one
  machine, and not a distribution of query latency.
- These are localization and context-coverage measurements. Coding-agent task success has not been
  measured.

## Aggregate report

The remainder of this page is the generated aggregate report for every group, with all eight
localization methods, all budgets and the bootstrap intervals.

<details>
<summary>How to read the aggregate report, and the eligibility exclusions</summary>

- Tier 1: FAIL. Complete: true. Valid: true.
- Task statements, source content and paths remain outside this aggregate report.
- DEV and TEST remain separate. Pooled means weight commits equally, not repositories equally.
- Partial groups show available observations with explicit expected and missing counts; they cannot
  pass.
- Tier 1 strictly beats raw and English BM25; lexical-only paired intervals are nonblocking Tier 2.
- Commit-only gold has no symbol/test targets: both are UNMEASURED.
- Corpus counts sum snapshot observations, not unique repository files. Timing distributions count
  available samples.

Validation categories:

- kotlinconf-app eligibility exclusions: bot=8, no-parent-source-files=109, selection-limit=184,
  too-many-source-files=39
- nowinandroid eligibility exclusions: bot=49, formatting=6, no-parent-source-files=142,
  selection-limit=124, too-many-source-files=17, whitespace-only=2

</details>

## kotlinconf-app / DEV

<details>
<summary>Timing, localization and context tables of this group (66 rows)</summary>

Expected 30; recorded 30; measured 30; missing 0; failed 0; rejected 0.
Tier 1 FAIL; complete true; valid true; partial false.
Failures: 
Failure phases: 
Gold files absent from the parent index (counted as misses): 0 in 0 tasks.

| Timing | Samples | Mean ms | Median ms | p95 ms |
|---|---|---|---|---|
| FULL_SCAN | 30 | 16695.1667 | 16673.5000 | 16997.2500 |
| INCREMENTAL | 30 | 10321.2333 | 12128.5000 | 13584.1000 |
| LOCALIZATION | 30 | 539.2333 | 519.0000 | 611.9000 |
| CONTEXT | 30 | 3631.1333 | 4459.0000 | 5261.7000 |
| VERIFICATION | 2 | 16011.0000 | 16011.0000 | 17056.8000 |

Verification: 2 expected; 2 recorded; 2 matching;
0 failed; 0 unavailable; 0 differing units;
0 differing search documents.

### Localization / 30 observed tasks

| Method | R@1 | R@3 | R@5 | R@10 | NDCG@10 | MAP | Edit P | Context R@10 |
|---|---|---|---|---|---|---|---|---|
| BM25 raw text | 0.1222 | 0.3111 | 0.3437 | 0.4742 | 0.3400 | 0.2854 | 0.0833 | 0.4742 |
| BM25 English stopwords | 0.1937 | 0.4020 | 0.4520 | 0.6123 | 0.4485 | 0.3638 | 0.1100 | 0.6123 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 0.0067 | 0.0000 | 0.0000 |
| Lexical only | 0.2333 | 0.4742 | 0.5187 | 0.6845 | 0.5097 | 0.4266 | 0.2262 | 0.6845 |
| + graph | 0.2000 | 0.4409 | 0.5187 | 0.7540 | 0.5134 | 0.4055 | 0.2281 | 0.7540 |
| + source-of-truth projection | 0.1833 | 0.3742 | 0.5187 | 0.7540 | 0.4914 | 0.3794 | 0.2237 | 0.7540 |
| + category prior | 0.1833 | 0.3742 | 0.5187 | 0.7540 | 0.4909 | 0.3790 | 0.2237 | 0.7540 |
| KrosScope full | 0.1833 | 0.3742 | 0.5187 | 0.7262 | 0.4811 | 0.3799 | 0.2286 | 0.7262 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| RECALL_5 | 0.5187 | 0.5187 | 0.0000 | 0.0000 | 0.0000 | INCONCLUSIVE |
| RECALL_10 | 0.7262 | 0.6845 | 0.0417 | -0.0139 | 0.1250 | INCONCLUSIVE |
| NDCG_10 | 0.4811 | 0.5097 | -0.0286 | -0.0781 | 0.0181 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 2000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.2548 | 0.2548 | 0.2270 | 0.1452 | 1989.6333 | 289.5333 |
| Lexical only compiler | 0.3214 | 0.3214 | 0.2548 | 0.1803 | 1987.3000 | 358.6667 |
| BM25 raw text | 0.1722 | 0.1722 | 0.0667 | 0.1810 | 1999.7333 | 362.0000 |
| BM25 English stopwords | 0.2853 | 0.2853 | 0.1214 | 0.2965 | 1999.7667 | 593.0333 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 1999.5000 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.2548 | 0.3214 | -0.0667 | -0.1833 | 0.0389 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.1452 | 0.1803 | -0.0351 | -0.1511 | 0.0693 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 4000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.3103 | 0.3103 | 0.2770 | 0.1748 | 3987.8667 | 697.2000 |
| Lexical only compiler | 0.4012 | 0.4012 | 0.3187 | 0.2187 | 3988.1000 | 872.3000 |
| BM25 raw text | 0.3111 | 0.3111 | 0.1778 | 0.2016 | 3999.8000 | 806.4000 |
| BM25 English stopwords | 0.3909 | 0.3909 | 0.2770 | 0.2595 | 3999.6667 | 1037.7000 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 3999.8667 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.3103 | 0.4012 | -0.0909 | -0.1782 | -0.0226 | SIGNIFICANT_LOSS |
| TOKEN_PRECISION | 0.1748 | 0.2187 | -0.0439 | -0.1140 | 0.0017 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 8000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.4250 | 0.4250 | 0.0861 | 0.0374 | 7994.3667 | 298.8000 |
| Lexical only compiler | 0.4306 | 0.4306 | 0.2639 | 0.0580 | 7966.7667 | 462.0667 |
| BM25 raw text | 0.3389 | 0.3389 | 0.3389 | 0.1291 | 7999.8667 | 1033.1000 |
| BM25 English stopwords | 0.4401 | 0.4401 | 0.4187 | 0.1609 | 7999.7667 | 1287.3000 |
| Path order | 0.0167 | 0.0167 | 0.0167 | 0.0015 | 7999.6333 | 11.6667 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.4250 | 0.4306 | -0.0056 | -0.1167 | 0.1056 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.0374 | 0.0580 | -0.0206 | -0.0368 | -0.0063 | SIGNIFICANT_LOSS |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 16000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.6750 | 0.6750 | 0.3361 | 0.0417 | 15995.8000 | 666.3667 |
| Lexical only compiler | 0.7222 | 0.7222 | 0.4111 | 0.0569 | 15867.1000 | 897.6000 |
| BM25 raw text | 0.4361 | 0.4361 | 0.4361 | 0.0887 | 15999.8667 | 1418.6333 |
| BM25 English stopwords | 0.5956 | 0.5956 | 0.5845 | 0.1090 | 15999.7333 | 1743.7000 |
| Path order | 0.0167 | 0.0167 | 0.0167 | 0.0007 | 15999.4333 | 11.6667 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.6750 | 0.7222 | -0.0472 | -0.1333 | 0.0167 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.0417 | 0.0569 | -0.0152 | -0.0271 | -0.0053 | SIGNIFICANT_LOSS |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

Snapshot corpus: 20213 readable; 0 generated;
0 oversized; 1099 binary; 0 unreadable.

</details>

## kotlinconf-app / TEST

<details>
<summary>Timing, localization and context tables of this group (66 rows)</summary>

Expected 30; recorded 30; measured 30; missing 0; failed 0; rejected 0.
Tier 1 FAIL; complete true; valid true; partial false.
Failures: 
Failure phases: 
Gold files absent from the parent index (counted as misses): 0 in 0 tasks.

| Timing | Samples | Mean ms | Median ms | p95 ms |
|---|---|---|---|---|
| FULL_SCAN | 30 | 14923.9333 | 14882.5000 | 15638.7000 |
| INCREMENTAL | 30 | 6537.3333 | 6856.5000 | 12821.6000 |
| LOCALIZATION | 30 | 601.0000 | 580.5000 | 740.5500 |
| CONTEXT | 30 | 2493.9667 | 2104.0000 | 5348.5000 |
| VERIFICATION | 1 | 16109.0000 | 16109.0000 | 16109.0000 |

Verification: 1 expected; 1 recorded; 1 matching;
0 failed; 0 unavailable; 0 differing units;
0 differing search documents.

### Localization / 30 observed tasks

| Method | R@1 | R@3 | R@5 | R@10 | NDCG@10 | MAP | Edit P | Context R@10 |
|---|---|---|---|---|---|---|---|---|
| BM25 raw text | 0.0548 | 0.2964 | 0.3492 | 0.4242 | 0.2684 | 0.2135 | 0.0800 | 0.4242 |
| BM25 English stopwords | 0.0631 | 0.2464 | 0.3742 | 0.4659 | 0.2912 | 0.2272 | 0.0867 | 0.4659 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 0.0179 | 0.0000 | 0.0000 |
| Lexical only | 0.1250 | 0.2583 | 0.3548 | 0.4853 | 0.3344 | 0.2723 | 0.1359 | 0.4853 |
| + graph | 0.1139 | 0.2583 | 0.3500 | 0.4817 | 0.3226 | 0.2686 | 0.1771 | 0.4817 |
| + source-of-truth projection | 0.1139 | 0.2583 | 0.3500 | 0.4484 | 0.3118 | 0.2668 | 0.1716 | 0.4484 |
| + category prior | 0.1139 | 0.2583 | 0.3500 | 0.4484 | 0.3118 | 0.2667 | 0.1716 | 0.4484 |
| KrosScope full | 0.1139 | 0.2750 | 0.3500 | 0.4484 | 0.3136 | 0.2684 | 0.1671 | 0.4484 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| RECALL_5 | 0.3500 | 0.3548 | -0.0048 | -0.0143 | 0.0000 | INCONCLUSIVE |
| RECALL_10 | 0.4484 | 0.4853 | -0.0369 | -0.1119 | 0.0095 | INCONCLUSIVE |
| NDCG_10 | 0.3136 | 0.3344 | -0.0208 | -0.0512 | 0.0023 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 2000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.3798 | 0.3798 | 0.3798 | 0.1326 | 1990.6000 | 263.5667 |
| Lexical only compiler | 0.3298 | 0.3298 | 0.3298 | 0.1352 | 1988.5333 | 269.0333 |
| BM25 raw text | 0.0964 | 0.0964 | 0.0770 | 0.0651 | 1999.8333 | 130.1667 |
| BM25 English stopwords | 0.1075 | 0.1075 | 0.0964 | 0.0776 | 1999.8667 | 155.1000 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 1999.3667 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.3798 | 0.3298 | 0.0500 | -0.0667 | 0.1667 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.1326 | 0.1352 | -0.0027 | -0.0508 | 0.0394 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 4000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.3825 | 0.3825 | 0.3583 | 0.0774 | 3990.5000 | 308.7333 |
| Lexical only compiler | 0.3179 | 0.3179 | 0.3012 | 0.0837 | 3941.8333 | 329.0667 |
| BM25 raw text | 0.2742 | 0.2742 | 0.1409 | 0.0816 | 3999.8000 | 326.2000 |
| BM25 English stopwords | 0.2603 | 0.2603 | 0.1937 | 0.0903 | 3999.9000 | 361.1333 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 3999.8333 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.3825 | 0.3179 | 0.0647 | 0.0028 | 0.1369 | SIGNIFICANT_WIN |
| TOKEN_PRECISION | 0.0774 | 0.0837 | -0.0063 | -0.0222 | 0.0033 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 8000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.5278 | 0.5278 | 0.3944 | 0.0293 | 7994.8000 | 233.8333 |
| Lexical only compiler | 0.4889 | 0.4889 | 0.4000 | 0.0459 | 7909.6333 | 363.2333 |
| BM25 raw text | 0.3742 | 0.3742 | 0.3742 | 0.0837 | 7999.8000 | 669.4000 |
| BM25 English stopwords | 0.4103 | 0.4103 | 0.3770 | 0.0852 | 7999.8667 | 681.4667 |
| Path order | 0.1048 | 0.1048 | 0.0881 | 0.0090 | 7999.4333 | 71.8000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.5278 | 0.4889 | 0.0389 | -0.0944 | 0.1667 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.0293 | 0.0459 | -0.0167 | -0.0315 | -0.0040 | SIGNIFICANT_LOSS |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 16000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.7282 | 0.7282 | 0.5782 | 0.0359 | 15996.1000 | 574.1333 |
| Lexical only compiler | 0.5929 | 0.5929 | 0.5595 | 0.0462 | 15805.4667 | 735.4667 |
| BM25 raw text | 0.4159 | 0.4159 | 0.4159 | 0.0467 | 15999.8333 | 746.9667 |
| BM25 English stopwords | 0.4409 | 0.4409 | 0.4409 | 0.0503 | 15999.9000 | 805.1333 |
| Path order | 0.1714 | 0.1714 | 0.1714 | 0.0221 | 15999.0333 | 353.5000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.7282 | 0.5929 | 0.1353 | 0.0131 | 0.2603 | SIGNIFICANT_WIN |
| TOKEN_PRECISION | 0.0359 | 0.0462 | -0.0103 | -0.0211 | -0.0016 | SIGNIFICANT_LOSS |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

Snapshot corpus: 21350 readable; 0 generated;
28 oversized; 1110 binary; 0 unreadable.

</details>

## nowinandroid / DEV

<details>
<summary>Timing, localization and context tables of this group (66 rows)</summary>

Expected 30; recorded 30; measured 30; missing 0; failed 0; rejected 0.
Tier 1 FAIL; complete true; valid true; partial false.
Failures: 
Failure phases: 
Gold files absent from the parent index (counted as misses): 0 in 0 tasks.

| Timing | Samples | Mean ms | Median ms | p95 ms |
|---|---|---|---|---|
| FULL_SCAN | 30 | 21496.1000 | 21378.5000 | 22322.7500 |
| INCREMENTAL | 30 | 9350.7333 | 10081.0000 | 14946.1000 |
| LOCALIZATION | 30 | 576.7667 | 543.5000 | 868.0000 |
| CONTEXT | 30 | 1871.1667 | 1705.0000 | 2529.2000 |
| VERIFICATION | 1 | 22321.0000 | 22321.0000 | 22321.0000 |

Verification: 1 expected; 1 recorded; 1 matching;
0 failed; 0 unavailable; 0 differing units;
0 differing search documents.

### Localization / 30 observed tasks

| Method | R@1 | R@3 | R@5 | R@10 | NDCG@10 | MAP | Edit P | Context R@10 |
|---|---|---|---|---|---|---|---|---|
| BM25 raw text | 0.1381 | 0.3810 | 0.4571 | 0.5222 | 0.3750 | 0.3286 | 0.0967 | 0.5222 |
| BM25 English stopwords | 0.1492 | 0.3810 | 0.4571 | 0.5389 | 0.3960 | 0.3466 | 0.1000 | 0.5389 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 0.0094 | 0.0000 | 0.0000 |
| Lexical only | 0.1937 | 0.2937 | 0.4206 | 0.5008 | 0.3540 | 0.3075 | 0.1458 | 0.5008 |
| + graph | 0.1492 | 0.3159 | 0.4206 | 0.5675 | 0.3684 | 0.3089 | 0.2122 | 0.5675 |
| + source-of-truth projection | 0.1992 | 0.3659 | 0.4706 | 0.5675 | 0.4044 | 0.3520 | 0.2566 | 0.5675 |
| + category prior | 0.1992 | 0.3659 | 0.4706 | 0.5675 | 0.4088 | 0.3573 | 0.2144 | 0.5675 |
| KrosScope full | 0.1992 | 0.3659 | 0.4706 | 0.5675 | 0.4097 | 0.3590 | 0.2174 | 0.5675 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| RECALL_5 | 0.4706 | 0.4206 | 0.0500 | 0.0000 | 0.1333 | INCONCLUSIVE |
| RECALL_10 | 0.5675 | 0.5008 | 0.0667 | 0.0000 | 0.1500 | INCONCLUSIVE |
| NDCG_10 | 0.4097 | 0.3540 | 0.0557 | -0.0156 | 0.1463 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 2000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.3706 | 0.3706 | 0.2659 | 0.1380 | 1991.3667 | 275.0333 |
| Lexical only compiler | 0.2873 | 0.2873 | 0.1825 | 0.1134 | 1989.3000 | 226.0000 |
| BM25 raw text | 0.2960 | 0.2960 | 0.1849 | 0.1795 | 1999.0000 | 358.5333 |
| BM25 English stopwords | 0.3405 | 0.3405 | 0.2294 | 0.1937 | 1999.0000 | 386.8667 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 1999.8333 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.3706 | 0.2873 | 0.0833 | 0.0000 | 0.1833 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.1380 | 0.1134 | 0.0246 | 0.0016 | 0.0530 | SIGNIFICANT_WIN |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 4000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.4381 | 0.4381 | 0.4048 | 0.1282 | 3990.7333 | 511.4333 |
| Lexical only compiler | 0.3881 | 0.3881 | 0.3548 | 0.1209 | 3988.5000 | 482.0667 |
| BM25 raw text | 0.3230 | 0.3230 | 0.3071 | 0.1213 | 3999.9000 | 485.3000 |
| BM25 English stopwords | 0.3897 | 0.3897 | 0.3738 | 0.1344 | 3999.9333 | 537.7667 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 3999.1000 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.4381 | 0.3881 | 0.0500 | -0.0111 | 0.1389 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.1282 | 0.1209 | 0.0072 | -0.0046 | 0.0202 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 8000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.3913 | 0.3913 | 0.1754 | 0.0326 | 7994.5333 | 260.7000 |
| Lexical only compiler | 0.4579 | 0.4579 | 0.2698 | 0.0411 | 7988.6333 | 327.8667 |
| BM25 raw text | 0.5000 | 0.5000 | 0.5000 | 0.0978 | 7999.7667 | 782.2667 |
| BM25 English stopwords | 0.5000 | 0.5000 | 0.5000 | 0.0978 | 7999.8667 | 782.2667 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 7999.7333 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.3913 | 0.4579 | -0.0667 | -0.1667 | 0.0000 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.0326 | 0.0411 | -0.0084 | -0.0198 | 0.0012 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 16000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.5897 | 0.5897 | 0.4683 | 0.0370 | 15994.2667 | 592.1333 |
| Lexical only compiler | 0.6508 | 0.6508 | 0.5675 | 0.0485 | 15226.0333 | 763.7333 |
| BM25 raw text | 0.5667 | 0.5667 | 0.5667 | 0.0552 | 15998.9333 | 883.0333 |
| BM25 English stopwords | 0.5833 | 0.5833 | 0.5833 | 0.0562 | 15999.4333 | 899.3000 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 15999.8667 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.5897 | 0.6508 | -0.0611 | -0.1444 | 0.0000 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.0370 | 0.0485 | -0.0114 | -0.0209 | -0.0037 | SIGNIFICANT_LOSS |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

Snapshot corpus: 16170 readable; 0 generated;
30 oversized; 4578 binary; 0 unreadable.

</details>

## nowinandroid / TEST

<details>
<summary>Timing, localization and context tables of this group (66 rows)</summary>

Expected 30; recorded 30; measured 30; missing 0; failed 0; rejected 0.
Tier 1 FAIL; complete true; valid true; partial false.
Failures: 
Failure phases: 
Gold files absent from the parent index (counted as misses): 0 in 0 tasks.

| Timing | Samples | Mean ms | Median ms | p95 ms |
|---|---|---|---|---|
| FULL_SCAN | 30 | 21095.6333 | 21837.5000 | 22628.9500 |
| INCREMENTAL | 30 | 10675.0333 | 10312.5000 | 15803.5000 |
| LOCALIZATION | 30 | 569.3667 | 534.0000 | 812.3500 |
| CONTEXT | 30 | 1749.4000 | 1652.5000 | 2325.1500 |
| VERIFICATION | 1 | 19555.0000 | 19555.0000 | 19555.0000 |

Verification: 1 expected; 1 recorded; 1 matching;
0 failed; 0 unavailable; 0 differing units;
0 differing search documents.

### Localization / 30 observed tasks

| Method | R@1 | R@3 | R@5 | R@10 | NDCG@10 | MAP | Edit P | Context R@10 |
|---|---|---|---|---|---|---|---|---|
| BM25 raw text | 0.1389 | 0.2122 | 0.2594 | 0.3594 | 0.2449 | 0.2114 | 0.0567 | 0.3594 |
| BM25 English stopwords | 0.1389 | 0.2206 | 0.3011 | 0.4011 | 0.2657 | 0.2178 | 0.0633 | 0.4011 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 0.0092 | 0.0000 | 0.0000 |
| Lexical only | 0.2633 | 0.3200 | 0.4000 | 0.4400 | 0.3714 | 0.3449 | 0.2880 | 0.4400 |
| + graph | 0.2967 | 0.3200 | 0.4000 | 0.4483 | 0.3891 | 0.3715 | 0.2971 | 0.4483 |
| + source-of-truth projection | 0.2633 | 0.3200 | 0.4000 | 0.4483 | 0.3721 | 0.3490 | 0.3049 | 0.4483 |
| + category prior | 0.2633 | 0.3200 | 0.3933 | 0.4483 | 0.3698 | 0.3448 | 0.3049 | 0.4483 |
| KrosScope full | 0.2633 | 0.3200 | 0.3933 | 0.4817 | 0.3792 | 0.3464 | 0.2979 | 0.4817 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| RECALL_5 | 0.3933 | 0.4000 | -0.0067 | -0.0200 | 0.0000 | INCONCLUSIVE |
| RECALL_10 | 0.4817 | 0.4400 | 0.0417 | 0.0000 | 0.1167 | INCONCLUSIVE |
| NDCG_10 | 0.3792 | 0.3714 | 0.0079 | -0.0128 | 0.0335 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 2000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.2683 | 0.2683 | 0.2350 | 0.1385 | 1994.5000 | 276.2000 |
| Lexical only compiler | 0.3350 | 0.3350 | 0.2683 | 0.1438 | 1988.8000 | 285.5667 |
| BM25 raw text | 0.1789 | 0.1789 | 0.1122 | 0.1046 | 1999.7000 | 209.2667 |
| BM25 English stopwords | 0.1872 | 0.1872 | 0.1206 | 0.1114 | 1999.7333 | 222.8667 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 1999.8000 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.2683 | 0.3350 | -0.0667 | -0.1667 | 0.0000 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.1385 | 0.1438 | -0.0053 | -0.0147 | -0.0004 | SIGNIFICANT_LOSS |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 4000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.4150 | 0.4150 | 0.4067 | 0.1223 | 3992.1000 | 488.5333 |
| Lexical only compiler | 0.3567 | 0.3567 | 0.3567 | 0.1168 | 3988.6667 | 466.0000 |
| BM25 raw text | 0.2122 | 0.2122 | 0.1789 | 0.0633 | 3999.7667 | 253.0333 |
| BM25 English stopwords | 0.2261 | 0.2261 | 0.1928 | 0.0765 | 3999.7333 | 305.9000 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 3999.8000 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.4150 | 0.3567 | 0.0583 | 0.0000 | 0.1417 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.1223 | 0.1168 | 0.0055 | -0.0002 | 0.0140 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 8000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.5317 | 0.5317 | 0.3750 | 0.0526 | 7995.7667 | 420.8667 |
| Lexical only compiler | 0.5317 | 0.5317 | 0.4250 | 0.0585 | 7939.0333 | 467.7333 |
| BM25 raw text | 0.2678 | 0.2678 | 0.2344 | 0.0563 | 7999.7667 | 450.2000 |
| BM25 English stopwords | 0.3094 | 0.3094 | 0.2761 | 0.0593 | 7999.8000 | 474.4333 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 7999.8000 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.5317 | 0.5317 | 0.0000 | 0.0000 | 0.0000 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.0526 | 0.0585 | -0.0059 | -0.0161 | 0.0001 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 16000 / 30 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.6233 | 0.6233 | 0.4900 | 0.0385 | 15994.8667 | 616.5333 |
| Lexical only compiler | 0.5817 | 0.5817 | 0.5733 | 0.0437 | 15552.6667 | 695.3667 |
| BM25 raw text | 0.3344 | 0.3344 | 0.3344 | 0.0395 | 15999.4333 | 631.8000 |
| BM25 English stopwords | 0.3678 | 0.3678 | 0.3678 | 0.0402 | 15999.5000 | 642.4333 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 15999.8333 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.6233 | 0.5817 | 0.0417 | 0.0000 | 0.1167 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.0385 | 0.0437 | -0.0051 | -0.0109 | -0.0004 | SIGNIFICANT_LOSS |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

Snapshot corpus: 16730 readable; 0 generated;
30 oversized; 4778 binary; 0 unreadable.

</details>

## Pooled / DEV

<details>
<summary>Timing, localization and context tables of this group (66 rows)</summary>

Expected 60; recorded 60; measured 60; missing 0; failed 0; rejected 0.
Tier 1 FAIL; complete true; valid true; partial false.
Failures: 
Failure phases: 
Gold files absent from the parent index (counted as misses): 0 in 0 tasks.

| Timing | Samples | Mean ms | Median ms | p95 ms |
|---|---|---|---|---|
| FULL_SCAN | 60 | 19095.6333 | 18914.5000 | 21815.0500 |
| INCREMENTAL | 60 | 9835.9833 | 10528.0000 | 14764.3000 |
| LOCALIZATION | 60 | 558.0000 | 531.5000 | 749.7000 |
| CONTEXT | 60 | 2751.1500 | 1839.0000 | 5233.5000 |
| VERIFICATION | 3 | 18114.3333 | 17173.0000 | 21806.2000 |

Verification: 3 expected; 3 recorded; 3 matching;
0 failed; 0 unavailable; 0 differing units;
0 differing search documents.

### Localization / 60 observed tasks

| Method | R@1 | R@3 | R@5 | R@10 | NDCG@10 | MAP | Edit P | Context R@10 |
|---|---|---|---|---|---|---|---|---|
| BM25 raw text | 0.1302 | 0.3460 | 0.4004 | 0.4982 | 0.3575 | 0.3070 | 0.0900 | 0.4982 |
| BM25 English stopwords | 0.1714 | 0.3915 | 0.4546 | 0.5756 | 0.4222 | 0.3552 | 0.1050 | 0.5756 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 0.0081 | 0.0000 | 0.0000 |
| Lexical only | 0.2135 | 0.3839 | 0.4696 | 0.5927 | 0.4319 | 0.3671 | 0.1860 | 0.5927 |
| + graph | 0.1746 | 0.3784 | 0.4696 | 0.6607 | 0.4409 | 0.3572 | 0.2201 | 0.6607 |
| + source-of-truth projection | 0.1913 | 0.3700 | 0.4946 | 0.6607 | 0.4479 | 0.3657 | 0.2402 | 0.6607 |
| + category prior | 0.1913 | 0.3700 | 0.4946 | 0.6607 | 0.4498 | 0.3681 | 0.2191 | 0.6607 |
| KrosScope full | 0.1913 | 0.3700 | 0.4946 | 0.6468 | 0.4454 | 0.3694 | 0.2230 | 0.6468 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| RECALL_5 | 0.4946 | 0.4696 | 0.0250 | 0.0000 | 0.0667 | INCONCLUSIVE |
| RECALL_10 | 0.6468 | 0.5927 | 0.0542 | 0.0083 | 0.1139 | SIGNIFICANT_WIN |
| NDCG_10 | 0.4454 | 0.4319 | 0.0135 | -0.0312 | 0.0655 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 2000 / 60 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.3127 | 0.3127 | 0.2464 | 0.1416 | 1990.5000 | 282.2833 |
| Lexical only compiler | 0.3044 | 0.3044 | 0.2187 | 0.1468 | 1988.3000 | 292.3333 |
| BM25 raw text | 0.2341 | 0.2341 | 0.1258 | 0.1803 | 1999.3667 | 360.2667 |
| BM25 English stopwords | 0.3129 | 0.3129 | 0.1754 | 0.2451 | 1999.3833 | 489.9500 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 1999.6667 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.3127 | 0.3044 | 0.0083 | -0.0667 | 0.0833 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.1416 | 0.1468 | -0.0052 | -0.0647 | 0.0499 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 4000 / 60 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.3742 | 0.3742 | 0.3409 | 0.1515 | 3989.3000 | 604.3167 |
| Lexical only compiler | 0.3946 | 0.3946 | 0.3367 | 0.1698 | 3988.3000 | 677.1833 |
| BM25 raw text | 0.3171 | 0.3171 | 0.2425 | 0.1615 | 3999.8500 | 645.8500 |
| BM25 English stopwords | 0.3903 | 0.3903 | 0.3254 | 0.1969 | 3999.8000 | 787.7333 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 3999.4833 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.3742 | 0.3946 | -0.0204 | -0.0780 | 0.0379 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.1515 | 0.1698 | -0.0183 | -0.0539 | 0.0064 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 8000 / 60 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.4081 | 0.4081 | 0.1308 | 0.0350 | 7994.4500 | 279.7500 |
| Lexical only compiler | 0.4442 | 0.4442 | 0.2669 | 0.0495 | 7977.7000 | 394.9667 |
| BM25 raw text | 0.4194 | 0.4194 | 0.4194 | 0.1135 | 7999.8167 | 907.6833 |
| BM25 English stopwords | 0.4700 | 0.4700 | 0.4593 | 0.1294 | 7999.8167 | 1034.7833 |
| Path order | 0.0083 | 0.0083 | 0.0083 | 0.0007 | 7999.6833 | 5.8333 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.4081 | 0.4442 | -0.0361 | -0.1083 | 0.0333 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.0350 | 0.0495 | -0.0145 | -0.0243 | -0.0056 | SIGNIFICANT_LOSS |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 16000 / 60 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.6323 | 0.6323 | 0.4022 | 0.0393 | 15995.0333 | 629.2500 |
| Lexical only compiler | 0.6865 | 0.6865 | 0.4893 | 0.0527 | 15546.5667 | 830.6667 |
| BM25 raw text | 0.5014 | 0.5014 | 0.5014 | 0.0719 | 15999.4000 | 1150.8333 |
| BM25 English stopwords | 0.5895 | 0.5895 | 0.5839 | 0.0826 | 15999.5833 | 1321.5000 |
| Path order | 0.0083 | 0.0083 | 0.0083 | 0.0004 | 15999.6500 | 5.8333 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.6323 | 0.6865 | -0.0542 | -0.1111 | -0.0069 | SIGNIFICANT_LOSS |
| TOKEN_PRECISION | 0.0393 | 0.0527 | -0.0133 | -0.0206 | -0.0067 | SIGNIFICANT_LOSS |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

Snapshot corpus: 36383 readable; 0 generated;
30 oversized; 5677 binary; 0 unreadable.

</details>

## Pooled / TEST

<details>
<summary>Timing, localization and context tables of this group (66 rows)</summary>

Expected 60; recorded 60; measured 60; missing 0; failed 0; rejected 0.
Tier 1 FAIL; complete true; valid true; partial false.
Failures: 
Failure phases: 
Gold files absent from the parent index (counted as misses): 0 in 0 tasks.

| Timing | Samples | Mean ms | Median ms | p95 ms |
|---|---|---|---|---|
| FULL_SCAN | 60 | 18009.7833 | 17134.0000 | 22240.5500 |
| INCREMENTAL | 60 | 8606.1833 | 10068.0000 | 14823.1500 |
| LOCALIZATION | 60 | 585.1833 | 566.5000 | 773.9500 |
| CONTEXT | 60 | 2121.6833 | 1834.5000 | 3723.6000 |
| VERIFICATION | 2 | 17832.0000 | 17832.0000 | 19382.7000 |

Verification: 2 expected; 2 recorded; 2 matching;
0 failed; 0 unavailable; 0 differing units;
0 differing search documents.

### Localization / 60 observed tasks

| Method | R@1 | R@3 | R@5 | R@10 | NDCG@10 | MAP | Edit P | Context R@10 |
|---|---|---|---|---|---|---|---|---|
| BM25 raw text | 0.0968 | 0.2543 | 0.3043 | 0.3918 | 0.2567 | 0.2124 | 0.0683 | 0.3918 |
| BM25 English stopwords | 0.1010 | 0.2335 | 0.3377 | 0.4335 | 0.2785 | 0.2225 | 0.0750 | 0.4335 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 0.0135 | 0.0000 | 0.0000 |
| Lexical only | 0.1942 | 0.2892 | 0.3774 | 0.4627 | 0.3529 | 0.3086 | 0.2119 | 0.4627 |
| + graph | 0.2053 | 0.2892 | 0.3750 | 0.4650 | 0.3558 | 0.3200 | 0.2371 | 0.4650 |
| + source-of-truth projection | 0.1886 | 0.2892 | 0.3750 | 0.4484 | 0.3420 | 0.3079 | 0.2382 | 0.4484 |
| + category prior | 0.1886 | 0.2892 | 0.3717 | 0.4484 | 0.3408 | 0.3058 | 0.2382 | 0.4484 |
| KrosScope full | 0.1886 | 0.2975 | 0.3717 | 0.4650 | 0.3464 | 0.3074 | 0.2325 | 0.4650 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| RECALL_5 | 0.3717 | 0.3774 | -0.0057 | -0.0148 | 0.0000 | INCONCLUSIVE |
| RECALL_10 | 0.4650 | 0.4627 | 0.0024 | -0.0470 | 0.0506 | INCONCLUSIVE |
| NDCG_10 | 0.3464 | 0.3529 | -0.0064 | -0.0253 | 0.0114 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 2000 / 60 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.3240 | 0.3240 | 0.3074 | 0.1355 | 1992.5500 | 269.8833 |
| Lexical only compiler | 0.3324 | 0.3324 | 0.2990 | 0.1395 | 1988.6667 | 277.3000 |
| BM25 raw text | 0.1377 | 0.1377 | 0.0946 | 0.0849 | 1999.7667 | 169.7167 |
| BM25 English stopwords | 0.1474 | 0.1474 | 0.1085 | 0.0945 | 1999.8000 | 188.9833 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 1999.5833 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.3240 | 0.3324 | -0.0083 | -0.0833 | 0.0667 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.1355 | 0.1395 | -0.0040 | -0.0283 | 0.0175 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 4000 / 60 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.3988 | 0.3988 | 0.3825 | 0.0998 | 3991.3000 | 398.6333 |
| Lexical only compiler | 0.3373 | 0.3373 | 0.3289 | 0.1002 | 3965.2500 | 397.5333 |
| BM25 raw text | 0.2432 | 0.2432 | 0.1599 | 0.0724 | 3999.7833 | 289.6167 |
| BM25 English stopwords | 0.2432 | 0.2432 | 0.1932 | 0.0834 | 3999.8167 | 333.5167 |
| Path order | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 3999.8167 | 0.0000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.3988 | 0.3373 | 0.0615 | 0.0157 | 0.1139 | SIGNIFICANT_WIN |
| TOKEN_PRECISION | 0.0998 | 0.1002 | -0.0004 | -0.0096 | 0.0067 | INCONCLUSIVE |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 8000 / 60 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.5297 | 0.5297 | 0.3847 | 0.0409 | 7995.2833 | 327.3500 |
| Lexical only compiler | 0.5103 | 0.5103 | 0.4125 | 0.0522 | 7924.3333 | 415.4833 |
| BM25 raw text | 0.3210 | 0.3210 | 0.3043 | 0.0700 | 7999.7833 | 559.8000 |
| BM25 English stopwords | 0.3599 | 0.3599 | 0.3265 | 0.0722 | 7999.8333 | 577.9500 |
| Path order | 0.0524 | 0.0524 | 0.0440 | 0.0045 | 7999.6167 | 35.9000 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.5297 | 0.5103 | 0.0194 | -0.0500 | 0.0833 | INCONCLUSIVE |
| TOKEN_PRECISION | 0.0409 | 0.0522 | -0.0113 | -0.0202 | -0.0037 | SIGNIFICANT_LOSS |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

### Context 16000 / 60 observed tasks

| Method | Gold recall | File recall | Full-file recall | Token precision | Mean tokens | Mean gold tokens |
|---|---|---|---|---|---|---|
| Full retrieval compiler | 0.6758 | 0.6758 | 0.5341 | 0.0372 | 15995.4833 | 595.3333 |
| Lexical only compiler | 0.5873 | 0.5873 | 0.5664 | 0.0449 | 15679.0667 | 715.4167 |
| BM25 raw text | 0.3752 | 0.3752 | 0.3752 | 0.0431 | 15999.6333 | 689.3833 |
| BM25 English stopwords | 0.4043 | 0.4043 | 0.4043 | 0.0452 | 15999.7000 | 723.7833 |
| Path order | 0.0857 | 0.0857 | 0.0857 | 0.0110 | 15999.4333 | 176.7500 |

| Metric | Candidate mean | Baseline mean | Paired delta | Lower 95% | Upper 95% | Outcome |
|---|---|---|---|---|---|---|
| GOLD_CONTEXT_RECALL | 0.6758 | 0.5873 | 0.0885 | 0.0194 | 0.1625 | SIGNIFICANT_WIN |
| TOKEN_PRECISION | 0.0372 | 0.0449 | -0.0077 | -0.0136 | -0.0027 | SIGNIFICANT_LOSS |

Paired percentile bootstrap: 10000 resamples,
fixed seed 20261005.
Intervals use linear interpolation at the 2.5th and 97.5th percentiles.
Zero is excluded only for a significant win or loss. Each task has equal weight.
Task pairs and settings are in JSON so intervals can be reproduced.

Snapshot corpus: 38080 readable; 0 generated;
58 oversized; 5888 binary; 0 unreadable.

</details>
