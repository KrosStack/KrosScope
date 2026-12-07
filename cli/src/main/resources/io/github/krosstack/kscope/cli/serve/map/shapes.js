import { el } from "./dom.js";

// One shape per role, drawn the same way in a list row, in a picture and in the key.

const SVG = "http://www.w3.org/2000/svg";

export function svg(tag, props = {}, ...children) {
  const node = document.createElementNS(SVG, tag);
  for (const [name, value] of Object.entries(props)) {
    if (value == null || value === false) continue;
    if (name === "style") throw new TypeError("Assign positions through CSSOM.");
    if (name === "text") node.textContent = value;
    else if (name.startsWith("on")) node.addEventListener(name.slice(2), value);
    else if (value != null) node.setAttribute(name, value);
  }
  for (const child of children) {
    if (child != null) node.append(child);
  }
  return node;
}

// The outline of a role inside a box of width w and height h, as SVG elements.
export function outline(role, w, h) {
  const r = Math.min(6, h / 4);
  switch (role) {
    case "function":
      return [svg("rect", { x: 0.5, y: 0.5, width: w - 1, height: h - 1, rx: Math.min(18, h / 2) })];
    case "ui-function":
      return [svg("rect", { x: 0.5, y: 0.5, width: w - 1, height: h - 1, rx: r }),
        svg("path", { d: `M0.5 ${Math.min(6, Math.round(h * 0.3)) + 0.5} H${w - 0.5}`, class: "inner" })];
    case "view-model": {
      const cut = Math.min(11, h / 2, w / 4);
      return [svg("path", { d: `M${cut} 0.5 H${w - cut} L${w - 0.5} ${h / 2} L${w - cut} ${h - 0.5} H${cut} L0.5 ${h / 2} Z` })];
    }
    case "database": {
      const cap = Math.min(7, Math.max(2.5, h * 0.16));
      return [svg("path", { d: `M0.5 ${cap} V${h - cap} C0.5 ${h + cap * 0.3} ${w - 0.5} ${h + cap * 0.3} ${w - 0.5} ${h - cap} V${cap} C${w - 0.5} ${-cap * 0.3} 0.5 ${-cap * 0.3} 0.5 ${cap} Z` }),
        svg("path", { d: `M0.5 ${cap} C0.5 ${cap * 2.3} ${w - 0.5} ${cap * 2.3} ${w - 0.5} ${cap}`, class: "inner" })];
    }
    case "interface":
      return [svg("rect", { x: 0.5, y: 0.5, width: w - 1, height: h - 1 }),
        svg("rect", { x: 3, y: 3, width: w - 6, height: h - 6, class: "inner" })];
    case "property": {
      const lean = Math.min(11, h * 0.45, w / 5);
      return [svg("path", { d: `M${lean} 0.5 H${w - 0.5} L${w - lean} ${h - 0.5} H0.5 Z` })];
    }
    case "test":
      return [svg("rect", { x: 0.5, y: 0.5, width: w - 1, height: h - 1, rx: r }),
        svg("path", { d: `M${w - Math.min(19, h * 0.75)} ${h * 0.5} l${Math.min(4, h * 0.16)} ${Math.min(4, h * 0.18)} l${Math.min(7, h * 0.3)} ${-Math.min(8, h * 0.36)}`, class: "inner tick" })];
    case "generated": {
      const point = Math.min(12, h / 2, w / 5);
      return [svg("path", { d: `M0.5 0.5 H${w - point} L${w - 0.5} ${h / 2} L${w - point} ${h - 0.5} H0.5 Z` })];
    }
    case "library":
      return [svg("rect", { x: 0.5, y: 0.5, width: w - 1, height: h - 1, rx: 2, class: "hatched" })];
    default:
      return [svg("rect", { x: 0.5, y: 0.5, width: w - 1, height: h - 1, rx: 1.5 })];
  }
}

// A small picture of the role for a row of a list.
export function marker(role, title) {
  const picture = svg("svg", { class: `mark role-${role}`, "data-role": role, width: 20, height: 14, viewBox: "0 0 20 14", "aria-hidden": "true" }, ...outline(role, 20, 14));
  if (title) picture.append(svg("title", { text: title }));
  return picture;
}

// The pattern that marks what lies outside the project. Put once into the page.
export function hatchDefs() {
  return svg("svg", { width: 0, height: 0, class: "defs" },
    svg("defs", {},
      svg("pattern", { id: "hatch", width: 5, height: 5, patternUnits: "userSpaceOnUse", patternTransform: "rotate(45)" },
        svg("rect", { width: 5, height: 5, class: "hatch-ground" }),
        svg("path", { d: "M0 0 V5", class: "hatch-line" })),
      arrow()));
}

function arrow() {
  return svg("marker", { id: "arrow", viewBox: "0 0 10 10", refX: 8.5, refY: 5, markerWidth: 7, markerHeight: 7, orient: "auto-start-reverse" },
    svg("path", { d: "M0 0 L10 5 L0 10 z", class: "arrow" }));
}

const TREE_ICONS = {
  workspace: "M2 3h12v8H2z M5 13h6",
  repository: "M3 2h10v10H3z M3 5h10 M5 8h3",
  group: "M1.5 4h4.5l1.5 1.5h7v7h-13z",
  module: "M2 4h12v8H2z M2 4l2-2h8l2 2",
  "root-files": "M1.5 4h4.5l1.5 1.5h7v7h-13z",
  "source-set": "M1.5 4h4.5l1.5 1.5h7v7h-13z",
  directory: "M1.5 4h4.5l1.5 1.5h7v7h-13z",
  file: "M4 1.5h5.5l3 3v9H4z M9.5 1.5v3h3",
  libraries: "M3 2v11 M6 2v11 M9 3l3.5 9.5",
  "library-group": "M3 2v11 M6 2v11 M9 3l3.5 9.5",
  library: "M4 2h8v11H4z M6 5h4",
};

export function treeIcon(kind) {
  return svg("svg", { class: `icon icon-${kind}`, "data-key": kind, width: 16, height: 15, viewBox: "0 0 16 15", "aria-hidden": "true" },
    svg("path", { d: TREE_ICONS[kind] ?? "" }));
}

// A tag of one or two words on a row or an arrow; its meaning is its title.
export function tag(name, title) {
  return el("span", { class: `tag tag-${name}`, "data-key": name, title, text: name });
}

// A switch of a picture: a chip of at most three words, pressed or not.
export function chip({ text, pressed = false, onclick }) {
  return el("button", { type: "button", class: "chip", "aria-pressed": String(pressed), text, onclick });
}
