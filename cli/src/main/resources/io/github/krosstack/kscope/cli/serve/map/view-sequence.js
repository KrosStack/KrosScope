import { el, loading, note, placePopover, setTitle } from "./dom.js";
import { marker, svg, treeIcon } from "./shapes.js";

const HEAD_H = 52;
const ROW_H = 34;
const MIN_COL = 86;
const MAX_COL = 176;
const SIDE = 12;
const LOOP = 22;

export async function draw(host, context) {
  loading(host);
  const params = { node: context.node };
  if (context.symbol != null) params.symbol = context.symbol;
  const answer = await context.request("sequence", params);
  context.signal.throwIfAborted();
  const view = new Sequence(host, context, answer);
  try {
    view.render();
  } catch (failure) {
    view.close();
    throw failure;
  }
  const close = () => view.close();
  context.signal.addEventListener("abort", close, { once: true });
  return close;
}

class Sequence {
  constructor(host, context, answer) {
    this.context = context;
    this.answer = answer;
    this.closed = false;
    this.holder = el("div", { class: "seq-holder" });
    this.tip = el("div", { class: "seq-tip popover", id: "seq-outside-names", popover: "manual", role: "tooltip" });
    const notes = el("div", { class: "seq-notes" });
    for (const text of answer.notes ?? []) note(notes, text);
    host.replaceChildren(this.holder, notes, this.tip);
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

  render() {
    this.hideTip();
    const focused = this.canvas?.contains(document.activeElement) ? document.activeElement.dataset.focus : null;
    this.lastWidth = this.holder.clientWidth;
    const participants = this.answer.participants ?? [];
    const steps = this.answer.steps ?? [];
    const room = Math.max(1, this.lastWidth - 2);
    const measure = el("div", { class: "seq-measure", "aria-hidden": "true", inert: true });
    this.holder.append(measure);
    const heads = participants.map((participant) => this.link(participant, "seq-head", participant.label));
    const labels = steps.map((step) => step.note != null ? this.link(step, "seq-out", step.note)
      : step.text ? this.link(step, "seq-label", step.text) : null);
    let layout;
    try {
      const sizing = this.measureColumns(steps, heads, labels, { room, measure, participants });
      layout = { ...sizing, ...this.measureHeads(participants, heads, { ...sizing, measure }) };
      layout.rows = this.measureSteps(steps, labels, { ...layout, measure });
    } finally {
      measure.remove();
    }
    const canvas = el("div", { class: "seq-picture", role: "group", "aria-label": this.answer.title });
    canvas.style.width = `${layout.width}px`;
    this.drawPicture(canvas, layout);
    this.canvas = canvas;
    this.holder.replaceChildren(canvas);
    if (focused != null) layout.focusTargets.get(focused)?.focus({ preventScroll: true });
  }

  measureColumns(steps, heads, labels, { room, measure, participants }) {
    let minColumn = MIN_COL;
    for (const label of heads) {
      label.style.width = "min-content";
      measure.append(label);
      minColumn = Math.max(minColumn, label.offsetWidth + 6);
    }
    labels.forEach((label, index) => {
      if (!label) return;
      label.style.width = "min-content";
      measure.append(label);
      const step = steps[index];
      const needsSide = step.note != null || step.from === step.to;
      minColumn = Math.max(minColumn, needsSide ? 2 * (label.offsetWidth + 28) : label.offsetWidth + 12);
    });
    const col = Math.max(minColumn, Math.min(MAX_COL, Math.floor((room - 2 * SIDE) / Math.max(1, participants.length))));
    const width = Math.max(room, participants.length * col + 2 * SIDE);
    const left = Math.round((width - participants.length * col) / 2);
    return { col, width, left };
  }

  measureHeads(participants, heads, { col, left, measure }) {
    const lines = new Map();
    const focusTargets = new Map();
    let headHeight = HEAD_H;
    participants.forEach((participant, index) => {
      const label = heads[index];
      const key = `participant:${participant.key}`;
      label.dataset.focus = key;
      setTitle(label, participant.band);
      label.style.width = `${col - 6}px`;
      measure.append(label);
      headHeight = Math.max(headHeight, label.offsetHeight);
      lines.set(participant.key, { label, x: left + index * col + col / 2 });
      focusTargets.set(key, label);
    });
    return { lines, focusTargets, headHeight };
  }

  measureSteps(steps, labels, { lines, width, col, measure, focusTargets }) {
    return steps.map((step, index) => {
      const row = this.row(step, { lines, width, col, measure, label: labels[index] });
      if (row.label) {
        row.label.dataset.focus = `step:${index}`;
        row.label.style.width = `${row.w}px`;
        measure.append(row.label);
        row.h = row.label.offsetHeight;
        focusTargets.set(`step:${index}`, row.label);
      }
      return row;
    });
  }

  drawPicture(canvas, { headHeight, rows, lines, width, col }) {
    let y = headHeight + 18;
    for (const row of rows) {
      row.top = y;
      row.height = Math.max(ROW_H, (row.h ?? 0) + 18);
      y += row.height;
    }
    const height = y + 16;
    canvas.style.height = `${height}px`;
    const art = svg("svg", {
      class: "seq-lines", width, height, viewBox: `0 0 ${width} ${height}`, "aria-hidden": "true",
    }, svg("defs", {}, svg("marker", {
      id: "seq-head", viewBox: "0 0 10 10", refX: 9, refY: 5, markerUnits: "userSpaceOnUse",
      markerWidth: 9, markerHeight: 9, orient: "auto",
    }, svg("path", { d: "M0 0 L10 5 L0 10 z", class: "seq-arrowhead" }))));
    canvas.append(art);
    for (const line of lines.values()) {
      art.append(svg("line", { x1: line.x, y1: headHeight + 8, x2: line.x, y2: height - 6, class: "seq-life" }));
      line.label.classList.add("placed");
      line.label.style.left = `${line.x - col / 2 + 3}px`;
      line.label.style.height = `${headHeight}px`;
      canvas.append(line.label);
    }
    for (const row of rows) this.drawRow(row, canvas, art);
  }

  link(entry, className, text) {
    const selected = entry.node === this.context.node && (entry.symbol ?? null) === this.context.symbol;
    const selectable = entry.node && !selected;
    const image = entry.role ? marker(entry.role) : treeIcon(entry.icon);
    return el(selectable ? "button" : "span", {
      type: selectable ? "button" : null, class: `${className}${selected ? " selected" : ""}`,
      "aria-current": selected ? "true" : null,
      "data-key": selected ? "selected" : null,
      onclick: selectable ? () => this.context.select(entry.node, entry.symbol) : null,
    }, image, el("span", { class: "nm", nameText: text }));
  }

  row(step, { lines, width, col, measure, label }) {
    if (step.note != null) {
      const from = lines.get(step.beside);
      label.dataset.key = "outside";
      label.style.width = "max-content";
      label.style.maxWidth = `${width - 2 * SIDE}px`;
      measure.append(label);
      const naturalWidth = label.offsetWidth;
      const rightRoom = width - from.x - 24 - SIDE;
      const leftRoom = from.x - 24 - SIDE;
      const leftward = rightRoom < naturalWidth && leftRoom > rightRoom;
      const w = Math.max(1, Math.min(naturalWidth, leftward ? leftRoom : rightRoom));
      this.outside(label, step.outsideNames ?? []);
      return { step, from, label, w, x: leftward ? from.x - 24 - w : from.x + 24, leftward };
    }
    const from = lines.get(step.from);
    const to = lines.get(step.to);
    const self = from === to;
    if (!self) {
      const w = Math.min(width - 2 * SIDE, Math.max(MIN_COL, Math.abs(to.x - from.x) - 12));
      const x = Math.max(SIDE, Math.min(width - SIDE - w, (from.x + to.x - w) / 2));
      return { step, from, to, self, label, x, w };
    }
    const leftward = width - from.x - 28 < Math.min(col, from.x - 28);
    const room = leftward ? from.x - 28 - SIDE : width - from.x - 28 - SIDE;
    const w = Math.max(1, room);
    return { step, from, to, self, label, w, x: leftward ? from.x - 28 - w : from.x + 28, leftward };
  }

  drawRow(row, canvas, art) {
    const { step, from, to } = row;
    const outside = step.note != null;
    const kind = step.kind ?? "outside";
    const props = {
      class: `seq-arrow how-${kind}${step.isDashed ? " dashed" : ""}`,
      "data-key": kind, "marker-end": "url(#seq-head)",
    };
    const y = outside ? row.top + 8 + row.h / 2 : row.top + row.height - 10;
    if (outside) {
      art.append(svg("line", { ...props, x1: from.x, y1: y, x2: from.x + (row.leftward ? -20 : 20), y2: y }));
    } else if (row.self) {
      const direction = row.leftward ? -1 : 1;
      art.append(svg("path", { ...props, d: `M${from.x} ${y - 12} H${from.x + direction * LOOP} V${y} H${from.x + direction * 3}` }));
    } else {
      art.append(svg("line", { ...props, x1: from.x, y1: y, x2: to.x + (to.x > from.x ? -2 : 2), y2: y }));
    }
    if (row.label) {
      row.label.classList.add("placed");
      row.label.style.left = `${row.x}px`;
      row.label.style.top = `${row.top + (outside ? 8 : 4)}px`;
      canvas.append(row.label);
    }
  }

  outside(label, names) {
    if (!names.length) return;
    label.setAttribute("tabindex", "0");
    label.setAttribute("aria-describedby", this.tip.id);
    const show = () => {
      this.tip.replaceChildren(el("ul", {}, names.map((name) => el("li", { nameText: name }))));
      this.tip.showPopover();
      placePopover(this.tip, label);
    };
    for (const event of ["mouseenter", "focus"]) label.addEventListener(event, show);
    for (const event of ["mouseleave", "blur"]) label.addEventListener(event, () => {
      if (!label.matches(":hover") && document.activeElement !== label) this.hideTip();
    });
  }

  hideTip() {
    if (this.tip.matches(":popover-open")) this.tip.hidePopover();
  }

  close() {
    this.closed = true;
    this.hideTip();
    this.observer.disconnect();
    this.events.abort();
  }
}
