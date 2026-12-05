import { setTitle } from "./dom.js";

const RECONNECT_MILLIS = 2000;

export function showReadAt(host, readAt) {
  if (!readAt) {
    host.replaceChildren();
    host.removeAttribute("datetime");
    host.removeAttribute("title");
    return;
  }
  const instant = new Date(readAt);
  const time = new Intl.DateTimeFormat(undefined, { hour: "2-digit", minute: "2-digit", hourCycle: "h23" });
  host.textContent = `Index read ${time.format(instant)}`;
  host.title = new Intl.DateTimeFormat(undefined, { dateStyle: "full", timeStyle: "long" }).format(instant);
  const offset = -instant.getTimezoneOffset();
  const hours = String(Math.floor(Math.abs(offset) / 60)).padStart(2, "0");
  const minutes = String(Math.abs(offset) % 60).padStart(2, "0");
  const local = new Date(instant.getTime() + offset * 60000).toISOString().slice(0, -1);
  host.dateTime = `${local}${offset < 0 ? "-" : "+"}${hours}:${minutes}`;
}

export class Live {
  constructor(host, onVersion) {
    this.host = host;
    this.onVersion = onVersion;
    this.version = null;
    this.connect();
  }

  connect() {
    this.close();
    this.stopped = false;
    this.host.textContent = "Connecting";
    const source = new EventSource("api/events");
    this.source = source;
    source.addEventListener("state", (event) => {
      if (this.stopped || this.source !== source) return;
      let state;
      try {
        state = JSON.parse(event.data);
      } catch {
        this.host.textContent = "The server sent an unreadable update.";
        return;
      }
      this.state = state;
      this.gone = false;
      this.show();
      if (state.version !== this.version) {
        this.version = state.version;
        this.onVersion(state);
      }
    });
    source.addEventListener("error", () => {
      if (this.stopped || this.source !== source) return;
      this.gone = true;
      this.show();
      if (source.readyState === EventSource.CLOSED) {
        clearTimeout(this.timer);
        this.timer = setTimeout(() => this.connect(), RECONNECT_MILLIS);
      }
    });
    source.addEventListener("open", () => {
      if (!this.stopped && this.source === source) {
        this.gone = false;
        this.show();
      }
    });
  }

  show() {
    const state = this.state;
    this.host.textContent = this.gone ? "The server stopped. Start kscope serve --map again and this page reconnects."
      : state?.scanning ? "Scanning"
      : state?.indexed === false ? "No index yet"
      : state?.watching ? (state.watch ?? "").includes("behind") ? "Changes are settling" : "Watching for changes"
        : "Live: shows each scan";
    setTitle(this.host, this.state?.watch);
    this.host.dataset.state = this.gone ? "gone" : this.state?.scanning ? "scanning" : "live";
    this.host.dataset.indexed = String(this.state?.indexed ?? false);
    this.host.dataset.watching = String(this.state?.watching ?? false);
    this.host.setAttribute("aria-busy", String(this.state?.scanning ?? false));
  }

  close() {
    this.stopped = true;
    clearTimeout(this.timer);
    this.source?.close();
  }
}
