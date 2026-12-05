import { channelHeight, CHANNEL_PAD, plan, pointsOf, routingWidth, TRACK } from "./inside-route.js";
import { portWidth } from "./inside-ports.js";

const BOX_W = 184;
const BOX_H = 64;
const GAP_X = 44;
const MARGIN = 24;
const LANE_PAD = 12;

export function layoutPicture(answer, room, buttons, labels, words) {
  const sizing = measureColumns(room, labels, answer.arrows ?? []);
  const { lanes, bands, places } = buildBands(answer, sizing, buttons, labels);
  const arrows = (answer.arrows ?? []).map((source, id) => ({ id, source, from: places.get(source.from), to: places.get(source.to) }));
  positionBoxes(bands, arrows, sizing, places);
  const { tracks, wordSizing } = planArrows(arrows, bands, sizing, words);
  const { channelTops, height } = placeLanes({ lanes, bands, tracks, ...sizing, ...wordSizing });
  for (const arrow of arrows) arrow.points = pointsOf(arrow, (index) => channelTops.get(index));
  return { width: routingWidth(arrows, sizing.width), height, lanes, places, arrows, labelWidth: sizing.labelWidth };
}

function measureColumns(room, labels, arrows) {
  const bw = Math.max(BOX_W, portWidth(arrows));
  const width = Math.max(room, bw + 2 * MARGIN);
  const margin = MARGIN;
  for (const label of labels) label.style.width = "max-content";
  const labelWidth = Math.max(1, Math.min(Math.max(0, ...labels.map((label) => label.offsetWidth)), width / 3 - 24));
  const beside = width >= labelWidth + 24 + bw + 2 * margin;
  const labelSpace = beside ? labelWidth + 24 : 0;
  const available = width - labelSpace - 2 * margin;
  const columns = Math.max(1, Math.floor((available + GAP_X) / (bw + GAP_X)));
  return { width, margin, labelWidth, beside, labelSpace, available, columns, bw };
}

function buildBands(answer, { bw, labelWidth, columns }, buttons, labels) {
  const lanes = (answer.bands ?? []).map((band, index) => ({ index, rows: [], bands: [] }));
  for (const box of answer.boxes ?? []) {
    const rows = lanes[box.band].rows;
    const row = box.row ?? 0;
    (rows[row] ??= []).push(box);
    buttons.get(box.key).style.width = `${bw}px`;
  }
  const bands = [];
  const places = new Map();
  for (const lane of lanes) {
    labels[lane.index].style.width = `${labelWidth}px`;
    lane.labelHeight = labels[lane.index].offsetHeight;
    for (const row of lane.rows) {
      if (!row) continue;
      for (let start = 0; start < row.length; start += columns) {
        measureBand(lane, row.slice(start, start + columns), buttons, { bands, places, bw });
      }
    }
  }
  return { lanes, bands, places };
}

function measureBand(lane, row, buttons, { bands, places, bw }) {
  const band = { lane, units: [], h: BOX_H, index: bands.length };
  for (const box of row) {
    const unit = { x: 0, w: bw, places: [] };
    const place = {
      box, unit, name: box.name, band: band.index, col: 0, x: 0, y: 0, w: bw,
      h: Math.max(BOX_H, buttons.get(box.key).offsetHeight),
    };
    unit.places.push(place);
    band.units.push(unit);
    band.h = Math.max(band.h, place.h);
    places.set(box.key, place);
  }
  let tabHeight = 0;
  for (const unit of band.units) for (const place of unit.places) {
    place.h = band.h;
    const button = buttons.get(place.box.key);
    button.style.height = `${place.h}px`;
    tabHeight = Math.max(tabHeight, Math.max(0, (button.querySelector(".flow-tabs")?.offsetHeight ?? 0) - 1));
  }
  band.h += tabHeight;
  lane.bands.push(band);
  bands.push(band);
}

function positionBoxes(bands, arrows, { columns, bw, labelSpace, margin, available }, places) {
  seat(bands, arrows, columns);
  const step = bw + GAP_X;
  const occupied = [...places.values()];
  const first = occupied.length ? Math.min(...occupied.map((place) => place.col)) : 0;
  const last = occupied.length ? Math.max(...occupied.map((place) => place.col + 1)) : 1;
  const gridWidth = (last - first) * step - GAP_X;
  const left = labelSpace + margin + (available - gridWidth) / 2 - first * step;
  for (const place of places.values()) {
    place.x = left + place.col * step;
    place.unit.x = place.x;
  }
}

function planArrows(arrows, bands, sizing, words) {
  const straight = [];
  const routed = [];
  const taken = new Set();
  for (const arrow of arrows) {
    const pair = `${arrow.source.from}\n${arrow.source.to}`;
    const reverse = `${arrow.source.to}\n${arrow.source.from}`;
    if (!words.has(arrow.id) && arrow.from.band === arrow.to.band && Math.abs(arrow.from.col - arrow.to.col) === 1 && !taken.has(pair)) {
      taken.add(pair);
      taken.add(reverse);
      arrow.frame = { kind: "straight", right: arrow.to.col > arrow.from.col };
      straight.push(arrow);
    } else routed.push(arrow);
  }
  let wordSizing;
  const tracks = plan(routed, bands, sizing.width, straight, () => {
    wordSizing = measureWords(arrows, words, sizing);
  });
  for (const arrow of routed) {
    if (arrow.t1 != null) arrow.t1 *= wordSizing.stride;
    if (arrow.t2 != null) arrow.t2 *= wordSizing.stride;
  }
  return { tracks, wordSizing };
}

function measureWords(arrows, words, { width, margin, available }) {
  let wordHeight = 0;
  for (const arrow of arrows) {
    const label = words.get(arrow.id);
    if (!label) continue;
    const span = arrow.lane == null ? Math.abs(arrow.x1 - arrow.x2)
      : Math.max(Math.abs(arrow.x1 - arrow.lane), Math.abs(arrow.x2 - arrow.lane));
    label.style.width = `${Math.max(1, Math.min(160, width - 2 * margin, span >= 32 ? span - 8 : available))}px`;
    arrow.labelWidth = label.offsetWidth;
    arrow.labelHeight = label.offsetHeight;
    wordHeight = Math.max(wordHeight, arrow.labelHeight);
  }
  const stride = Math.max(1, Math.ceil((wordHeight + 8) / TRACK));
  return { wordHeight, stride };
}

function placeLanes({ lanes, bands, tracks, stride, wordHeight, beside }) {
  const channelTops = new Map();
  const labelPad = Math.max(0, wordHeight / 2 + 4 - CHANNEL_PAD);
  const channel = (index, real) => channelHeight((tracks.get(index) ?? 0) * stride, real) + wordHeight + 2 * labelPad;
  let y = LANE_PAD + channel(-1, false);
  channelTops.set(-1, LANE_PAD + labelPad);
  for (const lane of lanes) {
    lane.top = y - LANE_PAD;
    if (!beside) y += lane.labelHeight + LANE_PAD;
    for (const band of lane.bands) {
      band.top = y;
      for (const unit of band.units) for (const place of unit.places) place.y = y;
      y += band.h;
      band.bottom = y;
      channelTops.set(band.index, y + labelPad);
      y += channel(band.index, band.index < bands.length - 1);
    }
    const bottom = lane.bands[lane.bands.length - 1]?.bottom ?? y;
    lane.bottom = Math.max(bottom + LANE_PAD, lane.top + lane.labelHeight + 2 * LANE_PAD);
    y = Math.max(y, lane.bottom + LANE_PAD);
  }
  return { channelTops, height: y + LANE_PAD };
}

function seat(bands, arrows, columns) {
  const neighbours = new Map();
  for (const band of bands) for (const unit of band.units) neighbours.set(unit.places[0], []);
  for (const arrow of arrows) {
    neighbours.get(arrow.from).push(arrow.to);
    neighbours.get(arrow.to).push(arrow.from);
  }
  const placed = new Set();
  for (const order of [bands, [...bands].reverse(), bands]) {
    for (const band of order) {
      let next = 0;
      for (const [index, unit] of band.units.entries()) {
        const place = unit.places[0];
        let sum = 0;
        let count = 0;
        for (const other of neighbours.get(place)) {
          if (other.band !== place.band && placed.has(other)) { sum += other.col; count++; }
        }
        const wish = count ? sum / count : placed.has(place) ? place.col
          : (columns - band.units.length) / 2 + index;
        place.col = Math.max(next, Math.round(wish));
        next = place.col + 1;
      }
      let limit = columns;
      for (const unit of [...band.units].reverse()) {
        const place = unit.places[0];
        place.col = Math.min(place.col, limit - 1);
        limit = place.col;
        placed.add(place);
      }
    }
  }
}
