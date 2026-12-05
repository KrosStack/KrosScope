import { el, listRow, loading, note } from "./dom.js";
import { expandable } from "./expansion.js";
import { marker, treeIcon } from "./shapes.js";

export async function draw(host, context) {
  loading(host);
  const answer = await context.request("tasks", { q: context.query });
  const all = () => context.request("tasks", { q: context.query, all: "1" });
  host.replaceChildren(el("div", { class: "task-heading" },
    el("h1", { class: "task-query", nameText: answer.query }), context.keyHost));
  host.append(expandable(groups(answer.groups, "groups", context, all), answer.more, all,
    (complete) => groups(complete.groups, "groups", context, all), context));
  if (answer.tests?.length || answer.moreTests) {
    host.append(el("section", { class: "tests-section" }, el("h2", { text: "Tests" }),
      expandable(groups(answer.tests, "tests", context, all), answer.moreTests, all,
        (complete) => groups(complete.tests, "tests", context, all), context)));
  }
  note(host, answer.finding);
}

function groups(items, part, context, all) {
  const body = el("div", { class: "task-groups" });
  for (const group of items ?? []) {
    const section = el("section", { class: "task-group" });
    if (group.module || group.repository) {
      section.append(el("div", { class: "module-heading" },
        el("span", { class: "name", nameText: group.module }),
        el("span", { class: "quiet", nameText: group.repository })));
    }
    const list = el("ul", { class: "task-rows" });
    for (const row of group.rows ?? []) {
      const file = listRow({
        type: "button", class: "file-row", onclick: () => context.select(row.node),
        image: treeIcon(row.icon), label: row.name,
        facts: (row.reasons ?? []).map((text) => el("span", { class: "tag", "data-key": text, text })),
      });
      const opened = expandable(declarations(row.declarations, context), row.moreDeclarations, async () => {
        const complete = await all();
        return (complete[part] ?? []).flatMap((candidate) => candidate.rows ?? [])
          .find((candidate) => candidate.node === row.node);
      }, (complete) => declarations(complete?.declarations, context), context);
      list.append(el("li", { class: "task-file" }, file, opened));
    }
    section.append(list);
    body.append(section);
  }
  return body;
}

function declarations(items, context) {
  const list = el("ul", { class: "task-declarations" });
  for (const declaration of items ?? []) {
    list.append(el("li", {}, listRow({
      type: "button", class: "declaration", onclick: () => context.select(declaration.node, declaration.symbol),
      image: marker(declaration.role), label: declaration.name,
    })));
  }
  return list;
}
