import { el, placePopover } from "./dom.js";
import { marker, svg, treeIcon } from "./shapes.js";

// The wire contract groups entries by picture id in pictures; all visible words come from this answer.
export function pictureKey(answer, picture) {
  return { roles: answer.roles ?? [], entries: answer.pictures?.[picture] ?? [] };
}

export function drawKey(host, key, signal) {
  host.replaceChildren();
  if (!key.roles.length && !key.entries.length) return;
  const panel = el("section", { class: "help popover", popover: "auto", "aria-label": "Picture key" });
  const refill = () => {
    const { roles, entries } = drawnKey(key, panel);
    panel.replaceChildren(...roles.map((role) =>
      el("div", { class: "key-entry", title: role.proof },
        marker(role.role, role.proof), el("span", { nameText: role.name }),
        el("span", { class: "quiet", text: role.proof }))),
    ...key.entries.filter((entry) => entries.has(entry.id)).map((entry) =>
      el("div", { class: "key-entry" }, sample(entry.id, entries.get(entry.id)),
        el("span", { nameText: entry.name }), el("span", { class: "quiet", nameText: entry.sentence }))));
  };
  const button = el("button", {
    type: "button", class: "help-button", text: "?", "aria-label": "Open the picture key",
    "aria-expanded": "false", onclick: () => {
      if (!panel.matches(":popover-open")) refill();
      panel.togglePopover();
      if (panel.matches(":popover-open")) placePopover(panel, button);
    },
  });
  panel.addEventListener("toggle", () => {
    const opened = panel.matches(":popover-open");
    button.setAttribute("aria-expanded", String(opened));
    button.setAttribute("aria-label", opened ? "Close the picture key" : "Open the picture key");
  });
  window.addEventListener("resize", () => {
    if (panel.matches(":popover-open")) placePopover(panel, button);
  }, { signal });
  document.addEventListener("keydown", (event) => {
    if (event.key !== "Escape" || !panel.matches(":popover-open")) return;
    event.preventDefault();
    panel.hidePopover();
    button.focus({ preventScroll: true });
  }, { signal });
  host.replaceChildren(button, panel);
  observeKey(key, panel, button, signal);
}

function observeKey(key, panel, button, signal) {
  const update = () => {
    const { roles, entries } = drawnKey(key, panel);
    const empty = !roles.length && !entries.size;
    if (button.hidden !== empty) button.hidden = empty;
    if (empty && panel.matches(":popover-open")) panel.hidePopover();
  };
  const observer = new MutationObserver((changes) => {
    if (changes.some((change) => !panel.contains(change.target) && change.target !== button)) update();
  });
  signal.addEventListener("abort", () => {
    observer.disconnect();
    if (panel.matches(":popover-open")) panel.hidePopover();
  }, { once: true });
  observer.observe(document.body, {
    childList: true, subtree: true, attributes: true,
    attributeFilter: ["data-key", "data-role", "hidden", "class"],
  });
  update();
}

function drawnKey(key, panel) {
  const drawn = (selector) => [...document.querySelectorAll(selector)].filter((node) =>
    !panel.contains(node) && !node.closest("[hidden]") && node.getClientRects().length &&
    getComputedStyle(node).visibility !== "hidden");
  const roles = new Set(drawn("[data-role]").map((node) => node.dataset.role));
  const codes = new Set(key.entries.map((entry) => entry.id));
  const entries = new Map();
  for (const node of drawn("[data-key]")) {
    if (!node.closest("#view, #subject, #tabs")) continue;
    const value = node.dataset.key;
    // Task reason ids are whole phrases; other markers can carry several space-separated codes.
    const ids = codes.has(value) ? [value] : value.split(" ");
    for (const id of ids) {
      if (!codes.has(id)) continue;
      if (!entries.has(id)) entries.set(id, []);
      entries.get(id).push(node);
    }
  }
  return { roles: key.roles.filter((role) => roles.has(role.role)), entries };
}

function sample(id, nodes) {
  return lineSample(id, nodes) ?? tagSample(nodes) ?? iconSample(nodes);
}

function lineSample(id, nodes) {
  if (id === "outside") return null;
  const line = nodes.find((node) => node.classList.contains("inside-line") ? node.classList.contains(id)
    : (node.classList.contains("flow-line") || node.classList.contains("seq-arrow")) && node.classList.contains(`how-${id}`));
  if (!line) return null;
  return svg("svg", { class: "key-line", width: 52, height: 16, viewBox: "0 0 52 16", "aria-hidden": "true" },
    svg("path", { d: "M2 8 H42", class: line.getAttribute("class"), "marker-end": line.getAttribute("marker-end") }));
}

function tagSample(nodes) {
  const mark = nodes.find((node) => node.matches(".tag, .family-word, .family-mod, .family-count"));
  return mark ? el("span", { class: mark.getAttribute("class"), text: mark.textContent, "aria-hidden": "true" }) : null;
}

function iconSample(nodes) {
  const target = nodes.find((node) => node.matches(".icon") || node.querySelector(".icon"));
  if (!target) return null;
  const icon = target.matches(".icon") ? target : target.querySelector(".icon");
  const picture = treeIcon(icon.dataset.key);
  return target.classList.contains("likely")
    ? el("span", { class: target.getAttribute("class"), "aria-hidden": "true" }, picture) : picture;
}
