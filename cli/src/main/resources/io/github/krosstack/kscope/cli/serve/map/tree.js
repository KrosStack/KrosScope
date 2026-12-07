import { el, revealIn } from "./dom.js";
import { treeIcon } from "./shapes.js";

export class Tree {
  constructor(host, select, canReveal = () => true) {
    this.host = host;
    this.select = select;
    this.canReveal = canReveal;
    this.open = new Set();
    this.node = null;
  }

  adopt(root) {
    this.root = root;
    this.open.add(root.id);
    this.draw();
  }

  show(node, symbol = null) {
    const follow = this.canReveal();
    this.node = node;
    this.symbol = symbol;
    const openParents = (branch) => {
      if (branch.id === node) return true;
      for (const child of branch.children ?? []) {
        if (openParents(child)) {
          this.open.add(branch.id);
          return true;
        }
      }
      return false;
    };
    if (follow) openParents(this.root);
    this.draw();
    if (follow) revealIn(this.host, this.host.querySelector('[aria-current="true"]'));
  }

  draw() {
    if (!this.root) return;
    const scroll = this.host.scrollTop;
    const focused = this.host.contains(document.activeElement) ? document.activeElement : null;
    const focusId = focused?.dataset.node;
    const focusKind = focused?.dataset.control;
    this.host.replaceChildren(el("ul", { class: "tree" }, this.row(this.root, 0)));
    this.host.scrollTop = scroll;
    if (focusId) {
      for (const control of this.host.querySelectorAll("[data-control]")) {
        if (control.dataset.node === focusId && control.dataset.control === focusKind) {
          control.focus({ preventScroll: true });
          break;
        }
      }
    }
  }

  row(node, depth) {
    const children = node.children ?? [];
    const parent = children.length > 0;
    const opened = this.open.has(node.id);
    const current = node.id === this.node;
    const arrow = parent && depth > 0 ? el("button", {
      type: "button", class: "twisty", "data-node": node.id, "data-control": "toggle",
      "aria-label": `${opened ? "Close" : "Open"} ${node.label}`,
      "aria-expanded": String(opened), text: opened ? "\u25be" : "\u25b8", onclick: () => this.toggle(node),
    }) : el("span", { class: "twisty-space", "aria-hidden": "true" });
    const inert = current && this.symbol == null && (!parent || depth === 0);
    const row = el(inert ? "span" : "button", {
      type: inert ? null : "button", class: `row kind-${node.kind}`, "data-node": node.id,
      tabindex: inert ? "-1" : null,
      "data-control": "select", "aria-current": String(current),
      onclick: inert ? null : () => {
        if (current && this.symbol == null && parent) this.toggle(node);
        else {
          if (parent) this.open.add(node.id);
          this.select(node.id);
        }
      },
    }, treeIcon(node.icon), el("span", { class: "name", nameText: node.label }),
    node.tag ? el("span", { class: "tag", text: node.tag }) : null);
    const line = el("div", { class: "tree-line" }, arrow, row);
    line.style.paddingInlineStart = `${depth * 14}px`;
    const item = el("li", {}, line);
    if (parent && (opened || depth === 0)) {
      item.append(el("ul", { class: "tree" }, children.map((child) => this.row(child, depth + 1))));
    }
    return item;
  }

  toggle(node) {
    if (this.open.has(node.id)) this.open.delete(node.id);
    else this.open.add(node.id);
    this.draw();
    if (this.host.contains(document.activeElement)) {
      revealIn(this.host, document.activeElement);
      const firstChild = document.activeElement.closest("li")?.querySelector(":scope > ul > li > .tree-line");
      if (this.open.has(node.id)) revealIn(this.host, firstChild);
    }
  }
}
