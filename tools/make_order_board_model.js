// Builds models/block/order_board.json: the Order Board in 3D (front = north). Regions are UV boxes on the 128px texture
// (tools/make_order_board.ps1). Run: node tools/make_order_board_model.js src/main/resources/assets/capitalism/models/block/order_board.json
const R = {
  CORK: [0, 0, 8, 4], OAK: [8, 0, 12, 4], DARK: [12, 0, 16, 4], SIGN: [0, 4, 12, 6], ROOF: [0, 6, 4, 10],
  LANTERN: [4, 6, 6, 8], CHAIN: [6, 6, 6.5, 8], PAPER: [7, 6, 9, 8], INK: [9, 6, 10, 7],
  RED: [10, 6, 10.5, 6.5], BLUE: [10.5, 6, 11, 6.5], BRASS: [11, 6, 11.5, 6.5],
};
const note = i => [2 * i, 10, 2 * i + 2, 11.75];
const els = [];
const r2 = v => Math.round(v * 1000) / 1000;
// one box; faces: region for every face, overridden per face; skip: faces not drawn
function box(from, to, region, over = {}, skip = [], rotation) {
  const faces = {};
  for (const f of ['north', 'south', 'east', 'west', 'up', 'down']) {
    if (skip.includes(f)) continue;
    faces[f] = { texture: '#board', uv: (over[f] || region).map(r2) };
  }
  const e = { from: from.map(r2), to: to.map(r2), faces };
  if (rotation) e.rotation = rotation;
  els.push(e);
}
// a long box cut into pieces along x (so a texture isn't stretched too far)
function tiledX(from, to, n, region, over = {}, skip = []) {
  const w = (to[0] - from[0]) / n;
  for (let i = 0; i < n; i++) box([from[0] + i * w, from[1], from[2]], [from[0] + (i + 1) * w, to[1], to[2]], region, over, skip);
}
function tiledY(from, to, n, region, over = {}, skip = []) {
  const h = (to[1] - from[1]) / n;
  for (let i = 0; i < n; i++) box([from[0], from[1] + i * h, from[2]], [to[0], from[1] + (i + 1) * h, to[2]], region, over, skip);
}

// the posts with their feet
for (const x of [-16, 28]) {
  tiledY([x, 1, 6.5], [x + 4, 30, 10.5], 4, R.DARK);
  box([x, 0, 5], [x + 4, 1, 12], R.DARK);
}
// the back and the cork (in tiles)
for (let gx = 0; gx < 4; gx++) for (let gy = 0; gy < 2; gy++) {
  const x0 = -12 + gx * 10, y0 = 5 + gy * 11;
  box([x0, y0, 9.5], [x0 + 10, y0 + 11, 10.5], R.OAK, {}, ['north']);
}
for (let gx = 0; gx < 4; gx++) for (let gy = 0; gy < 2; gy++) {
  const x0 = -11 + gx * 9.5, y0 = 7 + gy * 8.5;
  box([x0, y0, 8.5], [x0 + 9.5, y0 + 8.5, 9.5], R.CORK, {}, ['south', 'east', 'west', 'up', 'down']);
}
// the raised frame round the cork
tiledX([-12, 6, 7.5], [28, 7, 9.5], 4, R.DARK);
tiledX([-12, 24, 7.5], [28, 25, 9.5], 4, R.DARK);
box([-12, 7, 7.5], [-11, 24, 9.5], R.DARK);
box([27, 7, 7.5], [28, 24, 9.5], R.DARK);
// the shelf along the bottom, a stack of paper, an ink pot with a quill
tiledX([-12, 5, 4.5], [28, 6, 9.5], 4, R.OAK);
box([18.5, 6, 5], [24, 7.5, 8.5], R.PAPER, { up: note(1) });
box([19, 7.5, 5.25], [24.25, 7.9, 8.25], R.PAPER, { up: note(4) });
box([-9, 6, 5.5], [-7, 8.25, 7.5], R.INK);
box([-8.2, 8.25, 6.2], [-7.8, 12.5, 6.6], R.PAPER, {}, [], { angle: 22.5, axis: 'z', origin: [-8, 8.25, 6.4] });
// the notes, standing off the cork, each with its pin
const notes = [
  [-10, 15.75, 0, 'RED'], [-0.5, 16.25, 1, 'BLUE'], [9, 15.5, 2, 'RED'], [18.5, 16, 3, 'RED'],
  [-10, 8, 4, 'BLUE'], [-0.75, 7.75, 5, 'RED'], [18.75, 8.25, 6, 'BLUE'],
];
for (const [x, y, i, pin] of notes) {
  box([x, y, 8.1], [x + 8, y + 7, 8.5], note(i), { south: note(i) }, ['south']);
  box([x + 3.6, y + 6, 7.6], [x + 4.4, y + 6.8, 8.1], R[pin]);
}
// the Big Order: bigger, gold-edged, a brass pin
box([8.25, 7.5, 7.95], [17.75, 15.5, 8.5], note(7), {}, ['south']);
box([12.6, 14.6, 7.45], [13.4, 15.4, 7.95], R.BRASS);
// the hanging sign, its nails and the chains it hangs from
box([-6, 25.5, 7], [22, 29.5, 8.25], R.OAK, { north: R.SIGN });
box([-5, 27, 6.75], [-4.25, 27.75, 7], R.BRASS);
box([20.25, 27, 6.75], [21, 27.75, 7], R.BRASS);
for (const x of [-3, 18.5]) box([x, 29.5, 7.4], [x + 0.5, 30, 7.9], R.CHAIN);
// the roof: three steps of shingles, its eaves out front and back
tiledX([-16, 30, 2.5], [32, 30.75, 13.5], 6, R.ROOF, { north: [0, 6, 4, 6.3], south: [0, 6, 4, 6.3] });
tiledX([-16, 30.75, 4.5], [32, 31.5, 11.5], 6, R.ROOF, { north: [0, 6, 4, 6.3], south: [0, 6, 4, 6.3] });
tiledX([-16, 31.5, 6.5], [32, 32, 9.5], 6, R.ROOF, { north: [0, 6, 4, 6.3], south: [0, 6, 4, 6.3] });
// two lanterns hanging under the eaves
for (const x of [-14.5, 27.5]) {
  box([x + 1.25, 28, 4.75], [x + 1.75, 30, 5.25], R.CHAIN);
  box([x + 0.5, 27.5, 4], [x + 2.5, 28, 6], R.DARK);
  box([x, 24.5, 3.5], [x + 3, 27.5, 6.5], R.LANTERN, { up: R.DARK, down: R.DARK });
}

const model = {
  textures: { board: 'capitalism:block/order_board', particle: 'capitalism:block/order_board' },
  elements: els,
};
require('fs').writeFileSync(process.argv[2], JSON.stringify(model, null, 1));
console.log(els.length + ' elements');
