import { el, listRow, loading, note } from "./dom.js";
import { expandable } from "./expansion.js";
import { tag, treeIcon } from "./shapes.js";

export async function draw(host, context) {
  const params = { node: context.node };
  if (context.symbol) params.symbol = context.symbol;
  loading(host);
  const answer = await context.request("affects", params);
  const all = () => context.request("affects", { ...params, all: "1" });
  host.replaceChildren();
  const groups = (items, part) => {
    const body = el("div", { class: "affects-groups" });
    (items ?? []).forEach((group, index) => {
      const heading = el(group.node ? "button" : "div", {
        type: group.node ? "button" : null, class: "module-heading",
        onclick: group.node ? () => context.select(group.node) : null,
      }, group.module ? treeIcon("module") : null,
      el("span", { class: "name", nameText: group.module }),
      el("span", { class: "quiet", nameText: group.repository }),
      el("span", { class: "counts", text: group.steps }), tags(group.tags));
      const content = rows(group.rows, context);
      const expanded = expandable(content, group.more, async () => {
        const complete = await all();
        return group.node ? complete[part]?.find((candidate) => candidate.node === group.node)
          : complete[part]?.[index];
      }, (complete) => rows(complete?.rows, context), context);
      body.append(el("section", { class: "affects-group" }, heading, expanded));
    });
    return body;
  };
  host.append(groups(answer.groups, "groups"));
  if (answer.tests?.length) {
    host.append(el("section", { class: "tests-section" }, el("h2", { text: "Tests" }), groups(answer.tests, "tests")));
  }
  note(host, answer.cut);
  note(host, answer.finding);
}

function rows(items, context) {
  const list = el("ul", { class: "affects-rows" });
  for (const row of items ?? []) {
    const facts = (row.counts ?? []).map((text) => el("span", { class: "counts", text }));
    if (row.steps) facts.push(el("span", { class: "counts", text: row.steps }));
    facts.push(tags(row.tags));
    list.append(el("li", {}, listRow({
      type: "button", class: "file-row", onclick: () => context.select(row.node),
      image: treeIcon(row.icon), label: row.name, facts,
    })));
  }
  return list;
}

function tags(items) {
  return el("span", { class: "tags" }, (items ?? []).map((item) => tag(item.tag, item.title)));
}
