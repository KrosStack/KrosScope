import { channelHeight, placeDots, plan, planFrame, pointsOf, routingWidth, TRACK } from "./inside-route.js";
import { portWidth } from "./inside-ports.js";

const BOX_W = 200;
const MIN_BOX_W = 160;
const GAP_X = 56;
const MARGIN = 24;
const PAD = 12;

export function layoutPicture(answer, room, measure) {
  if (!answer.boxes?.length) return { units: [], places: new Map(), arrows: [], width: room, height: 0 };
  const sizing = measureColumns(room, measure, answer.arrows ?? []);
  const { units, frames, unitOf } = buildUnits(answer, sizing);
  const bands = wrapUnits(units, sizing.columns);
  seatUnits(answer.arrows ?? [], { units, unitOf, bands, columns: sizing.columns });
  const places = placeBoxes(units, sizing);
  // Reserve every supplied set, so showing tests or shortcuts changes no box or existing track.
  const arrows = (answer.arrows ?? []).map((source, index) => ({
    id: String(index), source, from: places.get(source.from), to: places.get(source.to),
  }));
  const tracks = planArrows(arrows, { units, bands, ...sizing });
  const { channelTops, height } = placeBands(bands, tracks);
  for (const arrow of arrows) arrow.points = pointsOf(arrow, (channel) => channelTops.get(channel));
  placeDots(arrows, [...places.values()]);
  fitFrames(frames);
  return { units: frames, places, arrows, width: routingWidth(arrows, sizing.width), height };
}

function measureColumns(room, measure, arrows) {
  const minimum = Math.max(MIN_BOX_W, portWidth(arrows));
  const width = Math.max(room, minimum + 2 * (MARGIN + PAD));
  const columns = Math.max(1, Math.floor((width - 2 * (MARGIN + PAD) + GAP_X) / (minimum + GAP_X)));
  const bw = Math.min(Math.max(BOX_W, minimum), (width - 2 * (MARGIN + PAD) - (columns - 1) * GAP_X) / columns);
  return { width, columns, bw, boxHeight: measure(bw), step: bw + GAP_X };
}

function buildUnits(answer, { columns, bw, boxHeight }) {
  const boxes = answer.boxes ?? [];
  const byNode = new Map(boxes.map((box) => [box.node, box]));
  const parts = new Map((answer.parts ?? []).map((part) => [part.part, part]));
  const units = [];
  const frames = [];
  const unitOf = new Map();
  for (const box of boxes) {
    if (unitOf.has(box.node)) continue;
    const part = box.part == null ? null : parts.get(box.part);
    const members = part ? part.members.map((node) => byNode.get(node)) : [box];
    const frame = part ? { framed: true, rows: [] } : null;
    if (frame) frames.push(frame);
    for (let start = 0; start < members.length; start += columns) {
      const row = members.slice(start, start + columns);
      const unit = {
        members: row, top: box.layer, framed: part != null, span: row.length,
        col: 0, x: 0, y: 0, band: 0, places: [],
        w: row.length * bw + (row.length - 1) * GAP_X + (part ? 2 * PAD : 0), h: boxHeight,
      };
      units.push(unit);
      frame?.rows.push(unit);
      for (const member of row) unitOf.set(member.node, unit);
    }
  }
  return { units, frames, unitOf };
}

function wrapUnits(units, columns) {
  const bands = [];
  let current = null;
  let used = 0;
  for (const unit of units) {
    if (!current || current.top !== unit.top || used + unit.span > columns || unit.framed || current.units[0].framed) {
      current = { top: unit.top, units: [] };
      bands.push(current);
      used = 0;
    }
    unit.band = bands.length - 1;
    current.units.push(unit);
    used += unit.span;
  }
  return bands;
}

function seatUnits(arrows, { units, unitOf, bands, columns }) {
  const near = new Map(units.map((unit) => [unit, new Set()]));
  for (const arrow of arrows) {
    if (arrow.set === "test") continue;
    const from = unitOf.get(arrow.from);
    const to = unitOf.get(arrow.to);
    if (from !== to) { near.get(from).add(to); near.get(to).add(from); }
  }
  const placed = new Set();
  const seat = (band) => {
    const total = band.units.reduce((sum, unit) => sum + unit.span, 0);
    const spare = (columns - total) / 2;
    let next = 0;
    for (const unit of band.units) {
      const neighbours = [...near.get(unit)].filter((other) => other.band !== unit.band && placed.has(other));
      const wish = neighbours.length ? neighbours.reduce((sum, other) => sum + other.col + other.span / 2, 0) / neighbours.length - unit.span / 2
        : placed.has(unit) ? unit.col : spare + next;
      unit.col = Math.max(next, Math.round(wish));
      next = unit.col + unit.span;
    }
    let limit = columns;
    for (const unit of [...band.units].reverse()) { unit.col = Math.min(unit.col, limit - unit.span); limit = unit.col; }
    for (const unit of band.units) placed.add(unit);
  };
  for (const order of [bands, [...bands].reverse(), bands]) for (const band of order) seat(band);
}

function placeBoxes(units, { width, step, bw, boxHeight }) {
  const first = Math.min(...units.map((unit) => unit.col));
  const last = Math.max(...units.map((unit) => unit.col + unit.span));
  const left = (width - ((last - first) * step - GAP_X)) / 2 - first * step;
  const places = new Map();
  for (const unit of units) {
    unit.x = left + unit.col * step - (unit.framed ? PAD : 0);
    unit.members.forEach((box, index) => {
      const place = { box, unit, name: box.label, band: unit.band, w: bw, h: boxHeight, y: 0, x: left + (unit.col + index) * step };
      unit.places.push(place);
      places.set(box.node, place);
    });
  }
  return places;
}

function planArrows(arrows, { units, bands, width, boxHeight }) {
  const inFrame = (arrow) => arrow.from.unit.framed && arrow.from.unit === arrow.to.unit;
  const inner = arrows.filter(inFrame);
  const outer = arrows.filter((arrow) => !inFrame(arrow));
  for (const unit of units) {
    if (!unit.framed) continue;
    const tracks = planFrame(unit, inner.filter((arrow) => arrow.from.unit === unit));
    unit.above = tracks.top > 0 ? 14 + tracks.top * TRACK : 0;
    unit.below = tracks.bottom > 0 ? 14 + tracks.bottom * TRACK : 0;
    unit.h = PAD + unit.above + boxHeight + unit.below + PAD;
  }
  return plan(outer, bands, width, inner);
}

function placeBands(bands, tracks) {
  const channelTops = new Map();
  let y = 8;
  channelTops.set(-1, y);
  y += channelHeight(tracks.get(-1) ?? 0, false);
  bands.forEach((band, index) => {
    const height = Math.max(...band.units.map((unit) => unit.h));
    for (const unit of band.units) {
      unit.y = y;
      for (const place of unit.places) place.y = y + (unit.framed ? PAD + unit.above : 0);
    }
    y += height;
    channelTops.set(index, y);
    y += channelHeight(tracks.get(index) ?? 0, index < bands.length - 1);
  });
  return { channelTops, height: y + 10 };
}

function fitFrames(frames) {
  for (const frame of frames) {
    frame.x = Math.min(...frame.rows.map((row) => row.x));
    frame.y = frame.rows[0].y;
    frame.w = Math.max(...frame.rows.map((row) => row.x + row.w)) - frame.x;
    const lastRow = frame.rows[frame.rows.length - 1];
    frame.h = lastRow.y + lastRow.h - frame.y;
  }
}
