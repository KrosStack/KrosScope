import { el, loading, problem, revealOpened } from "./dom.js";
import { pendingFeedback } from "./feedback.js";

// The answer supplies the complete button label, with its unit.
export function expandable(content, label, load, render, context) {
  if (typeof label !== "string" || !label) return content;
  const host = el("div", { class: "expansion" });
  const status = el("div");
  let expanded = null;
  let opened = false;
  const button = el("button", {
    type: "button", class: "more", text: label, "aria-expanded": "false",
    onclick: () => open(),
  });
  const show = (next) => {
    const before = button.getBoundingClientRect().top;
    opened = next;
    button.setAttribute("aria-expanded", String(opened));
    button.setAttribute("aria-label", label);
    host.replaceChildren(button, opened ? expanded : content, status);
    revealOpened(button, before, null);
    button.focus({ preventScroll: true });
  };
  const open = () => {
    if (context.signal.aborted) return;
    if (expanded) return show(!opened);
    return loadExpansion({ button, status, context, load, ready: (answer, follow) => {
      expanded = render(answer);
      status.replaceChildren();
      button.disabled = false;
      if (follow) show(true);
    } });
  };
  host.addEventListener("keydown", (event) => {
    if (event.key !== "Escape" || event.defaultPrevented || !opened || host.closest(".results, .inside-card")) return;
    event.preventDefault();
    event.stopPropagation();
    show(false);
  });
  host.append(content, button, status);
  return host;
}

async function loadExpansion(request) {
  const { button, status, context, load, ready } = request;
  if (context.signal.aborted) return;
  const feedback = pendingFeedback(button, context.signal);
  button.disabled = true;
  loading(status);
  try {
    const answer = await load();
    if (!feedback.current()) return;
    ready(answer, feedback.active());
  } catch (failure) {
    if (feedback.current() && !context.report(failure)) problem(status, failure, () => loadExpansion(request));
  } finally {
    if (feedback.current()) button.disabled = false;
  }
}
