import { el, listRow, loading, revealOpened } from "./dom.js";
import { expandable } from "./expansion.js";
import { marker, outline, svg, treeIcon } from "./shapes.js";

const CELL = 296;
const WIRE = 34;
const STUB = 30;
const RAIL = 6;
const line = (x1, y1, x2, y2) => svg("line", { x1, y1, x2, y2 });

export async function draw(host, context) {
  loading(host);
  const params = { symbol: context.symbol };
  const answer = await context.request("hierarchy", params);
  context.signal.throwIfAborted();
  const all = () => context.request("hierarchy", { ...params, all: "1" });
  const view = new Hierarchy(host, context, all);
  try {
    view.draw(answer);
  } catch (failure) {
    view.observer.disconnect();
    throw failure;
  }
  const close = () => view.observer.disconnect();
  context.signal.addEventListener("abort", close, { once: true });
  return close;
}

class Hierarchy {
  constructor(host, context, all) {
    this.host = host;
    this.context = context;
    this.all = all;
    this.groups = new Map();
    this.observer = new ResizeObserver((entries) => {
      for (const entry of entries) {
        if (entry.target === this.tree) this.wrap();
        else this.fit(entry.target);
      }
    });
  }

  fit(box) {
    const shape = box.querySelector(":scope > .family-shape");
    const width = Math.round(box.offsetWidth);
    const height = Math.round(box.offsetHeight);
    if (!shape || !width || !height) return;
    shape.setAttribute("viewBox", `0 0 ${width} ${height}`);
    shape.setAttribute("width", width);
    shape.setAttribute("height", height);
    shape.replaceChildren(...outline(box.dataset.role, width, height));
  }

  box(entry, here = false) {
    const words = el("span", { class: "family-words" },
      el("span", { class: "family-name", nameText: entry.name }),
      entry.where ? el("span", { class: "family-where", nameText: entry.where }) : null);
    if (entry.isOutside) {
      const mark = treeIcon(entry.icon);
      return el("div", {
        class: `family-outside${entry.isLikely ? " likely" : ""}`,
        "data-key": entry.isLikely ? "outside likely" : "outside",
      }, mark, words);
    }
    const role = entry.role;
    const shape = role ? svg("svg", {
      class: `mark family-shape role-${role}`, "aria-hidden": "true",
    }) : treeIcon(entry.icon);
    const selectable = !here && entry.node;
    const box = el(selectable ? "button" : "div", {
      type: selectable ? "button" : null,
      class: `family-box shape role-${role}${selectable ? " go" : ""}${here ? " here" : ""}${entry.isLikely ? " likely" : ""}`,
      "data-role": role, "data-key": entry.isLikely ? "likely" : null,
      "aria-current": here ? "true" : null,
      onclick: selectable ? () => this.context.select(entry.node, entry.symbol) : null,
    }, shape, words);
    this.observer.observe(box);
    return box;
  }

  cell(box, { column, count, up, word, width }) {
    const busY = up ? WIRE - .5 : .5;
    const wire = svg("svg", {
      class: "family-wire", width, height: WIRE, viewBox: `0 0 ${width} ${WIRE}`,
      "aria-hidden": "true",
    }, line(column === 0 ? STUB : 0, busY, column === count - 1 ? STUB : width, busY),
    line(STUB, up ? 0 : .5, STUB, up ? WIRE - .5 : WIRE));
    if (column === 0) {
      const extension = line(RAIL, busY, STUB, busY);
      extension.setAttribute("class", "ext");
      wire.append(extension);
    }
    const body = el("div", { class: "family-body" }, box);
    return el("div", { class: "family-cell" }, up ? body : wire, up ? wire : body,
      word ? wordTag(word, `family-word ${up ? "up" : "down"}`) : null);
  }

  group(level, up) {
    const host = el("div", { class: `family-group ${up ? "up" : "down"}` });
    const entries = level?.boxes ?? [];
    this.groups.set(host, { level, up, entries, boxes: entries.map((entry) => this.box(entry)) });
    return host;
  }

  wrap() {
    if (this.context.signal.aborted || !this.tree.isConnected) return;
    const room = Math.max(1, this.tree.clientWidth - 36);
    const columns = Math.max(1, Math.min(3, Math.floor(room / CELL)));
    const width = Math.min(CELL, room / columns);
    this.tree.style.setProperty("--columns", String(columns));
    this.tree.style.setProperty("--cell", `${width}px`);
    const active = this.host.contains(document.activeElement) ? document.activeElement : null;
    let changed = false;
    for (const [host, group] of this.groups) {
      if (!host.isConnected) continue;
      if (width === group.width && columns === group.columns) continue;
      group.width = width;
      group.columns = columns;
      changed = true;
      const { entries, boxes, level, up } = group;
      const rows = [];
      for (let start = 0; start < entries.length; start += columns) {
        const end = Math.min(start + columns, entries.length);
        const joined = entries.length > columns;
        const rail = (up && start > 0) || (!up && end < entries.length)
          ? el("span", { class: `family-rail ${up ? "before" : "after"}` },
            svg("svg", { width: 12, height: "100%", "aria-hidden": "true" }, line(RAIL, 0, RAIL, "100%"))) : null;
        const row = el("div", { class: `family-row ${up ? "up" : "down"}${joined ? " joined" : ""}` }, rail);
        for (let index = start; index < end; index++) {
          const entry = entries[index];
          const word = entry.word ?? (index === 0 ? level.word : null);
          row.append(this.cell(boxes[index], { column: index - start, count: end - start, up, word, width }));
        }
        rows.push(row);
      }
      host.replaceChildren(...rows);
      for (const box of boxes) this.fit(box);
    }
    if (changed) active?.focus({ preventScroll: true });
  }

  level(answer, name, up) {
    const level = answer[name];
    return expandable(this.group(level, up), level?.more, this.all, (complete) => {
      const group = this.group(complete[name], up);
      // Expansion attaches the new group after returning from this renderer.
      queueMicrotask(() => this.wrap());
      return group;
    }, this.context);
  }

  functions(items) {
    const list = el("ul", { class: "family-list nested" });
    for (const entry of items ?? []) {
      const mark = entry.role ? marker(entry.role) : treeIcon(entry.icon);
      const selectable = entry.node && !entry.isOutside;
      list.append(el("li", {}, listRow({
        type: selectable ? "button" : null, class: `family-fn${entry.isLikely ? " likely" : ""}`,
        "data-key": [entry.isOutside ? "outside" : "", entry.isLikely ? "likely" : ""].filter(Boolean).join(" "),
        onclick: selectable ? () => this.context.select(entry.node, entry.symbol) : null,
        image: mark, label: entry.name,
        facts: [entry.where ? el("span", { class: "family-mod", nameText: entry.where }) : null,
          entry.word ? wordTag(entry.word, "family-mod") : null],
      })));
    }
    return list;
  }

  overrideRow(group) {
    const inner = el("div", { hidden: true }, this.functions(group.others));
    const mark = marker(group.role);
    const toggle = listRow({
      type: "button", class: "family-open", "aria-expanded": "false",
      onclick: () => {
        const before = toggle.getBoundingClientRect().top;
        inner.hidden = !inner.hidden;
        toggle.setAttribute("aria-expanded", String(!inner.hidden));
        revealOpened(toggle, before, inner.hidden ? null : inner.querySelector("button"));
      },
      image: mark, label: group.name,
      facts: [el("span", { class: "family-count", "data-key": "overrides", text: group.count })],
    });
    const item = el("li", { class: "family-over-item" }, toggle, inner);
    item.addEventListener("keydown", (event) => {
      if (event.key !== "Escape" || event.defaultPrevented || inner.hidden) return;
      event.preventDefault();
      event.stopPropagation();
      inner.hidden = true;
      toggle.setAttribute("aria-expanded", "false");
      toggle.focus({ preventScroll: true });
    });
    return item;
  }

  overrides(answer, part, heading) {
    const rows = (items) => el("ul", { class: "family-list" },
      (items ?? []).map((group) => this.overrideRow(group)));
    const section = el("section", { class: "family-overrides" });
    if (heading) section.append(el("h3", { text: heading }));
    section.append(rows(answer[part]));
    return section;
  }

  draw(answer) {
    const holder = answer.here ? el("div", { class: "family-here" },
      answer.above?.boxes?.length ? el("span", { class: "family-stem up" }) : null,
      this.box(answer.here, true),
      answer.below?.boxes?.length ? el("span", { class: "family-stem down" }) : null) : null;
    this.tree = el("section", { class: "family" }, this.level(answer, "above", true),
      el("div", { class: "family-middle" }, holder), this.level(answer, "below", false));
    this.host.replaceChildren(this.tree, el("section", { class: "family-over" },
      this.overrides(answer, "overrides", answer.overridesTitle),
      this.overrides(answer, "overriding", answer.overridingTitle)));
    this.wrap();
    this.observer.observe(this.tree);
  }
}

function wordTag(word, className) {
  const stem = word.match(/\b(extend|implement|override)s?\b/)?.[1];
  return el("span", { class: className, "data-key": stem ? `${stem}s` : null, text: word });
}
