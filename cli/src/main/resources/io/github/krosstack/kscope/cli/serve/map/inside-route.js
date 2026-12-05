// Routes for the arrows of Inside. No DOM here, so the rules can be checked without a browser.
//
// Boxes sit in rows. An arrow leaves its box through the edge that faces its way, runs between two rows on a track of
// its own, changes rows in a free lane beside the boxes, and enters the other box through the facing edge. It never
// crosses a box, and two arrows never share a piece of line.

import { EDGE_PAD, placePorts } from "./inside-ports.js";

export const TRACK = 16;
export const CHANNEL_PAD = 20; // between a row of boxes and the first track: room for an arrowhead
const LANE_GAP = 16;
const CLEAR = 10; // between a lane and a box
const DOT_CLEAR = 20;

const centre = (place) => place.x + place.w / 2;

// A box that sits in a frame with others, all in one row: an arrow to its neighbour is a short straight line, an
// arrow further along the row a bracket above the row (to the right) or below it (to the left).
// Sets arrow.frame and returns how many tracks the frame needs above and below its boxes.
export function planFrame(unit, arrows) {
  const index = new Map(unit.places.map((place, i) => [place, i]));
  const brackets = { top: [], bottom: [] };
  for (const arrow of arrows) {
    const a = index.get(arrow.from);
    const b = index.get(arrow.to);
    if (Math.abs(a - b) === 1) { arrow.frame = { kind: "straight", right: b > a }; continue; }
    const side = b > a ? "top" : "bottom";
    arrow.frame = { kind: side, track: 0, span: Math.abs(a - b) };
    arrow.tailEdge = side;
    arrow.headEdge = side;
    brackets[side].push(arrow);
  }
  const count = {};
  for (const side of ["top", "bottom"]) {
    // Short brackets sit nearest the boxes, so that a long one goes around them.
    const list = brackets[side].sort((p, q) => p.frame.span - q.frame.span);
    const placed = [];
    for (const arrow of list) {
      const [lo, hi] = [index.get(arrow.from), index.get(arrow.to)].sort((p, q) => p - q);
      let track = 0;
      for (const other of placed) if (other.lo < hi && lo < other.hi) track = Math.max(track, other.track + 1);
      arrow.frame.track = track;
      placed.push({ lo, hi, track });
    }
    count[side] = placed.reduce((most, entry) => Math.max(most, entry.track + 1), 0);
  }
  return count;
}

// Everything that does not need the height of a row: which channels an arrow uses, its lane, the points where it
// leaves and enters its boxes, and its track in each channel. A place is { x, w, band }; a band is
// { units: [{ x, w, places }] }.
// Returns the number of tracks of every channel; channel i lies below band i, channel -1 above the first band.
export function plan(arrows, bands, width, inner = [], measureLabels = null) {
  for (const arrow of arrows) {
    const tail = arrow.from.band;
    const head = arrow.to.band;
    if (head > tail) Object.assign(arrow, { way: "down", c1: tail, c2: head - 1, tailEdge: "bottom", headEdge: "top" });
    else if (head < tail) Object.assign(arrow, { way: "up", c1: tail - 1, c2: head, tailEdge: "top", headEdge: "bottom" });
    else if (tail > 0) Object.assign(arrow, { way: "side", c1: tail - 1, c2: tail - 1, tailEdge: "top", headEdge: "top" });
    else Object.assign(arrow, { way: "side", c1: tail, c2: tail, tailEdge: "bottom", headEdge: "bottom" });
    arrow.lane = null;
  }
  placeLanes(arrows.filter((arrow) => arrow.c1 !== arrow.c2), bands, width);
  // The brackets inside a frame share the edges of their boxes with the arrows that leave the frame.
  placePorts([...arrows, ...inner]);
  measureLabels?.();
  return tracksOf(arrows, routingWidth(arrows, width));
}

// A lane is a vertical run past the rows between the first and the last channel of an arrow.
function placeLanes(arrows, bands, width) {
  const lanes = [];
  // Long arrows first: they have the fewest places to go.
  const ordered = [...arrows].sort((p, q) => Math.abs(q.c1 - q.c2) - Math.abs(p.c1 - p.c2) || (p.id < q.id ? -1 : 1));
  for (const arrow of ordered) {
    const lo = Math.min(arrow.c1, arrow.c2);
    const hi = Math.max(arrow.c1, arrow.c2);
    const free = freeLanes(blockedLanes(arrow, bands), width);
    const wanted = (centre(arrow.from) + centre(arrow.to)) / 2;
    const best = nearestLane(free, wanted, lanes, lo, hi);
    arrow.lane = Math.round(best ? best.x : overflowLane(lanes, width, lo, hi));
    lanes.push({ x: arrow.lane, lo, hi });
  }
}

function blockedLanes(arrow, bands) {
  const blocked = [];
  for (let band = Math.min(arrow.c1, arrow.c2) + 1; band <= Math.max(arrow.c1, arrow.c2); band++) for (const unit of bands[band].units) blocked.push([unit.x - CLEAR, unit.x + unit.w + CLEAR]);
  // In the rows where the arrow starts and ends, a lane under another box would look as if it came out of that box.
  // Under its own box it is welcome: the arrow then leaves or arrives straight.
  for (const band of [Math.min(arrow.c1, arrow.c2), Math.max(arrow.c1, arrow.c2) + 1]) {
    for (const unit of bands[band]?.units ?? []) {
      for (const place of unit.places) {
        if (place === arrow.from || place === arrow.to) {
          blocked.push([place.x - CLEAR, place.x + EDGE_PAD], [place.x + place.w - EDGE_PAD, place.x + place.w + CLEAR]);
        } else {
          blocked.push([place.x - CLEAR, place.x + place.w + CLEAR]);
        }
      }
    }
  }
  blocked.sort((p, q) => p[0] - q[0]);
  return blocked;
}

function freeLanes(blocked, width) {
  const free = [];
  let cursor = 6;
  for (const [from, to] of blocked) {
    if (from - cursor >= 4) free.push([cursor, from]);
    cursor = Math.max(cursor, to);
  }
  if (width - 6 - cursor >= 4) free.push([cursor, width - 6]);
  return free;
}

function nearestLane(free, wanted, lanes, lo, hi) {
  let best = null;
  const apart = LANE_GAP;
  const taken = (x) => lanes.some((lane) => lane.lo <= hi && lo <= lane.hi && Math.abs(lane.x - x) < apart);
  for (const [from, to] of free) {
    const start = Math.min(to - 2, Math.max(from + 2, wanted));
    for (let step = 0; step * apart <= to - from; step++) {
      for (const x of step === 0 ? [start] : [start + step * apart, start - step * apart]) {
        if (x < from + 2 || x > to - 2 || taken(x)) continue;
        const cost = Math.abs(x - wanted);
        if (!best || cost < best.cost) best = { x, cost };
      }
      if (best && best.cost <= (step + 1) * apart) break;
    }
  }
  return best;
}

function overflowLane(lanes, width, lo, hi) {
  return lanes.filter((lane) => lane.lo <= hi && lo <= lane.hi)
    .reduce((right, lane) => Math.max(right, lane.x + LANE_GAP), width + CLEAR);
}

export function routingWidth(arrows, width) {
  return arrows.reduce((right, arrow) => Math.max(right, (arrow.lane ?? 0) + CLEAR), width);
}

// The horizontal pieces of every channel on tracks, ordered so that two arrows cross only when they must.
function tracksOf(arrows, width) {
  const channels = new Map();
  const piece = (channel, arrow, part, from, to) => {
    if (!channels.has(channel)) channels.set(channel, []);
    // An arrow that goes down comes into the channel from above; one that goes up, and one that turns back to its own
    // row, from below. A piece of the far channel of a long arrow comes in from its lane, on the side it travels from.
    const fromAbove = arrow.way === "down" || (arrow.way === "side" && arrow.tailEdge === "bottom");
    const labelWidth = arrow.labelWidth ?? 0;
    const middle = (from + to) / 2;
    const left = Math.max(2, Math.min(width - labelWidth - 2, middle - labelWidth / 2));
    channels.get(channel).push({
      arrow, part, from, to, fromAbove,
      lo: Math.min(from, to, labelWidth ? left : middle),
      hi: Math.max(from, to, labelWidth ? left + labelWidth : middle),
    });
  };
  for (const arrow of arrows) {
    if (arrow.frame) continue;
    if (arrow.lane == null) piece(arrow.c1, arrow, 1, arrow.x1, arrow.x2);
    else {
      piece(arrow.c1, arrow, 1, arrow.x1, arrow.lane);
      piece(arrow.c2, arrow, 2, arrow.lane, arrow.x2);
    }
  }
  const counts = new Map();
  for (const [channel, pieces] of channels) {
    counts.set(channel, assignTracks(pieces));
  }
  return counts;
}

function orderPieces(pieces) {
  const rightward = (p) => p.to >= p.from;
  const above = pieces.filter((p) => p.fromAbove);
  const below = pieces.filter((p) => !p.fromAbove);
  // From above: of two pieces that run to the right, the one that starts further right lies higher; mirrored for
  // the left, and mirrored again for pieces that come from below.
  const order = [
    ...above.filter(rightward).sort((p, q) => q.from - p.from),
    ...above.filter((p) => !rightward(p)).sort((p, q) => p.from - q.from),
    ...below.filter((p) => !rightward(p)).sort((p, q) => q.from - p.from),
    ...below.filter(rightward).sort((p, q) => p.from - q.from),
  ];
  return order;
}

function assignTracks(pieces) {
  const order = orderPieces(pieces);
  const placed = [];
  let most = 0;
  for (const p of order) {
    if (p.hi - p.lo < 1) { p.track = null; continue; }
    let track = 0;
    for (const other of placed) if (other.lo - 8 < p.hi && p.lo - 8 < other.hi) track = Math.max(track, other.track + 1);
    p.track = track;
    placed.push(p);
    most = Math.max(most, track + 1);
  }
  for (const p of pieces) p.arrow[p.part === 1 ? "t1" : "t2"] = p.track;
  return most;
}

export const channelHeight = (tracks, real) => (tracks > 0 ? 2 * CHANNEL_PAD + (tracks - 1) * TRACK : real ? 2 * CHANNEL_PAD : 0);

// The points of every arrow, once the rows have their heights. channelTop(i) is the y where channel i begins; a place
// has y and h by now.
export function pointsOf(arrow, channelTop) {
  const { from, to } = arrow;
  const edgeY = (place, edge) => (edge === "top" ? place.y : place.y + place.h);
  if (arrow.frame) return framePoints(arrow);
  const y1 = edgeY(from, arrow.tailEdge);
  const y2 = edgeY(to, arrow.headEdge);
  const trackY = (channel, track) => channelTop(channel) + CHANNEL_PAD + (track ?? 0) * TRACK;
  if (arrow.lane == null) {
    if (arrow.t1 == null) return [[arrow.x1, y1], [arrow.x2, y2]];
    const y = trackY(arrow.c1, arrow.t1);
    return [[arrow.x1, y1], [arrow.x1, y], [arrow.x2, y], [arrow.x2, y2]];
  }
  const ya = trackY(arrow.c1, arrow.t1);
  const yb = trackY(arrow.c2, arrow.t2);
  const points = [[arrow.x1, y1]];
  if (arrow.t1 != null) points.push([arrow.x1, ya], [arrow.lane, ya]);
  if (arrow.t2 != null) points.push([arrow.lane, yb], [arrow.x2, yb]);
  points.push([arrow.x2, y2]);
  return points;
}

function framePoints(arrow) {
  const { from, to, frame } = arrow;
  if (frame.kind === "straight") {
    // The line there sits in the upper third, the line back in the lower third.
    const y = from.y + from.h * (frame.right ? 0.36 : 0.64);
    return frame.right ? [[from.x + from.w, y], [to.x, y]] : [[from.x, y], [to.x + to.w, y]];
  }
  const top = frame.kind === "top";
  const y = top ? from.y - 12 - frame.track * TRACK : from.y + from.h + 12 + frame.track * TRACK;
  const edge = top ? from.y : from.y + from.h;
  return [[arrow.x1, edge], [arrow.x1, y], [arrow.x2, y], [arrow.x2, edge]];
}

const pieces = (arrow) => arrow.points.slice(1).map((point, i) => [arrow.points[i], point]);
const near = ([x, y], [[ax, ay], [bx, by]]) => {
  const dx = bx - ax;
  const dy = by - ay;
  const length = dx * dx + dy * dy;
  const t = length === 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / length));
  return Math.hypot(x - (ax + dx * t), y - (ay + dy * t));
};

function dotCandidates(arrow) {
  const own = pieces(arrow);
  const last = own.length - 1;
  const candidates = [];
  own.forEach(([p, q], i) => {
    const length = Math.hypot(q[0] - p[0], q[1] - p[1]);
    // Keep off the box at the start and off the arrowhead at the end.
    const lead = i === 0 ? 10 : 4;
    const tail = i === last ? 18 : 4;
    if (length < lead + tail + 2) return;
    for (const share of [0.5, 0.35, 0.65, 0.2, 0.8, 0.1, 0.9]) {
      const along = lead + (length - lead - tail) * share;
      candidates.push({ at: [p[0] + ((q[0] - p[0]) * along) / length, p[1] + ((q[1] - p[1]) * along) / length], length, share });
    }
  });
  if (candidates.length === 0) candidates.push({ at: [(own[0][0][0] + own[last][1][0]) / 2, (own[0][0][1] + own[last][1][1]) / 2], length: 0, share: 0.5 });
  return candidates;
}

function dotCost({ at, length, share }, { boxes, dots, arrows, arrow }) {
  let total = Math.abs(share - 0.5) * 20 - Math.min(length, 200) / 10;
  for (const box of boxes) {
    if (at[0] > box.x - 9 && at[0] < box.x + box.w + 9 && at[1] > box.y - 9 && at[1] < box.y + box.h + 9) total += 1000;
  }
  for (const dot of dots) {
    const gap = Math.hypot(dot[0] - at[0], dot[1] - at[1]);
    if (gap < DOT_CLEAR) total += 400 + (DOT_CLEAR - gap) * 10;
  }
  for (const other of arrows) {
    if (other === arrow) continue;
    for (const line of pieces(other)) if (near(at, line) < 9) total += 60;
  }
  return total;
}

// The dot of an arrow: on its longest free piece, clear of the boxes, of the other dots and of the other lines.
export function placeDots(arrows, boxes) {
  const dots = [];
  // Arrows with the least room choose first.
  const lengthOf = (arrow) => pieces(arrow).reduce((sum, [p, q]) => sum + Math.hypot(q[0] - p[0], q[1] - p[1]), 0);
  for (const arrow of [...arrows].sort((p, q) => lengthOf(p) - lengthOf(q))) {
    const candidates = dotCandidates(arrow);
    let best = candidates[0];
    let least = Infinity;
    for (const candidate of candidates) {
      const value = dotCost(candidate, { boxes, dots, arrows, arrow });
      if (value < least) { least = value; best = candidate; }
    }
    arrow.dot = best.at.map(Math.round);
    dots.push(arrow.dot);
  }
}

// What a reader would call a mistake in a drawing: a line through a box, a dot on a box or on another dot, two
// arrows on one piece of line. Used by the check script; returns sentences, none when the drawing is clean.
export function faults(arrows, boxes) {
  const found = [];
  for (const arrow of arrows) {
    for (const [[ax, ay], [bx, by]] of pieces(arrow)) {
      for (const box of boxes) {
        if (box === arrow.from || box === arrow.to) continue;
        const lo = [Math.min(ax, bx), Math.min(ay, by)];
        const hi = [Math.max(ax, bx), Math.max(ay, by)];
        if (lo[0] < box.x + box.w - 1 && hi[0] > box.x + 1 && lo[1] < box.y + box.h - 1 && hi[1] > box.y + 1) found.push(`${arrow.id} runs through the box ${box.name}`);
      }
    }
    for (const box of arrow.dot ? boxes : []) {
      const [x, y] = arrow.dot;
      if (x > box.x - 7 && x < box.x + box.w + 7 && y > box.y - 7 && y < box.y + box.h + 7) found.push(`the dot of ${arrow.id} lies on the box ${box.name}`);
    }
  }
  for (let i = 0; i < arrows.length; i++) {
    for (let j = i + 1; j < arrows.length; j++) {
      const [a, b] = [arrows[i], arrows[j]];
      if (a.dot && b.dot && Math.hypot(a.dot[0] - b.dot[0], a.dot[1] - b.dot[1]) < 16) found.push(`the dots of ${a.id} and ${b.id} touch`);
      for (const [[ax, ay], [bx, by]] of pieces(a)) {
        for (const [[cx, cy], [dx, dy]] of pieces(b)) {
          const flat = (p, q, r, s) => Math.abs(p - q) < 0.5 && Math.abs(r - s) < 0.5 && Math.abs(p - r) < 3;
          const overlap = (p, q, r, s) => Math.min(Math.max(p, q), Math.max(r, s)) - Math.max(Math.min(p, q), Math.min(r, s));
          if (flat(ay, by, cy, dy) && overlap(ax, bx, cx, dx) > 6) found.push(`${a.id} and ${b.id} share a piece of line at y ${ay}, x ${Math.max(Math.min(ax, bx), Math.min(cx, dx))} to ${Math.min(Math.max(ax, bx), Math.max(cx, dx))}`);
          if (flat(ax, bx, cx, dx) && overlap(ay, by, cy, dy) > 6) found.push(`${a.id} and ${b.id} share a piece of line at x ${ax}, y ${Math.max(Math.min(ay, by), Math.min(cy, dy))} to ${Math.min(Math.max(ay, by), Math.max(cy, dy))}`);
        }
      }
    }
  }
  return [...new Set(found)];
}
