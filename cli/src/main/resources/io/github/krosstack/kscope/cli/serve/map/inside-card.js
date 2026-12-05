import { el, listRow, loading, problem } from "./dom.js";
import { expandable } from "./expansion.js";
import { pendingFeedback } from "./feedback.js";
import { tag, treeIcon } from "./shapes.js";

export class InsideCard {
  constructor(holder, context, picture) {
    Object.assign(this, { holder, context, picture });
    this.turn = 0;
    this.selected = null;
    this.events = new AbortController();
    const options = { signal: this.events.signal };
    document.addEventListener("pointerdown", (event) => {
      if (this.element && !this.element.contains(event.target) && !event.target.closest(".inside-hit")) this.close();
    }, options);
    document.addEventListener("keydown", (event) => {
      if (event.key === "Escape" && !event.defaultPrevented && this.element) {
        event.preventDefault();
        this.close(true);
      }
    }, options);
  }

  async open(arrow, node) {
    if (this.selected === arrow.id) return this.close(true);
    this.close();
    const turn = this.turn;
    this.selected = arrow.id;
    this.picture.mark(arrow.id);
    const body = el("div");
    const card = this.create(arrow, body);
    this.element = card;
    this.cardEvents = new AbortController();
    this.holder.append(card);
    loading(body);
    this.place();
    const params = { node, from: arrow.source.from, to: arrow.source.to };
    const current = () => !this.events.signal.aborted && turn === this.turn && this.element === card;
    const context = {
      ...this.context, signal: this.cardEvents.signal,
      report: (failure) => !current() || this.context.report(failure),
    };
    await this.load({ card, body, params, current, context });
  }

  create(arrow, body) {
    return el("section", { class: "inside-card", "aria-label": arrow.source.tip },
      el("div", { class: "inside-card-head" },
        el("span", { class: "inside-pair", nameText: arrow.from.box.label }),
        el("span", { class: "inside-to", text: "\u2192", "aria-hidden": "true" }),
        el("span", { class: "inside-pair", nameText: arrow.to.box.label }),
        el("button", {
          type: "button", class: "inside-close", "aria-label": "Close the list", text: "\u00d7",
          onclick: () => this.close(true),
        })), body);
  }

  async load(request) {
    const { card, body, params, current, context } = request;
    const feedback = pendingFeedback(card, context.signal);
    try {
      const answer = await this.context.request("inside/pair", params);
      if (!current() || !feedback.current()) return;
      this.context.signal.throwIfAborted();
      const head = card.querySelector(".inside-card-head");
      head.append(facts(answer));
      body.replaceChildren(expandable(this.rows(answer.rows), answer.more,
        () => this.context.request("inside/pair", { ...params, all: "1" }),
        (complete) => {
          const rows = this.rows(complete.rows);
          queueMicrotask(() => { if (current()) this.fit(); });
          return rows;
        }, context));
      this.place();
      if (feedback.active()) card.querySelector("button")?.focus({ preventScroll: true });
    } catch (failure) {
      if (current() && feedback.current() && !this.context.report(failure)) {
        problem(body, failure, () => this.load(request));
        this.fit();
      }
    }
  }

  close(restoreFocus = false) {
    const opener = this.picture.opener(this.selected);
    ++this.turn;
    this.cardEvents?.abort();
    this.element?.remove();
    this.element = null;
    this.selected = null;
    this.picture.mark(null);
    this.holder.style.minHeight = "";
    if (restoreFocus) opener?.focus({ preventScroll: true });
  }

  place() {
    if (!this.element) return;
    const holder = this.holder.getBoundingClientRect();
    const stage = this.holder.closest(".stage")?.getBoundingClientRect();
    const top = Math.max(8, Math.max(stage?.top ?? 0, 0) - holder.top + 8);
    this.element.style.top = `${top}px`;
    this.fit();
  }

  fit() {
    if (!this.element) return;
    const need = this.element.offsetTop + this.element.offsetHeight + 12;
    this.holder.style.minHeight = `${Math.max(this.picture.height(), need)}px`;
  }

  rows(items) {
    const list = el("ul", { class: "inside-rows" });
    for (const row of items ?? []) {
      list.append(el("li", {}, listRow({ class: "inside-row", image: treeIcon(row.from.icon),
        label: el("span", { class: "pair-names" }, nodeButton(row.from, "inside-link", this.context, null),
          el("span", { class: "inside-to", text: "\u2192", "aria-hidden": "true" }),
          nodeButton(row.to, "inside-link", this.context)), facts: [facts(row)],
      })));
    }
    return list;
  }

  dispose() {
    this.close();
    this.events.abort();
  }
}

function facts(row) {
  const facts = el("span", { class: "inside-facts" });
  for (const text of row.counts ?? []) facts.append(el("span", { class: "inside-count", text }));
  for (const item of row.tags ?? []) facts.append(tag(item.tag, item.title));
  return facts;
}

export function nodeButton(node, className, context, icon = treeIcon(node.icon)) {
  return el("button", {
    type: "button", class: className, onclick: () => context.select(node.node),
  }, icon, el("span", { class: "nm", nameText: node.label }));
}
