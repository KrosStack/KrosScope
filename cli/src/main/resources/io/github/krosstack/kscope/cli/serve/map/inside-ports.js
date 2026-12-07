export const EDGE_PAD = 14;
const PORT_GAP = 16;

const centre = (place) => place.x + place.w / 2;

export function portWidth(arrows) {
  const space = new Map();
  for (const arrow of arrows) {
    for (const node of [arrow.from, arrow.to]) space.set(node, (space.get(node) ?? 0) + PORT_GAP);
  }
  const widths = [...space.values()].sort((a, b) => b - a);
  return 2 * EDGE_PAD + Math.max(0, (widths[0] ?? 0) + (widths[1] ?? 0) - PORT_GAP);
}

export function placePorts(arrows) {
  const edges = collectEdges(arrows);
  for (const round of [0, 1, 2]) {
    for (const { place, top, bottom } of edges.values()) {
      for (const ends of [top, bottom]) distributePorts(place, ends, round);
    }
  }
  separateFacingPorts(edges);
}

function collectEdges(arrows) {
  const edges = new Map();
  const add = (place, edge, arrow, role) => {
    if (!edges.has(place)) edges.set(place, { place, top: [], bottom: [] });
    edges.get(place)[edge].push({ arrow, role });
  };
  for (const arrow of arrows) {
    if (arrow.frame?.kind === "straight") continue;
    add(arrow.from, arrow.tailEdge, arrow, "tail");
    add(arrow.to, arrow.headEdge, arrow, "head");
  }
  return edges;
}

function farOf({ arrow, role }, round) {
  if (arrow.lane != null) return arrow.lane;
  if (role === "tail") return round === 0 ? centre(arrow.to) : arrow.x2;
  return round === 0 ? centre(arrow.from) : arrow.x1;
}

function distributePorts(place, ends, round) {
  if (ends.length === 0) return;
  for (const end of ends) end.far = farOf(end, round);
  ends.sort((p, q) => p.far - q.far || (p.arrow.id < q.arrow.id ? -1 : 1));
  const lo = place.x + EDGE_PAD;
  const hi = place.x + place.w - EDGE_PAD;
  const gap = Math.min(22, (hi - lo) / Math.max(1, ends.length - 1));
  const xs = ends.map((end) => Math.min(hi, Math.max(lo, end.far)));
  for (let i = 1; i < xs.length; i++) xs[i] = Math.max(xs[i], xs[i - 1] + gap);
  if (xs[xs.length - 1] > hi) {
    xs[xs.length - 1] = hi;
    for (let i = xs.length - 2; i >= 0; i--) xs[i] = Math.min(xs[i], xs[i + 1] - gap);
  }
  ends.forEach((end, i) => {
    if (end.role === "tail") end.arrow.x1 = Math.round(xs[i]);
    else end.arrow.x2 = Math.round(xs[i]);
  });
}

function separateFacingPorts(edges) {
  const channels = new Map();
  const add = (channel, place, ends) => {
    if (!channels.has(channel)) channels.set(channel, []);
    const lo = place.x + EDGE_PAD;
    const hi = place.x + place.w - EDGE_PAD;
    channels.get(channel).push(...ends.map((end) => ({ ...end, lo, hi })));
  };
  for (const { place, top, bottom } of edges.values()) {
    add(place.band - 1, place, top);
    add(place.band, place, bottom);
  }
  for (const ends of channels.values()) spreadFacingPorts(ends);
}

function spreadFacingPorts(ends) {
  const xOf = (end) => (end.role === "tail" ? end.arrow.x1 : end.arrow.x2);
  ends.sort((a, b) => xOf(a) - xOf(b));
  const xs = ends.map((end) => Math.max(end.lo, xOf(end)));
  for (let i = 1; i < xs.length; i++) xs[i] = Math.max(xs[i], xs[i - 1] + PORT_GAP);
  for (let i = xs.length - 1; i >= 0; i--) {
    xs[i] = Math.min(xs[i], ends[i].hi, i + 1 < xs.length ? xs[i + 1] - PORT_GAP : Infinity);
  }
  ends.forEach((end, i) => {
    if (end.role === "tail") end.arrow.x1 = Math.round(xs[i]);
    else end.arrow.x2 = Math.round(xs[i]);
  });
}
