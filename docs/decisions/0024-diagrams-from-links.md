# ADR 0024: Diagrams drawn only from stored links

Revised 2026-11-25: the symbol neighbourhood builder and the map diagram panel are gone. A symbol has one
diagram, the flow of a declaration, shared by the command and the explorer page.

Revised 2026-11-24: modules and components are drawn in layers, reduced, with counted omissions

Revised 2026-11-24: the symbol diagram is the flow of a declaration

Status: Accepted · Date: 2026-11-22

## Problem

Someone changing a declaration needs to follow its whole flow across modules, down to where it leaves the project,
and see that same flow as a sequence. A list of neighbours does not explain which declarations share a class, file or
module, where an interface passes execution to an implementation, or which callback was only passed on. A picture
must stay bounded and say what it knows it left out. It must never claim control flow that the index does not hold.

## Options considered

1. Ship Graphviz or PlantUML. Rejected: an extra program and an output that the map cannot draw itself.
2. Traverse the entire workspace graph. Rejected: work would grow with the index rather than the selected flow.
3. Reanalyse source for runtime control flow. Rejected: branches and loops are absent from stored links, and
   [ADR 0005](0005-evidence-and-resolution-states.md) forbids upgrading the evidence.
4. A bounded declaration walk over stored links, with a shared flow model and independent emitters. Chosen.

## Decision

`flowKind` in `FlowKindOf.kt` is the single eligibility rule: types get type-level flows; supported callables, Kotlin
properties, Java fields and contracts get declaration flows. Constructors and unsupported selections are refused.
The command `diagram symbol NODE` builds `FlowRequest` and prints that flow. Modules and components use
`DiagramRequest` and the structural emitters described below.

### Modules and components

Modules use only declared dependencies between modules. Declarations of one ordered pair share one line. A pair
is production if any declaration is production; otherwise it is test-only. Module paths supply the labels. The
first part of a multi-part colon path supplies the group. Groups belong to repositories; captions name the
repository when needed. A root project reads `root project`.

Production cycles and shortcuts are computed with `diagram/layers`. Cycle lines are always drawn, with heavy
arrows. A shortcut is a line already given by another production path. Leaving shortcuts out makes the picture
readable without losing reachability. Test-only lines are omitted by default; they affect neither cycles nor
shortcuts. `--all` draws shortcuts, `--tests` draws test-only lines dashed, and `--unresolved` draws dotted lines
to reason boxes. Unresolved and not analysed declarations are counted when left out.

A module selection opens its neighbourhood in either direction, with test-only steps only when requested. A group
selection opens its members, ignores depth, and counts pairs entering and leaving the group. Reduction is decided
inside the selected picture. A path outside the picture cannot explain why a visible line disappeared. With no
selection and more than 40 modules, one box represents each group; ungrouped modules keep their own boxes.
Dependencies inside a group are counted. Opening its name shows its modules.

Components use resolved dependency and binding links between different repositories. They have one line per
source, relation kind and sub-kind, and target. `LinkWords` supplies words read from source to target. Exact lines
are solid and likely lines dashed. Unresolved links follow `--unresolved`. Components have no test-only or shortcut
reduction. Module diagrams run top to bottom; components run left to right. Both text emitters put boxes without
a drawn line under `not connected` when other boxes have lines. When every box has no line, boxes stay in their
groups or stand plain. JSON keeps their real group.

The picture owns its omissions. They count shortcut pairs, test-only pairs, unresolved declarations, pairs inside
group boxes, and pairs crossing a selected group's boundary. Links without an eligible module or repository end,
and links inside one such node, keep separate counts. Line and character cuts drop lines from the end, then boxes
without a drawn line, preserving the selection. The title counts modules or repositories and drawn pairs or
connections. Comments give only the used key marks and nonzero counts; budget comments name the limit that cut
last.

`diagram/emit/structure` holds `StructureMermaid` and `StructureDot`. They print the model as supplied. The builder
measures the Mermaid source, including comments and its closing newline, for every output format. JSON requests
test-only, shortcut and unresolved lines regardless of the three drawing options, then applies the selected scope,
grouping and budgets. Programs can inspect every eligible line and its `isTest`, `isShortcut` and `isCycle` flags
without scraping drawing text. False flags and other default-valued optional fields are absent. Evidence counts
remain in `byEvidence` and `byState`; `label` is the relation kind and optional sub-kind, and component `words`
hold the line wording. `legend` is the variable list of used key sentences and `title` is the plain title sentence.

### Walk and layout

The walk follows calls, passed callbacks, native bindings, served routes, loads, generated declarations, their source
of truth, cross-home property reads, and the table that a data-access method queries (a database box that the walk
does not follow). An interface declaration follows its implementations. Test-support module
implementations are counted per declaration instead of walked. A callback reached only by a passed-on edge is shown
without expanding its body; a later actual call can activate it. Production starters are incoming entries into the
selection, including calls through overridden declarations. Tests that start it are counted separately.

The traversal is breadth first, reopens a declaration when a shorter path is found, and deduplicates boxes by symbol
identity. It omits reciprocal chart arrows. The ordered steps visit call sites depth first, retain repeats without
expanding them again, and place outside names at their recorded position. This is call-site order, not an execution
trace: it establishes no branches, loops, early exits or choice of implementation at runtime.

The default declaration request has no depth limit, 26 boxes and at most four production starters. Explicit depth
cuts after N levels, including depth zero. The counted reader permits at most 1,200 calls. Type-level flows walk at
most fourteen member functions, with their own bounded walks, then aggregate into owning types and files. The walk
enforces the requested box cap, including direct selected steps, and retains the selection. Type
aggregation counts omitted declaration calls and original starter identities before they collapse into groups.
The command walks again with smaller caps if the Mermaid source exceeds `--characters`, trying caps in descending
order and taking the first that fits, the largest fitting cap. Source lengths are not monotone because omission
text can grow, so binary search is invalid. A walk drawing fewer boxes than its cap skips equivalent caps down to
its drawn box count. A fitting request needs one walk; otherwise at most `--boxes` walks are needed. If no cap fits,
it reports the smallest source length seen across all caps.
The walk alone produces omissions, order and repeat flags; emitters and the service never reconstruct them.

One band represents one module, qualified by its repository where needed. Strongly connected groups and downstream
layers determine rows. Emitters retain band order and row order. A box carries its symbol identity, home label,
stable `homeKey`, `homeKind`, full name, role and proof. It is never shortened. The selection has a heavier border.
Returning-state boxes and arrows are an
optional overlay: state properties read by starters are followed back through homes reached by the main flow, within
separate bounds, and are marked as state.

### Roles and names

| Role | Proof | Mermaid shape |
|---|---|---|
| UI function | Stored `@Composable` annotation | rounded box |
| view model | Stored `@HiltViewModel` annotation | hexagon |
| database access | Room/SQLDelight kind or Room `@Dao`, `@Entity`, `@Database` | cylinder |
| interface | Kotlin/Java interface kind | box with double sides |
| class | Declared type kind, absent a more specific role | box |
| function | Callable kind, excluding constructors | box with round ends |
| property | Kotlin property or Java field kind | slanted box |
| test | Stored test flag | trapezoid |
| generated or native | Generated origin or another producer's generated surface kind | box with a point |

Role checks have an order: database surface kinds precede generated origins; for Kotlin/Java declarations, annotations
and test flags precede plain declaration kinds. Functions can inherit a proved role from their declaring type. A
class name, suffix or guessed naming convention establishes no role. The proof is retained in JSON.

Names show the home (declaring class or file) above the declaration. Parameter suffixes distinguish overloads only
when needed in the picture. Schema declarations keep their domain names. A box without a separate home shows its
name alone. Mermaid and DOT escape label syntax, preserving the inserted line break and the full name.

### Arrows, sequence and boundary

`RoleWords` owns role words shared with the map; shape words live with their emitter and precede the role in the
key, such as `rounded box = UI function` and `box with a point = generated or native`. DOT uses `tabbed box` for UI
functions and `rounded box` for functions.

`FlowWords` owns the arrow words for reuse by the map, read from source to target: calls (unlabelled), passes on,
implemented by, implemented natively by, served by, loads, generates, generated from, queries, reads. Passing on,
implementation and reads use dotted arrows; the others are solid.
Outside names use a separate dashed box and a plain line without an
arrowhead (`---` in Mermaid, `arrowhead=none` in DOT), with up to four names and `+N` for the rest. Its key line is
`plain line = outside names of this box`. A root project band prints `root project` in a single-repository index,
or its repository name in a multi-repository index.

A sequence has one participant per stable home identity and band, in first-appearance order: types use their simple
name, files with one flow declaration use its name and suffix, and other files keep their file name.
Equal labels repeatedly add the first differing qualifier, retaining earlier additions: types try band, enclosing types,
package, repository; single-declaration files try band, file name, folder, repository; other files try band, folder,
repository; generators try band, repository.
When no remaining qualifier differs, number the group in first-appearance order from the second member:
`Fake`, `Fake (2)`, `Fake (3)`; keep numbers inside existing parentheses, as in `Fake (:core:data, 2)`.
Qualifiers come only from the walk's stable identities, home kinds, bands and declaring types; enclosing types precede
the name, while other additions share comma-separated parentheses, such as `read (Actions.kt, src)`.
It sends messages to itself within a home. Sequence messages are solid or dashed, as their key states. Calls use the
called name, implementation steps say `implemented by`, and
other non-call kinds follow the command's documented message rules. Outside steps become notes beside participants.
Type-level sequences and DOT sequences are refused. JSON always carries the entire Flow with its ordered steps,
even with `--sequence`.

The boundary is the indexed project. Calls into libraries are stored as a written name only when the index was made
without a classpath. With a classpath the Kotlin analyzer stores nothing for them, so the flow shows no names that
leave the project there. Missing stored links cannot be recovered by rendering.

### Counts and presentation

A cut box ends in `+1 call` or `+N calls`. Every counted phrase uses `FlowCount.of` to select singular or plural,
including `1 test that starts it`, `1 implementation in test-support modules`, `1 property` and `1 member function`.
Titles start with `Flow of` or `Sequence of`; both give the drawn box count and known undrawn calls and starters
when cut. Starter cuts remain visible when calls are also cut. Exhaustion explicitly
says `the read limit ended the walk`, without inventing counts for unread work. Comment lines contain the key for only
the shapes and line styles used, then nonzero counts: calls not drawn, tests that start it, starters not drawn,
test-support implementations per box, state properties not drawn or not searched, and member functions not walked.
Defaults are absent from JSON; every flow field has a schema
description, generated from serialization descriptors and the benchmark description tables.

The service exposes `KrosScope.flow` beside `diagram`, using the same load/index checks and diagram progress stage.
The CLI and served command run the same parser. Eligibility and option-combination errors are checked before
forwarding, and ambiguity uses the shared `NodeAnswer` table with text-only `path:line` computation.

### Browser explorer

The old map diagram panel and its symbol neighbourhood builder have been removed.
The browser explorer reads server-computed flow and sequence pictures from the indexed declaration flow.
Its answers are private to the page, as recorded in [ADR 0021](0021-browser-map.md).
Module and component commands keep the structural picture described above.

## Evidence and consequences

Emitter tests and hand-written goldens cover declaration, type, returning state, sequence, escaping, role shapes,
relationship kinds, participant identity and nonzero counts. CLI tests cover all formats, budgets, new flags,
eligibility, outcomes and client-side refusals; served tests compare local and server bytes. Schema tests require a
description for every flow field and confine descriptions to the diagram and flow schemas.

A flow remains as complete as the stored index and the counted reads. Its roles have explicit proofs, its layout and
text are deterministic, and its omissions distinguish counted absence from unread uncertainty. It adds no layout
program or dependency. The browser explorer and the command both read declaration flows.

## Reversal cost

Low for the command path and its emitters. The browser explorer also uses declaration flows, so removing the shared
flow model requires changing its answers. Module and component diagrams remain independent.
