import { queryString } from "./address.js";

const TIMEOUT_MILLIS = 65000;

class RequestFailure extends Error {
  constructor(message, status, version) {
    super(message);
    this.status = status;
    this.version = version;
  }
}

export class SnapshotChanged extends Error {}

async function getJson(route, params) {
  const query = queryString(params);
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), TIMEOUT_MILLIS);
  try {
    const response = await fetch(`api/${route}?${query}`, {
      cache: "no-store", signal: controller.signal,
    });
    const version = response.headers.get("X-Map-Version");
    const text = await response.text();
    let body;
    try {
      body = JSON.parse(text);
    } catch {
      throw new RequestFailure(response.ok ? "The server gave an answer that could not be read." : text,
        response.status, version);
    }
    if (!response.ok) throw new RequestFailure(body.error ?? response.statusText, response.status, version);
    return { body, version };
  } finally {
    clearTimeout(timeout);
  }
}

// Each instance owns exactly one server snapshot, including in-flight requests.
export class Snapshot {
  constructor(tree, version) {
    this.tree = tree;
    this.version = version;
    this.cache = new Map();
  }

  static async read() {
    const { body, version } = await getJson("tree", {});
    return new Snapshot(body, version);
  }

  request(route, params = {}) {
    const key = `${route}?${queryString(params)}`;
    if (!this.cache.has(key)) {
      const pending = getJson(route, params).then(({ body, version }) => {
        if (version !== this.version) throw new SnapshotChanged();
        return body;
      }).catch((failure) => {
        this.cache.delete(key);
        if (failure.version && failure.version !== this.version) throw new SnapshotChanged();
        throw failure;
      });
      this.cache.set(key, pending);
    }
    return this.cache.get(key);
  }
}
