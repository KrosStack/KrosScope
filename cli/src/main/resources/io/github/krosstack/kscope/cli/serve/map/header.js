import { el, placePopover } from "./dom.js";
import { marker, treeIcon } from "./shapes.js";

export function drawSubject(host, subject) {
  const image = subject.role ? marker(subject.role, subject.proof) : treeIcon(subject.icon);
  host.replaceChildren(el("h1", { tabindex: "-1" }, image, el("span", { nameText: subject.title })));
  const facts = el("p", { class: "facts" });
  for (const fact of subject.facts ?? []) facts.append(el("span", { class: "fact", nameText: fact }));
  host.append(facts);
  if (subject.path) host.append(el("p", { class: "path", nameText: subject.path }));
  if (subject.signature) host.append(el("pre", { class: "signature", nameText: subject.signature }));
}

export function drawTabs(host, tabs, shown, choose) {
  const buttons = [];
  for (const tab of tabs) {
    const button = el("button", {
      type: "button", class: "tab", role: "tab", id: `tab-${tab.id}`,
      "aria-selected": String(tab.id === shown), "aria-controls": "view",
      "aria-current": tab.id === shown ? "page" : null,
      tabindex: tab.id === shown ? "0" : "-1", text: tab.title,
      onclick: () => { if (tab.id !== shown) choose(tab.id); },
    });
    buttons.push(button);
  }
  const list = el("div", { class: "tab-list", role: "tablist", "aria-label": "Pictures" }, buttons);
  list.addEventListener("keydown", (event) => {
    const current = buttons.indexOf(document.activeElement);
    if (current < 0 || !["ArrowLeft", "ArrowRight", "Home", "End"].includes(event.key)) return;
    event.preventDefault();
    let next = current;
    if (event.key === "Home") next = 0;
    else if (event.key === "End") next = buttons.length - 1;
    else next = (current + (event.key === "ArrowRight" ? 1 : -1) + buttons.length) % buttons.length;
    for (const button of buttons) button.tabIndex = -1;
    buttons[next].tabIndex = 0;
    buttons[next].focus();
  });
  const chips = el("div", { class: "chips", role: "group", "aria-label": "Picture options" });
  const keyHost = el("div", { class: "key-host" });
  host.replaceChildren(list, el("div", { class: "tools" }, chips, keyHost));
  return { chips, keyHost };
}

export class Trail {
  constructor(host, select) {
    this.host = host;
    this.select = select;
    this.parts = [];
    this.observer = new ResizeObserver(([entry]) => {
      if (entry.contentRect.width === this.width) return;
      this.width = entry.contentRect.width;
      this.draw();
    });
    this.observe();
  }

  show(parts) {
    this.parts = parts ?? [];
    this.draw();
  }

  draw() {
    const active = this.host.contains(document.activeElement);
    this.host.classList.add("measuring");
    let folded = 0;
    this.line(folded);
    while (this.host.scrollWidth > this.host.clientWidth + 1 && folded < this.parts.length - 3) {
      this.line(++folded);
    }
    this.host.classList.remove("measuring");
    if (active) this.host.querySelector(".fold")?.focus({ preventScroll: true });
  }

  crumb(part, here = false) {
    if (here) return el("span", { class: "crumb here", nameText: part.label, "aria-current": "location" });
    return el("button", {
      type: "button", class: "crumb", nameText: part.label,
      onclick: () => this.select(part.node, part.symbol),
    });
  }

  line(folded) {
    const nodes = [];
    let menu = null;
    const append = (node) => {
      if (nodes.length) nodes.push(el("span", { class: "sep", text: "\u203a", "aria-hidden": "true" }));
      nodes.push(node);
    };
    this.parts.forEach((part, index) => {
      if (index > 0 && index <= folded) {
        if (index === 1) {
          menu = el("div", { class: "trail-menu popover", popover: "auto", "aria-label": "Trail" });
          const button = el("button", {
            type: "button", class: "crumb fold", text: "\u2026",
            "aria-label": "Show the folded trail", "aria-expanded": "false",
            onclick: () => {
              menu.togglePopover();
              if (menu.matches(":popover-open")) placePopover(menu, button);
            },
          });
          menu.addEventListener("toggle", () => {
            button.setAttribute("aria-expanded", String(menu.matches(":popover-open")));
          });
          menu.addEventListener("keydown", (event) => {
            if (event.key !== "Escape") return;
            event.preventDefault();
            menu.hidePopover();
            button.focus({ preventScroll: true });
          });
          append(button);
        }
        menu.append(this.crumb(part));
      } else append(this.crumb(part, index === this.parts.length - 1));
    });
    this.host.replaceChildren(...nodes);
    if (menu) this.host.append(menu);
  }

  close() {
    this.observer.disconnect();
  }

  observe() {
    this.observer.observe(this.host);
  }
}
