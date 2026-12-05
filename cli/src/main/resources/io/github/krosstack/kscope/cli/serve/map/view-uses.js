import { el, listRow, loading, revealOpened } from "./dom.js";
import { expandable } from "./expansion.js";
import { chip, marker, svg, tag, treeIcon } from "./shapes.js";

export async function draw(host, context) {
  const params = { node: context.node };
  if (context.symbol) params.symbol = context.symbol;
  loading(host);
  const answer = await context.request("uses", params);
  context.signal.throwIfAborted();
  const all = () => context.request("uses", { ...params, all: "1" });
  const layer = svg("svg", { class: "neighbours-lines", "aria-hidden": "true" });
  const subject = context.selection.subject;
  const card = el("div", { class: "neighbours-card" },
    image(subject), el("b", { class: "nm", nameText: subject.title }));
  const stage = el("div", { class: "neighbours-stage" }, layer,
    column(answer.usedBy, "usedBy", context, all),
    el("div", { class: "neighbours-mid" }, card),
    column(answer.uses, "uses", context, all));
  host.replaceChildren(stage);
  const observer = new ResizeObserver(() => connect(stage, layer));
  observer.observe(stage);
  const folds = new MutationObserver(() => connect(stage, layer));
  for (const column of stage.querySelectorAll(".neighbours-col")) {
    observer.observe(column);
    folds.observe(column, { childList: true, subtree: true, attributes: true, attributeFilter: ["hidden"] });
  }
  connect(stage, layer);
  const close = () => {
    observer.disconnect();
    folds.disconnect();
  };
  context.signal.addEventListener("abort", close, { once: true });
  return close;
}

function column(side, name, context, all) {
  const host = el("section", { class: "neighbours-col" });
  if (!side) return host;
  if (side.heading) host.append(el("h3", { text: side.heading }));
  host.append(groups(side.groups, name, context, all, "groups"));
  const testList = el("div", { class: "neighbours-tests", hidden: true },
    groups(side.tests, name, context, all, "tests"));
  if (side.testsChip) host.append(fold(testList, side.testsChip));
  else {
    testList.hidden = false;
    host.append(testList);
  }
  if (side.outside) {
    const names = outside(side.outside);
    host.append(side.outside.label ? fold(names, { id: "outside", label: side.outside.label }) : names);
  }
  if (side.empty) host.append(el("p", { class: "quiet", text: side.empty }));
  return host;
}

function fold(content, option) {
  content.hidden = true;
  const button = chip({ text: option.label, onclick: () => {
    const before = button.getBoundingClientRect().top;
    content.hidden = !content.hidden;
    button.setAttribute("aria-pressed", String(!content.hidden));
    button.setAttribute("aria-expanded", String(!content.hidden));
    revealOpened(button, before, content.hidden ? null : content.querySelector(".list-row"));
  } });
  button.dataset.chip = option.id;
  button.dataset.key = option.id;
  button.setAttribute("aria-expanded", "false");
  const host = el("div", { class: "neighbours-fold" }, button, content);
  host.addEventListener("keydown", (event) => {
    if (event.key !== "Escape" || event.defaultPrevented || content.hidden) return;
    event.preventDefault();
    event.stopPropagation();
    content.hidden = true;
    button.setAttribute("aria-pressed", "false");
    button.setAttribute("aria-expanded", "false");
    button.focus({ preventScroll: true });
  });
  return host;
}

function groups(items, side, context, all, part) {
  const body = el("div", { class: "neighbours-groups" });
  (items ?? []).forEach((group, index) => {
    const section = el("section", { class: "neighbours-group-body" });
    if (group.module || group.repository) {
      section.append(el("h4", { class: "neighbours-group" },
        el("span", { class: "nm", nameText: group.module }),
        el("span", { class: "other-repo", nameText: group.repository })));
    }
    section.append(expandable(rows(group.rows, side, context), group.more, async () => {
      const complete = await all();
      return complete[side]?.[part]?.[index];
    }, (complete) => rows(complete?.rows, side, context), context));
    body.append(section);
  });
  return body;
}

function rows(items, side, context) {
  const list = el("ul", { class: "neighbours-rows" });
  for (const row of items ?? []) {
    const control = listRow({
      type: row.node ? "button" : null, class: "neighbours-row", "data-side": side,
      onclick: row.node ? () => context.select(row.node, row.symbol) : null,
      image: image(row), label: row.name,
      facts: [
        ...(row.counts ?? []).map((text) => el("span", { class: "count", text })),
        ...(row.tags ?? []).map((item) => tag(item.tag, item.title)),
      ],
    });
    list.append(el("li", {}, control));
  }
  return list;
}

function image(item) {
  return item.role ? marker(item.role) : treeIcon(item.icon);
}

function outside(answer) {
  const list = el("ul", { class: "neighbours-outside", "data-key": "outside" });
  for (const row of answer?.names ?? []) {
    const mark = marker("library");
    mark.dataset.key = "outside";
    list.append(el("li", {}, listRow({ image: mark, label: row.name,
      facts: [el("span", { class: "at", text: row.count })] })));
  }
  return list;
}

// The prototype's curves use the measured rows, including rows revealed by an expansion.
function connect(stage, layer) {
  if (!stage.isConnected) return;
  const bounds = stage.getBoundingClientRect();
  const card = stage.querySelector(".neighbours-card").getBoundingClientRect();
  const cardY = card.top - bounds.top + card.height / 2;
  const paths = [];
  for (const row of stage.querySelectorAll(".neighbours-row")) {
    if (row.offsetParent === null) continue;
    const box = row.getBoundingClientRect();
    const left = row.dataset.side === "usedBy";
    const y = box.top - bounds.top + box.height / 2;
    const from = left ? [box.right - bounds.left, y] : [card.right - bounds.left, cardY];
    const to = left ? [card.left - bounds.left, cardY] : [box.left - bounds.left, y];
    const bend = Math.max(14, (to[0] - from[0]) / 2);
    paths.push(svg("path", {
      d: `M${from[0]} ${from[1]} C${from[0] + bend} ${from[1]} ${to[0] - bend} ${to[1]} ${to[0]} ${to[1]}`,
      class: "line", "marker-end": "url(#arrow)",
    }));
  }
  layer.setAttribute("width", String(bounds.width));
  layer.setAttribute("height", String(bounds.height));
  layer.replaceChildren(...paths);
}
