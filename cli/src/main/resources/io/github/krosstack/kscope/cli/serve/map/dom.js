export function el(tag, props = {}, ...children) {
  const node = document.createElement(tag);
  for (const [name, value] of Object.entries(props)) {
    if (value == null || value === false) continue;
    if (name === "style") throw new TypeError("Assign positions through CSSOM.");
    if (name === "text") node.textContent = value;
    else if (name === "nameText") setName(node, value);
    else if (name === "title") setTitle(node, value);
    else if (name.startsWith("on")) node.addEventListener(name.slice(2), value);
    else node.setAttribute(name, value);
  }
  for (const child of children.flat()) {
    if (child != null && child !== false) node.append(child);
  }
  return node;
}

export function setTitle(node, value) {
  if (value != null && String(value).trim()) node.setAttribute("title", value);
  else node.removeAttribute("title");
}

export function setName(node, value, breaks = /(?<=\p{Ll})(?=\p{Lu})|(?<=[_/:,(])|(?<=\.)(?![^.]{0,5}$)|(?<=\p{L})(?=\p{N})|(?<=\p{N})(?=\p{L})/u) {
  node.classList.add("name-text");
  node.replaceChildren();
  String(value ?? "").split(breaks).forEach((word, index) => {
    if (index) node.append(el("wbr"));
    node.append(document.createTextNode(word));
  });
  return node;
}

export function listRow({ image, label, facts = [], ...props }) {
  return el(props.type === "button" ? "button" : "div", {
    ...props, class: `list-row ${props.class ?? ""}`,
  }, image, typeof label === "string" ? el("span", { class: "list-name", nameText: label }) : label,
  el("span", { class: "row-facts" }, facts));
}

export function loading(host) {
  host.replaceChildren(el("p", { class: "quiet", role: "status", text: "Loading" }));
}

export function problem(host, failure, retry) {
  host.replaceChildren(el("div", { class: "problem-box", role: "alert" },
    el("p", { class: "problem", text: failure.message || "The server did not answer." }),
    el("button", { type: "button", class: "retry", text: "Try again", onclick: retry })));
}

export function note(host, text) {
  if (text) host.append(el("p", { class: "note", nameText: text }));
}

export function revealIn(container, row) {
  if (!row) return;
  const box = container.getBoundingClientRect();
  const at = row.getBoundingClientRect();
  if (at.top < box.top) container.scrollTop -= box.top - at.top + 4;
  else if (at.bottom > box.bottom) container.scrollTop += at.bottom - box.bottom + 4;
}

export function revealOpened(opener, previousTop, firstRow) {
  const container = opener.closest(".results") ?? opener.closest(".stage");
  if (!container) return;
  container.scrollTop += opener.getBoundingClientRect().top - previousTop;
  revealIn(container, opener);
  revealIn(container, firstRow);
}

// Popovers use the viewport, so an opened key stays beside its marked opener at any zoom.
export function placePopover(popover, opener) {
  const edge = 8;
  const at = opener.getBoundingClientRect();
  popover.style.maxWidth = `${document.documentElement.clientWidth - edge * 2}px`;
  popover.style.maxHeight = `${window.innerHeight - edge * 2}px`;
  const box = popover.getBoundingClientRect();
  popover.style.left = `${Math.max(edge, Math.min(at.right - box.width, window.innerWidth - box.width - edge))}px`;
  const below = at.bottom + edge;
  const top = below + box.height <= window.innerHeight - edge ? below : at.top - box.height - edge;
  popover.style.top = `${Math.max(edge, top)}px`;
}
