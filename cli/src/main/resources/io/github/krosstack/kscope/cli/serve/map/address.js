export function queryString(params) {
  return Object.entries(params).filter(([, value]) => value != null)
    .map(([name, value]) => `${encodeURIComponent(name)}=${encodeURIComponent(value)}`).join("&");
}

export function readAddress(root) {
  const query = new URLSearchParams(location.hash.slice(1));
  if (query.has("task")) return { task: query.get("task"), view: query.get("view") };
  return { node: query.get("node") || root, symbol: query.get("symbol") || null,
    tab: query.get("tab"), view: query.get("view") };
}

export function fragment(address) {
  const params = address.task != null ? { task: address.task, view: address.view }
    : { node: address.node, symbol: address.symbol, tab: address.tab, view: address.view };
  return `#${queryString(params)}`;
}

export function remember(address, trail = []) {
  history.replaceState({ address: fragment(address), trail }, "", fragment(address));
}

function lastTrail(address) {
  return history.state?.address === fragment(address) ? history.state.trail ?? [] : [];
}

export function navigate(address) {
  const hash = fragment(address);
  if (location.hash === hash) window.dispatchEvent(new HashChangeEvent("hashchange"));
  else location.hash = hash;
}

// Existence is checked by selection, including each symbol; the tree alone is not evidence.
export async function resolveSelection(snapshot, address, signal) {
  const request = async (target) => {
    signal.throwIfAborted();
    const params = { node: target.node };
    if (target.symbol) params.symbol = target.symbol;
    const selection = await snapshot.request("select", params);
    signal.throwIfAborted();
    return { selection, address: target };
  };
  try {
    return await request(address);
  } catch (failure) {
    signal.throwIfAborted();
    if (failure.status !== 404) throw failure;
  }
  const trail = lastTrail(address);
  for (let index = trail.length - 1; index >= 0; index--) {
    const part = trail[index];
    if (part.node === address.node && (part.symbol ?? null) === address.symbol) continue;
    try {
      return await request({ ...address, node: part.node, symbol: part.symbol ?? null });
    } catch (failure) {
      signal.throwIfAborted();
      if (failure.status !== 404) throw failure;
    }
  }
  return request({ ...address, node: snapshot.tree.root.id, symbol: null });
}
