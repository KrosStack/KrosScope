import { el, loading, note, placePopover, problem, setName } from "./dom.js";
import { pendingFeedback } from "./feedback.js";
import { chip, outline, svg } from "./shapes.js";
import { faults } from "./inside-route.js";
import { layoutPicture } from "./flow-layout.js";

export async function draw(host, context) {
  loading(host);
  const params = { node: context.node };
  if (context.symbol != null) params.symbol = context.symbol;
  const withState = context.view === "state";
  const answer = await context.request("flow", withState ? { ...params, state: "1" } : params);
  context.signal.throwIfAborted();
  const view = new Flow(host, context, { params, withState }, answer);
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

class Flow {
  constructor(host, context, { params, withState }, answer) {
    this.context = context;
    this.params = params;
    this.first = withState ? null : answer;
    this.answer = answer;
    this.withState = withState;
    this.turn = 0;
    this.closed = false;
    this.holder = el("div", { class: "flow-holder" });
    this.notes = el("div", { class: "flow-notes" });
    this.status = el("div");
    this.tip = el("div", { class: "flow-tip popover", id: "flow-outside-names", popover: "manual", role: "tooltip" });
    host.replaceChildren(this.holder, this.notes, this.status, this.tip);
    this.events = new AbortController();
    window.addEventListener("resize", () => this.hideTip(), { signal: this.events.signal });
    document.addEventListener("keydown", (event) => {
      if (event.key === "Escape") this.hideTip();
    }, { signal: this.events.signal });
    this.observer = new ResizeObserver(() => {
      if (!this.closed && this.holder.clientWidth !== this.lastWidth) this.render();
    });
    this.observer.observe(this.holder);
  }

  draw() {
    this.render();
    this.notes.replaceChildren();
    for (const text of this.answer.notes ?? []) note(this.notes, text);
    this.switches = (this.answer.chips ?? []).map((option) => {
      const button = chip({ text: option.label, pressed: this.withState, onclick: () => this.toggle(button) });
      button.dataset.chip = option.id;
      button.dataset.key = option.id;
      return button;
    });
    this.context.chips.replaceChildren(...this.switches);
  }

  async toggle(button) {
    const open = !this.withState;
    const turn = ++this.turn;
    const feedback = pendingFeedback(this.holder, this.context.signal);
    button.disabled = true;
    try {
      const answer = open ? await this.context.request("flow", { ...this.params, state: "1" })
        : this.first ?? await this.context.request("flow", this.params);
      if (!feedback.active() || this.closed || turn !== this.turn) return;
      this.context.signal.throwIfAborted();
      this.withState = open;
      if (!open) this.first = answer;
      this.context.setView(open ? "state" : null);
      this.answer = answer;
      this.status.replaceChildren();
      this.draw();
      this.context.chips.querySelector('[data-chip="state"]')?.focus({ preventScroll: true });
    } catch (failure) {
      if (feedback.active() && !this.closed && turn === this.turn && !this.context.report(failure)) {
        problem(this.status, failure, () => this.toggle(button));
      }
    } finally {
      if (feedback.current()) button.disabled = false;
    }
  }

  render() {
    this.hideTip();
    const focused = this.canvas?.contains(document.activeElement) ? document.activeElement.dataset.box : null;
    this.lastWidth = this.holder.clientWidth;
    const room = Math.max(1, this.lastWidth - 2);
    const buttons = new Map((this.answer.boxes ?? []).map((box) => [box.key, this.box(box)]));
    const labels = (this.answer.bands ?? []).map((band) => el("div", { class: "flow-lane-label" },
      setName(el("span", { class: "flow-lane-name" }), band.label, /(?<=:)/),
      band.repository ? el("span", { class: "flow-lane-repo", nameText: band.repository }) : null));
    const words = new Map();
    (this.answer.arrows ?? []).forEach((arrow, index) => {
      if (arrow.words) words.set(index, el("span", { class: "flow-words", nameText: arrow.words }));
    });
    const measure = el("div", { class: "flow-measure", "aria-hidden": "true", inert: true },
      [...buttons.values()], labels, [...words.values()]);
    this.holder.append(measure);
    let layout;
    try {
      layout = layoutPicture(this.answer, room, buttons, labels, words);
    } finally {
      measure.remove();
    }
    const canvas = this.drawPicture(layout, { buttons, labels, words });
    this.canvas = canvas;
    this.holder.replaceChildren(canvas);
    if (focused != null) buttons.get(focused)?.focus({ preventScroll: true });
  }

  drawPicture(layout, { buttons, labels, words }) {
    const canvas = el("div", { class: "flow-picture", role: "group", "aria-label": this.answer.title });
    canvas.style.width = `${layout.width}px`;
    canvas.style.height = `${layout.height}px`;
    this.drawLanes(canvas, layout, labels);
    const art = svg("svg", {
      class: "flow-lines", width: layout.width, height: layout.height,
      viewBox: `0 0 ${layout.width} ${layout.height}`, "aria-hidden": "true",
    }, svg("defs", {}, svg("marker", {
      id: "flow-head", viewBox: "0 0 10 10", refX: 9, refY: 5, markerUnits: "userSpaceOnUse",
      markerWidth: 9, markerHeight: 9, orient: "auto",
    }, svg("path", { d: "M0 0 L10 5 L0 10 z", class: "flow-arrowhead" }))));
    canvas.append(art);
    this.drawArrows(canvas, art, layout, words);
    this.drawBoxes(canvas, layout.places, buttons);
    canvas.dataset.faults = String(faults(layout.arrows, [...layout.places.values()]).length);
    return canvas;
  }

  drawLanes(canvas, layout, labels) {
    for (const lane of layout.lanes) {
      const frame = el("div", { class: "flow-lane" }, labels[lane.index]);
      frame.style.top = `${lane.top}px`;
      frame.style.height = `${lane.bottom - lane.top}px`;
      labels[lane.index].style.width = `${layout.labelWidth}px`;
      canvas.append(frame);
    }
  }

  drawArrows(canvas, art, layout, words) {
    this.parts = [];
    for (const arrow of layout.arrows) {
      const source = arrow.source;
      const path = svg("path", {
        d: roundedPath(arrow.points, 6), class: `flow-line how-${source.kind}${source.isDotted ? " dotted" : ""}`,
        "data-key": source.kind, "marker-end": "url(#flow-head)",
      });
      art.append(path);
      const label = words.get(arrow.id);
      if (label) {
        const at = labelPoint(arrow, layout.width, arrow.labelWidth);
        label.style.left = `${at.x}px`;
        label.style.top = `${at.y - arrow.labelHeight / 2}px`;
        canvas.append(label);
      }
      this.parts.push({ arrow, path, label });
    }
  }

  drawBoxes(canvas, places, buttons) {
    for (const [key, place] of places) {
      const button = buttons.get(key);
      button.classList.add("placed");
      button.style.left = `${place.x}px`;
      button.style.top = `${place.y}px`;
      button.style.height = `${place.h}px`;
      button.prepend(svg("svg", {
        class: "flow-shape", width: place.w, height: place.h,
        viewBox: `0 0 ${place.w} ${place.h}`, "aria-hidden": "true",
      }, ...outline(place.box.role, place.w, place.h)));
      canvas.append(button);
    }
  }

  box(box) {
    const selectable = box.node && !box.isSelected;
    const button = el(selectable ? "button" : "div", {
      type: selectable ? "button" : null,
      class: `flow-node shape role-${box.role}${selectable ? " go" : ""}${box.isSelected ? " selected" : ""}${box.isState ? " state" : ""}`,
      "data-box": box.key, "data-role": box.role, "data-depth": box.depth ?? 0,
      "data-key": [box.isSelected ? "selected" : "", box.isStarter ? "starter" : "",
        box.isPassedOn ? "passed-on" : "", box.isState ? "state" : ""].filter(Boolean).join(" "),
      "data-starter": box.isStarter ? "true" : null, "data-passed-on": box.isPassedOn ? "true" : null,
      "aria-current": box.isSelected ? "true" : null, title: box.doubles,
      onclick: selectable ? () => this.context.select(box.node, box.symbol) : null,
    }, box.home ? el("span", { class: "own", nameText: box.home }) : null,
    el("span", { class: "nm", nameText: box.name }),
    box.suffix ? el("span", { class: "sfx", nameText: box.suffix }) : null,
    box.outside || box.more ? el("span", { class: "flow-tabs" },
      box.outside ? el("span", { class: "flow-out", "data-key": "outside", nameText: box.outside }) : null,
      box.more ? el("span", { class: "flow-more", text: box.more }) : null) : null);
    const names = box.outsideNames ?? [];
    if (names.length) {
      button.setAttribute("aria-describedby", this.tip.id);
      if (!selectable) button.setAttribute("tabindex", "0");
    }
    const light = (on) => {
      this.canvas?.classList.toggle("focus", on);
      for (const { arrow, path, label } of this.parts ?? []) {
        const lit = on && (arrow.source.from === box.key || arrow.source.to === box.key);
        path.classList.toggle("lit", lit);
        label?.classList.toggle("lit", lit);
      }
      if (on && names.length) {
        this.tip.replaceChildren(el("ul", {}, names.map((name) => el("li", { nameText: name }))));
        this.tip.showPopover();
        placePopover(this.tip, button);
      } else this.hideTip();
    };
    const update = () => light(button.matches(":hover") || document.activeElement === button);
    for (const event of ["mouseenter", "focus", "mouseleave", "blur"]) button.addEventListener(event, update);
    return button;
  }

  hideTip() {
    if (this.tip.matches(":popover-open")) this.tip.hidePopover();
  }

  close() {
    this.closed = true;
    ++this.turn;
    this.hideTip();
    this.observer.disconnect();
    this.events.abort();
    for (const button of this.switches ?? []) button.remove();
  }
}

function labelPoint(arrow, width, labelWidth) {
  let at = null;
  let longest = 0;
  for (let index = 1; index < arrow.points.length; index++) {
    const [a, b] = [arrow.points[index - 1], arrow.points[index]];
    const length = Math.abs(b[0] - a[0]);
    if (a[1] === b[1] && (at == null || length > longest)) {
      longest = length;
      at = { x: (a[0] + b[0]) / 2 - labelWidth / 2, y: a[1] };
    }
  }
  const first = arrow.points[0];
  const last = arrow.points[arrow.points.length - 1];
  at ??= { x: first[0] + 6, y: (first[1] + last[1]) / 2 };
  at.x = Math.max(2, Math.min(width - labelWidth - 2, at.x));
  return at;
}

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
