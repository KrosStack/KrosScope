/**
 * View contract (parts 2 and 3): export draw(host, context), optionally async, returning a cleanup function.
 * host is empty on entry. context.node / symbol are opaque ids; tab is the open id; selection is the select answer.
 * context.request(route, params = {}) reads relative api routes, caches per snapshot, and rejects after signal abort.
 * context.select(node, symbol = null) changes the fragment; context.chips is the picture's empty chip slot.
 * context.view is the optional view= fragment value; context.setView(value) remembers it for this view.
 * setView(null) removes it; updating it does not redraw. A view interprets its own value, not other views'.
 * context.key = {roles, entries} comes from api/key pictures[tab]; signal ends this drawing's lifetime.
 * context.report(error) consumes abort/version changes; other errors need problem(host, error, retry).
 * Geometry, wrapping, open state and focus belong here. Models, ordering, counts and numbered labels do not.
 * Tasks additionally receive context.query and context.keyHost for the key beside their query heading.
 * Missing lists are read with ?? []; draw must never mutate an answer.
 */
import { Snapshot, SnapshotChanged } from "./api.js";
import { fragment, navigate, readAddress, remember, resolveSelection } from "./address.js";
import { el, loading, problem, setName } from "./dom.js";
import { pendingFeedback } from "./feedback.js";
import { drawSubject, drawTabs, Trail } from "./header.js";
import { drawKey, pictureKey } from "./key.js";
import { Live, showReadAt } from "./live.js";
import { Members } from "./members.js";
import { Search } from "./search.js";
import { hatchDefs } from "./shapes.js";
import { Tree } from "./tree.js";
import { draw as drawAffects } from "./view-affects.js";
import { draw as drawTasks } from "./view-tasks.js";
import { draw as drawUses } from "./view-uses.js";
import { draw as drawHierarchy } from "./view-hierarchy.js";
import { draw as drawInside } from "./view-inside.js";
import { draw as drawFlow } from "./view-flow.js";
import { draw as drawSequence } from "./view-sequence.js";

const views = {
  "flow": drawFlow,
  "sequence": drawSequence,
  "inside": drawInside,
  "uses": drawUses,
  "hierarchy": drawHierarchy,
  "affects": drawAffects,
};
const byId = (id) => document.getElementById(id);

class Explorer {
  constructor() {
    this.refreshTurn = 0;
    this.tree = new Tree(byId("tree"), (node, symbol) => this.select(node, symbol),
      () => this.navigationFeedback?.active() ?? false);
    this.members = new Members(byId("members"), (node, symbol) => this.select(node, symbol));
    this.trail = new Trail(byId("trail"), (node, symbol) => this.select(node, symbol));
    this.search = new Search(byId("search"), byId("results"), {
      request: (route, params) => this.snapshot.request(route, params),
      select: (node, symbol) => this.select(node, symbol), tasks: (task) => navigate({ task }),
      changed: (failure) => this.report(failure),
    });
    document.body.append(hatchDefs());
    byId("home").addEventListener("click", (event) => {
      if (!this.snapshot) return;
      event.preventDefault();
      this.select(this.snapshot.tree.root.id);
    });
    window.addEventListener("hashchange", () => this.route());
    this.live = new Live(byId("live"), (state) => {
      if (this.snapshot?.version !== String(state.version)) this.refresh();
      else this.route();
    });
    window.addEventListener("pagehide", () => this.close());
    window.addEventListener("pageshow", (event) => {
      if (event.persisted) {
        this.trail.observe();
        this.live.connect();
        this.refresh();
      }
    });
    this.refresh();
  }

  select(node, symbol = null) {
    navigate({ node, symbol });
  }

  stopView() {
    this.controller?.abort();
    this.cleanup?.();
    this.cleanup = null;
  }

  async refresh() {
    const turn = ++this.refreshTurn;
    this.refreshing = true;
    this.stopView();
    this.search.close();
    this.snapshot = null;
    byId("search").disabled = true;
    showReadAt(byId("read-at"), null);
    byId("tabs").replaceChildren();
    loading(byId("view"));
    try {
      const snapshot = await Snapshot.read();
      if (turn !== this.refreshTurn) return;
      this.snapshot = snapshot;
      setName(byId("workspace"), snapshot.tree.root.label);
      byId("home").href = fragment({ node: snapshot.tree.root.id });
      this.tree.adopt(snapshot.tree.root);
      this.refreshing = false;
      this.route();
    } catch (failure) {
      if (turn !== this.refreshTurn) return;
      this.refreshing = false;
      problem(byId("view"), failure, () => this.refresh());
    }
  }

  async route() {
    if (!this.snapshot || this.refreshing || !this.live.state) return;
    this.stopView();
    const snapshot = this.snapshot;
    byId("search").disabled = this.live.state.indexed !== true;
    showReadAt(byId("read-at"), this.live.state.indexed ? snapshot.tree.readAt : null);
    if (this.live.state.indexed === false) {
      this.missingIndex();
      return;
    }
    this.controller = new AbortController();
    const { signal } = this.controller;
    const wanted = readAddress(snapshot.tree.root.id);
    const focus = this.prepareRoute(signal);
    try {
      if (wanted.task != null) {
        await this.task(snapshot, wanted, signal);
      } else {
        await this.selection(snapshot, wanted, signal, focus);
      }
    } catch (failure) {
      if (!signal.aborted && !this.report(failure)) problem(byId("view"), failure, () => this.route());
    }
  }

  prepareRoute(signal) {
    const focusedTab = byId("tabs").contains(document.activeElement)
      ? document.activeElement.id : null;
    const focusSubject = byId("view").contains(document.activeElement)
      || byId("trail").contains(document.activeElement);
    this.trail.show([]);
    byId("subject").replaceChildren();
    byId("tabs").replaceChildren();
    byId("view").removeAttribute("aria-labelledby");
    byId("view").setAttribute("role", "region");
    delete byId("view").dataset.view;
    loading(byId("view"));
    byId("stage").scrollTop = 0;
    this.navigationFeedback = pendingFeedback(byId("view"), signal);
    return { focusedTab, focusSubject, feedback: this.navigationFeedback };
  }

  missingIndex() {
    this.tree.show(null);
    this.members.clear();
    this.trail.show([]);
    byId("subject").replaceChildren(el("h1", { text: "No index yet" }));
    byId("tabs").replaceChildren();
    const host = byId("view");
    host.removeAttribute("aria-labelledby");
    host.setAttribute("role", "region");
    delete host.dataset.view;
    host.replaceChildren(el("p", {
      class: "note",
      text: "Run kscope scan in this workspace to build the index. This page updates when the scan finishes.",
    }));
  }

  async task(snapshot, wanted, signal) {
    this.tree.show(null);
    this.members.clear();
    remember(wanted);
    signal.throwIfAborted();
    const key = await snapshot.request("key");
    signal.throwIfAborted();
    const tools = { chips: el("div"), keyHost: el("div", { class: "key-host" }) };
    const context = this.context(snapshot, wanted, { selection: null, tools, key, signal });
    drawKey(tools.keyHost, context.key, signal);
    this.draw(drawTasks, context);
  }

  async selection(snapshot, wanted, signal, { focusedTab, focusSubject, feedback }) {
    const { selection, address } = await resolveSelection(snapshot, wanted, signal);
    signal.throwIfAborted();
    const key = await snapshot.request("key");
    signal.throwIfAborted();
    const follow = feedback.active();
    const tabs = selection.tabs ?? [];
    const shown = tabs.find((tab) => tab.id === address.tab) ?? tabs[0];
    const canonical = { node: selection.node, symbol: address.symbol, tab: shown?.id, view: address.view };
    remember(canonical, selection.trail);
    this.tree.show(selection.node, address.symbol);
    this.members.show(selection, address.symbol, follow);
    this.trail.show(selection.trail);
    drawSubject(byId("subject"), selection.subject);
    if (follow && focusSubject) byId("subject").querySelector("h1").focus({ preventScroll: true });
    if (!shown) {
      byId("view").replaceChildren();
      if (selection.finding) byId("view").append(el("p", { class: "note", nameText: selection.finding }));
      return;
    }
    const tools = drawTabs(byId("tabs"), tabs, shown.id, (tab) => navigate({ ...canonical, tab, view: null }));
    if (follow && focusedTab) document.getElementById(focusedTab)?.focus({ preventScroll: true });
    const context = this.context(snapshot, canonical, { selection, tools, key, signal });
    drawKey(tools.keyHost, context.key, signal);
    this.draw(views[shown.id], context);
  }

  context(snapshot, address, { selection, tools, key, signal }) {
    return {
      node: address.node ?? null, symbol: address.symbol ?? null, tab: address.tab, selection,
      query: address.task, signal, chips: tools.chips, keyHost: tools.keyHost,
      get view() { return address.view ?? null; },
      setView: (value) => {
        if (signal.aborted) return;
        address.view = value;
        remember(address, selection?.trail);
      },
      key: pictureKey(key, address.task != null ? "tasks" : address.tab),
      request: async (route, params = {}) => {
        signal.throwIfAborted();
        const answer = await snapshot.request(route, params);
        signal.throwIfAborted();
        return answer;
      },
      select: (node, symbol = null) => { if (!signal.aborted) this.select(node, symbol); },
      report: (failure) => signal.aborted || this.report(failure),
    };
  }

  async draw(draw, context) {
    const host = byId("view");
    host.replaceChildren();
    host.dataset.view = context.query != null ? "tasks" : context.tab;
    host.setAttribute("role", context.query != null ? "region" : "tabpanel");
    if (context.query == null) host.setAttribute("aria-labelledby", `tab-${context.tab}`);
    else host.removeAttribute("aria-labelledby");
    const body = el("div", { class: "view-body" });
    host.append(body);
    try {
      const cleanup = await draw(body, context);
      if (context.signal.aborted) cleanup?.();
      else this.cleanup = cleanup;
    } catch (failure) {
      if (context.signal.aborted || this.report(failure)) return;
      problem(body, failure, () => this.route());
    }
  }

  report(failure) {
    if (failure instanceof SnapshotChanged) {
      this.refresh();
      return true;
    }
    return false;
  }

  close() {
    ++this.refreshTurn;
    this.stopView();
    this.search.close();
    this.live.close();
    this.trail.close();
  }
}

new Explorer();
