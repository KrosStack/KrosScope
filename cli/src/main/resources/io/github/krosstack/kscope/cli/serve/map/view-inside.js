import { el, loading, problem, revealOpened, setName } from "./dom.js";
import { expandable } from "./expansion.js";
import { pendingFeedback } from "./feedback.js";
import { chip, svg, treeIcon } from "./shapes.js";
import { InsideCard, nodeButton } from "./inside-card.js";
import { layoutPicture } from "./inside-layout.js";
import { faults } from "./inside-route.js";

const BOX_H = 72;

export async function draw(host, context) {
  loading(host);
  const answer = await context.request("inside", { node: context.node });
  context.signal.throwIfAborted();
  const view = new Inside(host, context, answer);
  try {
    view.draw();
  } catch (failure) {
    view.close();
    throw failure;
  }
  const close = () => view.close();
  context.signal.addEventListener("abort", close, { once: true });
  return close;
}

class Inside {
  constructor(host, context, answer) {
    this.context = context;
    this.first = answer;
    this.answer = answer;
    this.pressed = new Set();
    this.answerTurn = 0;
    this.events = new AbortController();
    this.holder = el("div", { class: "inside-picture-holder" });
    this.shelf = el("section", { class: "inside-shelf" });
    this.others = el("section", { class: "inside-others" });
    this.status = el("div", { class: "inside-status" });
    host.replaceChildren(this.holder, this.shelf, this.others, this.status);
    this.observer = new ResizeObserver(() => {
      if (this.events.signal.aborted) return;
      if (this.holder.clientWidth !== this.lastWidth) this.drawPicture();
      this.arrowCard.fit();
    });
    this.observer.observe(this.holder);
    this.arrowCard = new InsideCard(this.holder, context, {
      mark: (id) => this.mark(id), opener: (id) => this.arrowEls?.get(id)?.hit,
      height: () => this.layout.height,
    });
  }

  draw() {
    this.arrowCard.close();
    this.drawPicture();
    this.drawShelf();
    this.drawOthers();
    this.drawChips();
  }

  drawChips() {
    this.switches = [];
    for (const option of this.answer.chips ?? []) {
      const button = chip({
        text: option.label, pressed: this.pressed.has(option.id),
        onclick: () => this.toggle(option.id, button),
      });
      button.dataset.chip = option.id;
      if (option.id === "tests") button.dataset.key = "tests";
      if (option.id === "shortcuts") button.dataset.key = "shortcut";
      this.switches.push(button);
    }
    this.context.chips.replaceChildren(...this.switches);
  }

  async toggle(id, button) {
    if (id !== "all") {
      if (this.pressed.has(id)) this.pressed.delete(id);
      else this.pressed.add(id);
      button.setAttribute("aria-pressed", String(this.pressed.has(id)));
      this.showSets();
      return;
    }
    const open = !this.pressed.has(id);
    const before = button.getBoundingClientRect().top;
    const turn = ++this.answerTurn;
    const feedback = pendingFeedback(this.holder, this.context.signal);
    button.disabled = true;
    try {
      const answer = open ? await this.context.request("inside", { node: this.context.node, all: "1" }) : this.first;
      if (!feedback.active() || this.events.signal.aborted || turn !== this.answerTurn) return;
      this.context.signal.throwIfAborted();
      if (open) this.pressed.add(id);
      else this.pressed.delete(id);
      this.answer = answer;
      this.status.replaceChildren();
      this.draw();
      const opener = this.context.chips.querySelector('[data-chip="all"]');
      if (opener) {
        revealOpened(opener, before, null);
        opener.focus({ preventScroll: true });
      }
    } catch (failure) {
      if (feedback.active() && turn === this.answerTurn && !this.context.report(failure)) {
        problem(this.status, failure, () => this.toggle(id, button));
      }
    } finally {
      if (feedback.current()) button.disabled = false;
    }
  }

  drawPicture() {
    const focus = this.pictureFocus();
    this.lastWidth = this.holder.clientWidth;
    const room = Math.max(1, this.lastWidth - 2);
    const boxes = this.answer.boxes ?? [];
    this.holder.hidden = boxes.length === 0;
    if (!boxes.length) {
      this.holder.replaceChildren();
      this.holder.dataset.faults = "0";
      this.canvas = null;
      this.layout = null;
      this.arrowEls = new Map();
      return;
    }
    const buttons = new Map(boxes.map((box) => [box.node, this.boxButton(box)]));
    const layout = this.measurePicture(buttons, room);
    const { canvas, lines } = this.pictureCanvas(layout);
    this.placeBoxes(canvas, layout, buttons);
    this.canvas = canvas;
    this.layout = layout;
    this.arrowEls = new Map();
    this.tip = el("div", { class: "inside-tip", hidden: true, role: "tooltip" });
    canvas.append(this.tip);
    for (const arrow of layout.arrows) this.drawArrow(lines, arrow);
    this.holder.replaceChildren(canvas, ...(this.arrowCard.element ? [this.arrowCard.element] : []));
    this.showSets();
    if (this.arrowCard.selected) this.mark(this.arrowCard.selected);
    this.restorePictureFocus(focus, buttons);
  }

  pictureFocus() {
    const active = document.activeElement;
    const focused = this.canvas?.contains(active) ? active.dataset.node : null;
    let focusedArrow = null;
    for (const [id, { hit }] of this.arrowEls ?? []) {
      if (hit === active) focusedArrow = id;
    }
    const focusedCard = this.arrowCard.element?.contains(active);
    return { active, focused, focusedArrow, focusedCard };
  }

  measurePicture(buttons, room) {
    return layoutPicture(this.answer, room, (width) => {
      const measure = el("div", { class: "inside-measure" }, [...buttons.values()]);
      measure.style.width = `${width}px`;
      this.holder.append(measure);
      let height = BOX_H;
      for (const button of buttons.values()) height = Math.max(height, button.offsetHeight);
      measure.remove();
      return height;
    });
  }

  pictureCanvas(layout) {
    const canvas = el("div", { class: "inside-picture" });
    canvas.style.width = `${layout.width}px`;
    canvas.style.height = `${layout.height}px`;
    const lines = svg("svg", {
      class: "inside-lines", width: layout.width, height: layout.height,
      viewBox: `0 0 ${layout.width} ${layout.height}`,
    }, svg("defs", {}, this.head("inside-head", "inside-arrowhead"), this.head("inside-test-head", "inside-test-head")));
    for (const unit of layout.units) {
      if (!unit.framed) continue;
      const frame = el("div", { class: "inside-frame", "data-key": "cycle", "aria-hidden": "true" });
      position(frame, unit);
      canvas.append(frame);
    }
    canvas.append(lines);
    return { canvas, lines };
  }

  placeBoxes(canvas, layout, buttons) {
    for (const box of this.answer.boxes ?? []) {
      const place = layout.places.get(box.node);
      const button = buttons.get(box.node);
      button.classList.add("placed");
      position(button, place);
      canvas.append(button);
    }
  }

  restorePictureFocus({ active, focused, focusedArrow, focusedCard }, buttons) {
    if (focused) {
      for (const button of buttons.values()) {
        if (button.dataset.node === focused) button.focus({ preventScroll: true });
      }
    }
    if (focusedArrow != null) this.arrowEls.get(focusedArrow)?.hit.focus({ preventScroll: true });
    if (focusedCard) active.focus({ preventScroll: true });
  }

  head(id, className) {
    return svg("marker", {
      id, viewBox: "0 0 10 10", refX: 9, refY: 5, markerUnits: "userSpaceOnUse",
      markerWidth: 10, markerHeight: 10, orient: "auto",
    }, svg("path", { d: "M0 0 L10 5 L0 10 z", class: className }));
  }

  boxButton(box) {
    const icon = treeIcon(box.icon);
    const button = el("button", {
      type: "button", class: `inside-box kind-${box.kind}${box.isTestOnly ? " test-only" : ""}`, "data-node": box.node,
      "data-key": box.isTestOnly ? "tests" : null,
      onclick: () => this.context.select(box.node),
    }, el("span", { class: "inside-name" }, icon, el("span", { class: "nm", nameText: box.label })),
    box.fact ? el("span", { class: "inside-fact", text: box.fact }) : null);
    for (const on of ["mouseenter", "focus"]) button.addEventListener(on, () => this.light(box.node));
    for (const off of ["mouseleave", "blur"]) button.addEventListener(off, () => this.light(null));
    return button;
  }

  light(node) {
    if (!this.canvas) return;
    this.canvas.classList.toggle("focus", node != null);
    this.tip.hidden = true;
    for (const { arrow, path } of this.arrowEls.values()) {
      path.classList.toggle("lit", node != null && (arrow.source.from === node || arrow.source.to === node));
    }
  }

  drawArrow(lines, arrow) {
    const source = arrow.source;
    const green = source.style === "green";
    const path = svg("path", {
      d: roundedPath(arrow.points, 6), class: `inside-line ${source.style}`,
      "data-key": [source.style, source.set === "shortcut" ? "shortcut" : ""].filter(Boolean).join(" "),
      "marker-end": green ? "url(#inside-test-head)" : "url(#inside-head)",
      "aria-hidden": "true",
    });
    const hit = svg("path", {
      d: roundedPath(arrow.points, 6), class: "inside-hit", tabindex: "0", role: "button",
      "aria-label": source.tip, "aria-pressed": "false", "aria-expanded": "false",
    });
    for (const on of ["mouseenter", "focus"]) hit.addEventListener(on, () => this.pointAt(arrow));
    for (const off of ["mouseleave", "blur"]) hit.addEventListener(off, () => this.light(null));
    const open = () => {
      if (this.arrowCard.selected !== arrow.id) this.tip.hidden = true;
      this.arrowCard.open(arrow, this.answer.node);
    };
    hit.addEventListener("click", open);
    hit.addEventListener("keydown", (event) => {
      if (event.key === "Enter" || event.key === " ") {
        event.preventDefault();
        open();
      }
    });
    const group = svg("g", { "data-set": source.set }, path, hit);
    lines.append(group);
    this.arrowEls.set(arrow.id, { arrow, path, hit, group });
  }

  showSets() {
    this.light(null);
    const visible = [];
    for (const { arrow, group } of this.arrowEls?.values() ?? []) {
      const set = arrow.source.set;
      const shown = set === "plain" || (set === "test" && this.pressed.has("tests")) ||
        (set === "shortcut" && this.pressed.has("shortcuts"));
      group.toggleAttribute("hidden", !shown);
      if (shown) visible.push(arrow);
      else if (this.arrowCard.selected === arrow.id) this.arrowCard.close();
    }
    const count = this.layout ? faults(visible, [...this.layout.places.values()]).length : 0;
    if (this.canvas) this.canvas.dataset.faults = String(count);
    this.holder.dataset.faults = String(count);
  }

  pointAt(arrow) {
    this.light(null);
    this.canvas.classList.add("focus");
    this.arrowEls.get(arrow.id).path.classList.add("lit");
    setName(this.tip, arrow.source.tip);
    this.tip.hidden = false;
    const [x, y] = arrow.dot;
    const half = this.tip.offsetWidth / 2;
    this.tip.style.left = `${Math.max(half + 4, Math.min(this.canvas.offsetWidth - half - 4, x))}px`;
    this.tip.style.top = `${Math.max(2, Math.min(this.canvas.offsetHeight - this.tip.offsetHeight - 2, y - this.tip.offsetHeight - 8))}px`;
  }

  mark(id) {
    for (const [key, { path, hit }] of this.arrowEls ?? []) {
      path.classList.toggle("selected", key === id);
      hit.setAttribute("aria-pressed", String(key === id));
      hit.setAttribute("aria-expanded", String(key === id));
    }
  }

  drawShelf() {
    const loose = this.answer.loose ?? [];
    this.shelf.hidden = loose.length === 0;
    const body = el("div", { class: this.answer.boxes?.length ? "inside-loose" : "inside-grid" });
    if (this.answer.looseTitle) body.append(el("span", { class: "inside-label", "data-key": "loose", text: this.answer.looseTitle }));
    for (const box of loose) {
      const button = this.answer.boxes?.length ? nodeButton(box, "inside-chip", this.context) : this.boxButton(box);
      if (this.answer.boxes?.length && box.fact) button.append(el("span", { class: "inside-fact", text: box.fact }));
      button.classList.toggle("test-only", box.isTestOnly ?? false);
      if (box.isTestOnly) button.dataset.key = "tests";
      body.append(button);
    }
    this.shelf.replaceChildren(body);
  }

  drawOthers() {
    const content = (answer) => {
      const body = el("div", { class: "inside-loose" });
      if (answer.othersTitle) body.append(el("span", { class: "inside-label", "data-key": "others", text: answer.othersTitle }));
      for (const node of answer.others ?? []) body.append(nodeButton(node, "inside-chip", this.context));
      return body;
    };
    this.others.hidden = !this.answer.others?.length && !this.answer.othersMore;
    this.others.replaceChildren(expandable(content(this.answer), this.answer.othersMore,
      () => this.context.request("inside", { node: this.context.node, all: "1" }), content, this.context));
  }

  close() {
    ++this.answerTurn;
    this.arrowCard.dispose();
    this.observer.disconnect();
    this.events.abort();
    for (const button of this.switches ?? []) button.remove();
  }
}

function position(element, box) {
  element.style.left = `${box.x}px`;
  element.style.top = `${box.y}px`;
  element.style.width = `${box.w}px`;
  element.style.height = `${box.h}px`;
  element.style.setProperty("--box-pad", `${Math.min(12, box.w / 8)}px`);
}

// The prototype's rounded path, unchanged.
function roundedPath(points, radius) {
  let d = `M${points[0][0]} ${points[0][1]}`;
  for (let i = 1; i < points.length - 1; i++) {
    const [px, py] = points[i - 1];
    const [x, y] = points[i];
    const [nx, ny] = points[i + 1];
    const before = Math.hypot(x - px, y - py);
    const after = Math.hypot(nx - x, ny - y);
    const r = Math.min(radius, before / 2, after / 2);
    if (r < 1) { d += ` L${x} ${y}`; continue; }
    d += ` L${x - ((x - px) / before) * r} ${y - ((y - py) / before) * r} Q${x} ${y} ${x + ((nx - x) / after) * r} ${y + ((ny - y) / after) * r}`;
  }
  const last = points[points.length - 1];
  return `${d} L${last[0]} ${last[1]}`;
}
