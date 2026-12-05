import { el, revealIn } from "./dom.js";
import { marker } from "./shapes.js";

export class Members {
  constructor(host, select) {
    this.host = host;
    this.select = select;
    this.node = null;
  }

  show(selection, symbol, follow = true) {
    if (selection.kind !== "file") return this.clear();
    const focused = this.host.contains(document.activeElement) ? document.activeElement.dataset.symbol : null;
    const scroll = this.node === selection.node || !follow ? this.host.scrollTop : 0;
    this.node = selection.node;
    const rows = selection.members ?? [];
    const list = el("ul", { class: "members" });
    for (const member of rows) {
      const current = member.node === selection.node && member.symbol === symbol;
      const button = el(current ? "span" : "button", {
        type: current ? null : "button", class: "member", title: member.proof,
        "data-symbol": member.symbol, tabindex: current ? "-1" : null,
        "aria-current": String(current),
        onclick: current ? null : () => this.select(member.node, member.symbol),
      }, marker(member.role, member.proof),
      el("span", { class: "member-name" },
        el("span", { class: "name", nameText: member.name }),
        el("span", { class: "tail", nameText: member.rest })));
      button.style.paddingInlineStart = `min(30%, ${(member.depth ?? 0) * 14 + 8}px)`;
      list.append(el("li", {}, button));
    }
    this.host.replaceChildren(selection.kind === "file" && !rows.length
      ? el("p", { class: "quiet", text: "No declarations" }) : list);
    this.host.scrollTop = scroll;
    if (follow) revealIn(this.host, this.host.querySelector('[aria-current="true"]'));
    if (focused) {
      for (const member of this.host.querySelectorAll("[data-symbol]")) {
        if (member.dataset.symbol === focused) member.focus({ preventScroll: true });
      }
    }
  }

  clear() {
    this.node = null;
    this.host.replaceChildren();
  }
}
