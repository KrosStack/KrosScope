import { el, loading, note, problem } from "./dom.js";
import { expandable } from "./expansion.js";
import { pendingFeedback } from "./feedback.js";
import { marker, treeIcon } from "./shapes.js";

const DEBOUNCE_MILLIS = 180;

export class Search {
  constructor(input, host, { request, select, tasks, changed }) {
    Object.assign(this, { input, host, request, select, tasks, changed });
    this.turn = 0;
    input.addEventListener("input", () => this.queue());
    input.addEventListener("focusin", () => { if (input.value && !this.restoringFocus) this.queue(); });
    input.addEventListener("keydown", (event) => this.keydown(event));
    host.addEventListener("keydown", (event) => this.keydown(event));
    host.addEventListener("focusin", (event) => this.mark(event.target));
    for (const name of ["pointerdown", "focusin"]) {
      document.addEventListener(name, (event) => {
        if (!host.contains(event.target) && event.target !== input) this.close();
      });
    }
  }

  queue() {
    if (this.input.disabled) return this.close();
    clearTimeout(this.timer);
    this.controller?.abort();
    this.controller = new AbortController();
    const turn = ++this.turn;
    if (!this.input.value) return this.close();
    this.host.hidden = false;
    this.input.setAttribute("aria-expanded", "true");
    loading(this.host);
    const feedback = pendingFeedback(this.host, this.controller.signal);
    this.timer = setTimeout(() => this.show(turn, feedback), DEBOUNCE_MILLIS);
  }

  async show(turn, feedback) {
    const { signal } = this.controller;
    const q = this.input.value;
    const context = { signal, report: (failure) => signal.aborted || turn !== this.turn || this.changed(failure) };
    try {
      const answer = await this.request("search", { q });
      signal.throwIfAborted();
      if (turn !== this.turn || !feedback.current()) return;
      if (!feedback.active()) return this.close();
      this.host.replaceChildren();
      if (answer.task) this.hit(answer.task, () => this.tasks(answer.task.q));
      if (!answer.task && !(answer.groups ?? []).some((group) => group.hits?.length)) {
        this.host.append(el("p", { class: "quiet", text: "Nothing found" }));
      }
      for (const [index, group] of (answer.groups ?? []).entries()) {
        this.host.append(el("h3", { text: group.title }));
        const hits = (value) => {
          const body = el("div");
          for (const hit of value?.hits ?? []) {
            this.hit(hit, () => this.select(hit.node, hit.symbol), body);
          }
          note(body, value?.cut);
          return body;
        };
        this.host.append(expandable(hits(group), group.more, async () => {
          signal.throwIfAborted();
          const complete = await this.request("search", { q, all: "1" });
          return complete.groups?.[index];
        }, hits, context));
      }
    } catch (failure) {
      if (!feedback.current() || signal.aborted || turn !== this.turn) return;
      if (this.changed(failure)) return;
      problem(this.host, failure, () => this.queue());
    }
  }

  hit(hit, choose, host = this.host) {
    const { label, what, where } = hit;
    const image = hit.role ? marker(hit.role) : hit.icon ? treeIcon(hit.icon) : null;
    const button = el("button", {
      type: "button", class: "hit", onclick: () => {
        this.close();
        this.restoreFocus();
        choose();
      },
    }, image, el("b", { nameText: label }),
    el("span", { class: "what", text: what }), el("span", { class: "place", nameText: where }));
    host.append(button);
  }

  keydown(event) {
    if (event.key === "Escape") {
      event.preventDefault();
      this.close();
      this.restoreFocus();
      return;
    }
    this.updateButtons();
    if (this.host.hidden || !this.buttons.length) return;
    const index = this.buttons.indexOf(document.activeElement);
    if (event.key === "Enter" && event.target === this.input) {
      event.preventDefault();
      this.buttons[0].click();
    } else if (event.key === "ArrowDown" || event.key === "ArrowUp") {
      event.preventDefault();
      const next = index < 0 ? (event.key === "ArrowDown" ? 0 : this.buttons.length - 1)
        : (index + (event.key === "ArrowDown" ? 1 : -1) + this.buttons.length) % this.buttons.length;
      this.buttons[next].focus();
    }
  }

  mark(button) {
    this.updateButtons();
    for (const candidate of this.buttons) candidate.classList.toggle("active", candidate === button);
  }

  restoreFocus() {
    this.restoringFocus = true;
    this.input.focus();
    this.restoringFocus = false;
  }

  updateButtons() {
    this.buttons = [...this.host.querySelectorAll("button")]
      .filter((button) => button.getClientRects().length && !button.disabled);
  }

  close() {
    clearTimeout(this.timer);
    this.controller?.abort();
    ++this.turn;
    this.host.hidden = true;
    this.input.setAttribute("aria-expanded", "false");
  }
}
