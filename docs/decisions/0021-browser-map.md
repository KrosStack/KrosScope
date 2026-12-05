# ADR 0021: A read-only code explorer in the browser, served by `serve --map`

Status: Accepted · Date: 2026-10-30

## Revision: 2026-11-25

The circle map was replaced by the code explorer. The server computes every model and the page only draws it.
The page reads the explorer routes: `api/tree`, `api/select`, `api/search`, `api/key`, `api/uses`, `api/hierarchy`,
`api/inside`, `api/inside/pair`, `api/flow`, `api/sequence`, `api/affects`, `api/tasks` and the event stream.
The decision still holds: read only, loopback, a token, no dependency, no build step, and no offer through
`kscope service`.

## In short

- **A view, not a tool.** `kscope serve --map` serves the code explorer to a browser: browse the project, select a
  declaration and follow its flow, uses and type family, or find files for a task. It follows changes to the index
  and only reads it.
- **Browser code is accepted for this one surface.** The page is HTML, CSS and JavaScript that ship inside the
  tool, with no dependency, no build step and no network. The code guidelines require an ADR for owned code that is
  not Kotlin, and this is it. The server, the data and every other part stay Kotlin.
- **The JSON is private to the page.** The answers that the page reads are not a public contract. They can change
  between versions without notice, and nothing outside the page is meant to read them.

## Problem

The graph of a large workspace can hold millions of relationships. Text
and JSON answers are right for an agent that asks one question. A person reading a codebase needs to move between
its files, declarations and relationships, follow a flow and see what a change reaches, without losing their place.

## Options considered

1. **A text or Graphviz export.** `graph --format dot` exists. A graph of this size does not draw usefully in Graphviz,
   and a static file does not follow the index.
2. **A desktop or IDE application.** A new product with its own release, for a view.
3. **A hosted web application.** The index never leaves the machine; this is excluded.
4. **A page served by the tool that is already running.** Chosen. `serve` holds the graph in memory and has the
   token, loopback and single-thread rules that the page needs.
5. **A page built with a framework and a bundler.** Rejected: a toolchain, a lock file and many dependencies to
   keep up for one page, and a build step that Gradle would have to run.

## Evidence

- The status page of the service already serves one page on the loopback address with a random token, only `GET`, a
  checked `Host` header and a strict content security policy. The explorer reuses that model.
- A server that decodes the graph once and answers many questions is what `serve` is. Everything that touches the
  index runs on its single thread, because the service is not thread-safe; the threads of the explorer only read an
  immutable copy and hand every question to that thread.
- The tests of the explorer cover the protections of the address, the answers of every route with and without an index,
  the stream of events with a change by another process and with a scan, and the end of the stream when the server
  stops.

## Decision

- `kscope serve --map` opens a second listener on `127.0.0.1`, at a port that the system picks, beside the one of
  `serve`. It prints `Map: <address>` to standard error when it starts, and `kscope serve --status` prints it too.
  `serve` without the option opens nothing new and behaves as before.
- The address holds a random 256-bit token. Only `GET` is answered, the `Host` header must name `127.0.0.1` or
  `localhost` with the port, and every other path is answered with 404. At most 32 connections are served at a time.
  Every answer forbids caching, content sniffing and referrers, and the policy of the page allows no source but its
  own.
- The files of the page are the resources of the tool. A file is served only when a list in the same directory names
  it; no other name is looked up.
- The server builds an immutable snapshot from the index on the serve thread and hands it to the other threads.
  Questions about what a change affects and about a task run on the serve thread between its other requests,
  like every use case. Events tell the page that the snapshot changed, that a scan runs, and what the watcher says.
- The explorer is not offered by `kscope service`.

## Consequences

- The tool ships JavaScript, CSS and HTML that the Kotlin build does not check. They are read by hand in review, and
  the tests of the server check what the server does with them, not what they do in a browser.
- The service module has a package for the explorer. It is a use case of the service like the others, and the page is a
  client of the command line, not of the library.
- An immutable snapshot is kept in memory beside the graph. It shares the indexed facts with the explorer's tree
  and declaration lookups; answer models are computed by the server when the page asks for them.
- Because the JSON is not a contract, the page and the server change together and are released together.

## Reversal cost

Low. The explorer is one package of the command line, one package of the service, one directory of resources and one
option. Removing them leaves `serve` as it was.
