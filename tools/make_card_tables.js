// Builds the themed Card Tables' block models (Friendsville.md > The Card Tables; cards/ThemedCardTableBlock), each
// tied to its mat's picture (tools/make_card_mats.ps1, which also draws their tops: card_table_<id>_top.png), and
// their blockstates, item models, loot tables, the axe tag and lang names.
//   node tools/make_card_tables.js
// Models face north (the front: the turtle's head, the bee's face...), the blockstate turns them to FACING.
// The play surface is the same on all of them: a slab at y 12-14 with the picture on top, a 1-pixel rim.
const fs = require('fs');
const path = require('path');
const R = path.join(__dirname, '..', 'src', 'main', 'resources');
const A = path.join(R, 'assets', 'capitalism');

// a texture span [a, b] moved into the 0..16 a face's uv has to stay in
function span(a, b) {
    const len = Math.min(16, b - a);
    let s = a - 16 * Math.floor(a / 16);
    if (s + len > 16) s = 16 - len;
    return [s, s + len];
}
// a box: from, to, its texture (one for all faces, or {up, down, side, north...}), options: rot {angle, axis, origin},
// skip (faces left out), uv (fixed uvs by face)
function box(from, to, tex, opt = {}) {
    const t = typeof tex === 'string' ? {all: tex} : tex;
    const pick = f => t[f] || ((f === 'up' || f === 'down') ? (t.ends || t.all) : (t.side || t.all)) || t.all;
    const faces = {};
    for (const f of ['north', 'south', 'east', 'west', 'up', 'down']) {
        if (opt.skip && opt.skip.includes(f)) continue;
        const tx = pick(f);
        if (!tx) continue;
        let uv;
        const [x0, x1] = span(from[0], to[0]), [z0, z1] = span(from[2], to[2]);
        const [ya, yb] = span(16 - to[1], 16 - from[1]);
        if (f === 'up' || f === 'down') uv = [x0, z0, x1, z1];
        else if (f === 'north' || f === 'south') uv = [x0, ya, x1, yb];
        else uv = [z0, ya, z1, yb];
        if (opt.uv && opt.uv[f]) uv = opt.uv[f];
        if (opt.fullUp && f === 'up') uv = [0, 0, 16, 16];
        faces[f] = {uv, texture: '#' + tx};
    }
    const e = {from, to, faces};
    if (opt.rot) e.rotation = opt.rot;
    return e;
}
// mirrored across x = 8 (left <-> right)
function mirror(e) {
    const m = JSON.parse(JSON.stringify(e));
    m.from[0] = 16 - e.to[0];
    m.to[0] = 16 - e.from[0];
    if (m.faces.east && m.faces.west) [m.faces.east, m.faces.west] = [m.faces.west, m.faces.east];
    if (m.rotation) {
        m.rotation.origin[0] = 16 - m.rotation.origin[0];
        if (m.rotation.axis !== 'x') m.rotation.angle = -m.rotation.angle;
    }
    return m;
}
const both = (...es) => es.flatMap(e => [e, mirror(e)]);
// the play surface: the slab (its sides in side, its underside in under), the picture on top, a rim of rim
function surface(side, under, rim, rimTop) {
    return [
        box([0, 12, 0], [16, 14, 16], {up: 'art', down: under, side}, {fullUp: true}),
        box([0, 14, 0], [16, 14.75, 1], {side: rim, up: rimTop || rim}),
        box([0, 14, 15], [16, 14.75, 16], {side: rim, up: rimTop || rim}),
        box([0, 14, 1], [1, 14.75, 15], {side: rim, up: rimTop || rim}, {skip: ['north', 'south']}),
        box([15, 14, 1], [16, 14.75, 15], {side: rim, up: rimTop || rim}, {skip: ['north', 'south']}),
    ];
}
// a gothic spire standing at (x, z) on y, w wide: a shaft, two narrowing stages, a gold finial
function spire(x, z, y, w, h, stone, gold) {
    const c = w / 2;
    return [
        box([x, y, z], [x + w, y + h * 0.5, z + w], stone),
        box([x + w * 0.15, y + h * 0.5, z + w * 0.15], [x + w * 0.85, y + h * 0.75, z + w * 0.85], stone),
        box([x + w * 0.3, y + h * 0.75, z + w * 0.3], [x + w * 0.7, y + h * 0.95, z + w * 0.7], gold),
        box([x + c - 0.15, y + h * 0.95, z + c - 0.15], [x + c + 0.15, y + h * 1.08, z + c + 0.15], gold),
    ];
}

const tables = {};

// ── Celestial Cathedral: sandstone and gold, a column like a cathedral's nave with lancet windows and a rose window
// on every side, spires at the corners, a purple dome with a white angel on each side ──
tables.cathedral = {
    name: 'Celestial Cathedral Card Table',
    textures: {stone: 'minecraft:block/cut_sandstone', carved: 'minecraft:block/chiseled_sandstone', smooth: 'minecraft:block/sandstone_top',
        gold: 'minecraft:block/gold_block', dome: 'minecraft:block/purple_concrete', glass: 'minecraft:block/black_concrete',
        rose: 'minecraft:block/shroomlight', angel: 'minecraft:block/white_concrete', particle: 'minecraft:block/cut_sandstone'},
    elements: () => {
        const e = [];
        // the plinth: carved, a gold band, a step
        e.push(box([2, 0, 2], [14, 1.5, 14], {side: 'carved', ends: 'smooth'}));
        e.push(box([2.5, 1.5, 2.5], [13.5, 2, 13.5], 'gold'));
        e.push(box([3.5, 2, 3.5], [12.5, 3, 12.5], {side: 'stone', ends: 'smooth'}));
        // the nave: the column, buttresses at its corners, windows on every side
        e.push(box([5, 3, 5], [11, 11, 11], {side: 'stone', ends: 'smooth'}));
        for (const [x, z] of [[4, 4], [10.5, 4], [4, 10.5], [10.5, 10.5]]) {
            e.push(box([x, 3, z], [x + 1.5, 10, z + 1.5], {side: 'carved', ends: 'smooth'}));
            e.push(box([x + 0.35, 10, z + 0.35], [x + 1.15, 11.5, z + 1.15], 'gold'));
        }
        for (const wx of [6, 9]) {
            e.push(box([wx, 4.5, 4.9], [wx + 1, 8.5, 5], 'glass'));
            e.push(box([wx + 0.25, 8.5, 4.9], [wx + 0.75, 9.1, 5], 'glass'));
            e.push(box([wx, 4.5, 11], [wx + 1, 8.5, 11.1], 'glass'));
            e.push(box([4.9, 4.5, wx], [5, 8.5, wx + 1], 'glass'));
            e.push(box([11, 4.5, wx], [11.1, 8.5, wx + 1], 'glass'));
        }
        // the capital
        e.push(box([4, 11, 4], [12, 12, 12], {side: 'gold', ends: 'gold'}));
        // the surface, a rose window on each side of the slab
        e.push(...surface('stone', 'smooth', 'carved', 'gold'));
        e.push(box([7, 12.4, -0.1], [9, 13.6, 0], 'rose'), box([7, 12.4, 16], [9, 13.6, 16.1], 'rose'));
        e.push(box([-0.1, 12.4, 7], [0, 13.6, 9], 'rose'), box([16, 12.4, 7], [16.1, 13.6, 9], 'rose'));
        // spires at the four corners, little pinnacles at the front and back
        for (const [x, z] of [[0, 0], [14, 0], [0, 14], [14, 14]]) e.push(...spire(x, z, 14.75, 2, 10, 'stone', 'gold'));
        for (const z of [0, 15]) {
            for (const x of [4.5, 10.5]) e.push(...spire(x, z, 14.75, 1, 4, 'stone', 'gold'));
        }
        // the domes, on the left and right: a drum, the dome, its lantern, an angel with spread wings
        for (const side of [0, 1]) {
            const d = [];
            d.push(box([0, 14.75, 6], [2, 16.5, 10], {side: 'stone', ends: 'smooth'}));
            for (const z of [6.6, 7.8, 9]) d.push(box([-0.1, 15.1, z], [0, 16.1, z + 0.5], 'glass'));
            d.push(box([0, 16.5, 5.8], [2.2, 16.9, 10.2], 'gold'));
            d.push(box([0.1, 16.9, 6.3], [2, 18.2, 9.7], 'dome'));
            d.push(box([0.35, 18.2, 6.9], [1.75, 19, 9.1], 'dome'));
            d.push(box([0.7, 19, 7.6], [1.4, 19.8, 8.4], 'gold'));
            d.push(box([0.75, 19.8, 7.7], [1.35, 21, 8.3], 'angel'));
            d.push(box([0.85, 20.2, 5.9], [1.25, 21.6, 7.7], 'angel', {rot: {angle: 22.5, axis: 'x', origin: [1, 20.4, 7.7]}}));
            d.push(box([0.85, 20.2, 8.3], [1.25, 21.6, 10.1], 'angel', {rot: {angle: -22.5, axis: 'x', origin: [1, 20.4, 8.3]}}));
            e.push(...(side ? d.map(mirror) : d));
        }
        return e;
    }
};

// ── Sea Turtle: the table is a swimming turtle: its shell the top, a pale belly under it, a head with big eyes out
// the front, four flippers, a little tail; it swims over a sandy reef of coral and prismarine ──
tables.turtle = {
    name: 'Sea Turtle Card Table',
    textures: {shell: 'minecraft:block/green_concrete', skin: 'minecraft:block/lime_concrete', belly: 'minecraft:block/sandstone_top',
        sand: 'minecraft:block/sand', rock: 'minecraft:block/prismarine', rock2: 'minecraft:block/dark_prismarine',
        brain: 'minecraft:block/brain_coral_block', fire: 'minecraft:block/fire_coral_block', tube: 'minecraft:block/tube_coral_block',
        horn: 'minecraft:block/horn_coral_block', eye: 'minecraft:block/black_concrete', shine: 'minecraft:block/white_concrete',
        glow: 'minecraft:block/sea_lantern', particle: 'minecraft:block/green_concrete'},
    elements: () => {
        const e = [];
        // the reef: sand, rocks, coral
        e.push(box([1, 0, 1], [15, 1, 15], 'sand'));
        e.push(box([5, 1, 5], [11, 3, 11], 'rock2'), box([6, 3, 6], [10, 9.5, 10], 'rock'));
        e.push(box([2, 1, 2], [4.5, 3.5, 4], 'brain'), box([2.5, 3.5, 2.5], [4, 4.5, 3.5], 'brain'));
        e.push(box([12, 1, 2.5], [13.5, 5, 4], 'fire'), box([11.2, 3, 2.8], [12, 4.2, 3.6], 'fire'), box([13.5, 2.5, 2.8], [14.3, 4, 3.6], 'fire'));
        e.push(box([2, 1, 12], [3.5, 4.5, 13.5], 'tube'), box([3.5, 1, 12.5], [4.5, 3, 13.5], 'tube'));
        e.push(box([11.5, 1, 11.5], [14, 2.5, 14], 'horn'), box([12, 2.5, 12], [13.5, 3.5, 13.5], 'horn'));
        e.push(box([8.5, 1, 1.5], [10.5, 2, 3], 'rock'), box([4.5, 1, 12.5], [5.5, 1.6, 13.5], 'glow'));
        // the belly and the shell (the top), raised scutes round its rim
        e.push(box([1.5, 9.5, 1.5], [14.5, 12, 14.5], 'belly'));
        e.push(...surface('shell', 'belly', 'shell', 'skin'));
        for (const [x, z] of [[3, 0], [7, 0], [11, 0], [3, 15], [7, 15], [11, 15]]) e.push(box([x, 14.75, z], [x + 2, 15.1, z + 1], 'skin'));
        // the head, out the front, its eyes and smile
        e.push(box([6.5, 11, -1.5], [9.5, 13, 0], 'skin'));
        e.push(box([5, 10.5, -5.5], [11, 14.5, -1.5], 'skin'));
        e.push(box([5.4, 12.3, -5.6], [7.2, 13.8, -5.5], 'eye'), box([8.8, 12.3, -5.6], [10.6, 13.8, -5.5], 'eye'));
        e.push(box([5.8, 13.1, -5.65], [6.4, 13.6, -5.6], 'shine'), box([9.2, 13.1, -5.65], [9.8, 13.6, -5.6], 'shine'));
        e.push(box([6.5, 11.2, -5.6], [9.5, 11.5, -5.5], 'eye'));
        // flippers: big ones at the front, small at the back, swept back; the tail
        e.push(...both(box([-5, 11.5, 1], [1, 12.3, 5], 'skin', {rot: {angle: 22.5, axis: 'y', origin: [1, 12, 3]}})));
        e.push(...both(box([-3, 11.5, 12], [1, 12.3, 15], 'skin', {rot: {angle: -22.5, axis: 'y', origin: [1, 12, 13.5]}})));
        e.push(box([7, 11.4, 16], [9, 12.4, 18.5], 'skin'));
        return e;
    }
};

// ── Mossy Grotto: an old stone arch, overgrown, light falling through it onto a little waterfall and pool; moss
// draped over the table's edges, vines hanging with glow berries, a mossy column at the back ──
tables.grotto = {
    name: 'Mossy Grotto Card Table',
    textures: {stone: 'minecraft:block/mossy_stone_bricks', brick: 'minecraft:block/stone_bricks', cobble: 'minecraft:block/mossy_cobblestone',
        moss: 'minecraft:block/moss_block', water: 'minecraft:block/blue_ice', berry: 'minecraft:block/shroomlight',
        leaves: 'minecraft:block/flowering_azalea_leaves', drip: 'minecraft:block/dripstone_block', particle: 'minecraft:block/mossy_stone_bricks'},
    render_type: 'minecraft:cutout',
    elements: () => {
        const e = [];
        // the rocky floor, moss on it, the pool
        e.push(box([0.5, 0, 0.5], [15.5, 1.5, 15.5], {side: 'cobble', up: 'moss'}));
        e.push(box([4.5, 1.5, 5], [11.5, 1.8, 11], 'water'));
        // the arch: two pillars, the span over them, its curve
        e.push(box([1, 1.5, 5], [4.5, 12, 11], 'stone'), box([11.5, 1.5, 5], [15, 12, 11], 'stone'));
        e.push(box([4.5, 9.5, 5.5], [11.5, 12, 10.5], 'brick'));
        e.push(box([4.5, 8, 5.5], [6, 9.5, 10.5], 'brick'), box([10, 8, 5.5], [11.5, 9.5, 10.5], 'brick'));
        e.push(box([4.5, 7, 5.5], [5, 8, 10.5], 'brick'), box([11, 7, 5.5], [11.5, 8, 10.5], 'brick'));
        // the waterfall falling through it from the back, splashing in the pool
        e.push(box([7, 1.8, 9.5], [9, 9.5, 10.2], 'water'), box([6.5, 1.8, 8.5], [9.5, 2.3, 10], 'water'));
        // the stones at the pillars' feet, dripstone
        e.push(box([0, 1.5, 3.5], [2.5, 3, 5.5], 'cobble'), box([13.5, 1.5, 10.5], [16, 2.5, 12.5], 'cobble'));
        e.push(box([2, 1.5, 12], [3, 4, 13], 'drip'), box([2.2, 4, 12.2], [2.8, 5.5, 12.8], 'drip'));
        // the surface: mossy stone, moss draped over its front and sides
        e.push(...surface('stone', 'brick', 'moss'));
        e.push(box([-0.3, 12.8, -0.3], [16.3, 14.9, 0.5], 'moss'));
        e.push(box([-0.3, 12.5, 0.5], [0.5, 14.9, 9], 'moss'), box([15.5, 12.5, 0.5], [16.3, 14.9, 7], 'moss'));
        // vines hanging off the front and sides, glow berries on them
        const vines = [[1.5, 8.5], [3.2, 10.5], [5, 9], [10.5, 7.5], [12.4, 10], [14.3, 8.5]];
        for (const [x, y] of vines) {
            e.push(box([x, y, -0.6], [x + 0.6, 12.8, 0], 'moss'));
            e.push(box([x - 0.15, y + 1.2, -0.75], [x + 0.75, y + 2, -0.5], 'berry'));
        }
        for (const [z, y] of [[2.5, 9], [5.5, 10.5]]) {
            e.push(box([-0.6, y, z], [0, 12.5, z + 0.6], 'moss'), box([16, y + 1, z + 1], [16.6, 12.5, z + 1.6], 'moss'));
        }
        // the mossy column at the back corner, an azalea bush on it
        e.push(box([12.5, 14.75, 12.5], [16, 18, 16], 'stone'), box([12, 18, 12], [16.3, 21, 16.3], 'leaves'));
        e.push(box([0, 14.75, 13.5], [2.5, 16.5, 16], 'leaves'));
        return e;
    }
};

// ── Moss Monster: the table is a big furry moss monster: two arms curling up at the back with glowing tips and
// icicles, a mouth slot and a belly window full of little ghosts on the front, heart-pawed feet, a pink axolotl
// riding on top ──
tables.moss_monster = {
    name: 'Moss Monster Card Table',
    textures: {fur: 'minecraft:block/moss_block', dark: 'minecraft:block/black_concrete', glow: 'minecraft:block/cyan_concrete',
        ice: 'minecraft:block/light_blue_concrete', tan: 'minecraft:block/sandstone_top', axo: 'minecraft:block/pink_concrete',
        gill: 'minecraft:block/magenta_concrete', ghost: 'minecraft:block/white_concrete', particle: 'minecraft:block/moss_block'},
    elements: () => {
        const e = [];
        // the body, its belly patch
        e.push(box([2, 2, 3], [14, 12, 14], 'fur'));
        e.push(box([1.5, 4, 4], [2, 9, 12], 'fur'), box([14, 4, 4], [14.5, 9, 12], 'fur'));
        // the belly window: dark, ringed with teeth, three ghosts in it
        e.push(box([4.5, 3.5, 2.9], [11.5, 9, 3], 'dark'));
        for (const y of [4, 5.5, 7]) e.push(box([4, y, 2.8], [4.8, y + 0.9, 3], 'tan'), box([11.2, y, 2.8], [12, y + 0.9, 3], 'tan'));
        e.push(box([6, 6.5, 2.85], [7, 8, 2.9], 'ghost'), box([8.8, 5.5, 2.85], [9.8, 7, 2.9], 'ghost'), box([7.3, 4, 2.85], [8.3, 5.5, 2.9], 'ghost'));
        e.push(box([6.2, 7.2, 2.8], [6.45, 7.5, 2.85], 'dark'), box([6.6, 7.2, 2.8], [6.85, 7.5, 2.85], 'dark'));
        // the mouth: a dark slot with a glowing edge
        e.push(box([4.5, 9.5, 2.95], [11.5, 11.5, 3], 'glow'), box([5, 10, 2.9], [11, 11, 2.95], 'dark'));
        e.push(box([7, 10.6, 2.88], [9, 11.4, 2.9], 'dark'));
        // the feet: big furry paws at the front, a glowing heart on each
        for (const x of [1, 10]) {
            e.push(box([x, 0, -0.5], [x + 5, 3, 5], 'fur'));
            e.push(box([x + 1.5, 0.8, -0.6], [x + 3.5, 2, -0.5], 'ice'), box([x + 1, 1.6, -0.6], [x + 2.4, 2.6, -0.5], 'ice'), box([x + 2.6, 1.6, -0.6], [x + 4, 2.6, -0.5], 'ice'));
            for (const tx of [x + 0.3, x + 2, x + 3.7]) e.push(box([tx, 2.6, -0.7], [tx + 1, 3.4, 0.3], 'tan'));
        }
        // the surface, furry
        e.push(...surface('fur', 'fur', 'fur'));
        // the arms: up from the back corners, curling in, glowing tips, icicles
        const arm = [
            box([-1.5, 12, 11.5], [2, 17, 15], 'fur'),
            box([-2.5, 16, 11.8], [1, 21, 14.7], 'fur'),
            box([-1.5, 21, 12], [2.5, 23.5, 14.5], 'fur'),
            box([1.5, 20.5, 12.3], [4, 23, 14.2], 'fur'),
            box([3.5, 20.3, 12.6], [5, 21.8, 13.9], 'glow'),
            box([-2.7, 18, 12.5], [-2.4, 18.6, 13.1], 'glow'), box([-1.7, 22.2, 14.5], [-1.1, 22.8, 14.8], 'glow'), box([1.8, 14.5, 15], [2.1, 15.1, 15.4], 'glow'),
            box([-2, 14.8, 14.7], [-1.5, 16, 15.2], 'ice'), box([-1, 14.5, 14.9], [-0.6, 16, 15.3], 'ice'), box([2.5, 19.6, 13], [3, 20.5, 13.5], 'ice'),
        ];
        e.push(...arm, ...arm.map(mirror));
        // the axolotl riding at the front corner: its body, tail, gills, eyes
        e.push(box([0.8, 14.75, 0.8], [3.6, 16.5, 3.4], 'axo'), box([1.6, 14.9, 3.4], [2.8, 15.9, 6], 'axo'));
        e.push(box([0.3, 15.6, 0.9], [0.8, 17.2, 1.6], 'gill'), box([3.6, 15.6, 0.9], [4.1, 17.2, 1.6], 'gill'));
        e.push(box([0.3, 15.4, 2], [0.8, 16.6, 2.6], 'gill'), box([3.6, 15.4, 2], [4.1, 16.6, 2.6], 'gill'));
        e.push(box([1.2, 15.8, 0.7], [1.7, 16.3, 0.8], 'dark'), box([2.7, 15.8, 0.7], [3.2, 16.3, 0.8], 'dark'));
        return e;
    }
};

// ── Sunset Cottage: a timber-and-brick cottage table: log posts, spruce beams, flower boxes full of flowers, brick
// footing on a garden lawn, glowing lanterns on posts at the front, a chimney puffing smoke at the back ──
tables.cottage = {
    name: 'Sunset Cottage Card Table',
    textures: {wood: 'minecraft:block/spruce_planks', log: 'minecraft:block/stripped_spruce_log', brick: 'minecraft:block/bricks',
        lawn: 'minecraft:block/moss_block', path: 'minecraft:block/stone_bricks', light: 'minecraft:block/shroomlight',
        iron: 'minecraft:block/black_concrete', red: 'minecraft:block/red_concrete', pink: 'minecraft:block/pink_concrete',
        yellow: 'minecraft:block/yellow_concrete', blue: 'minecraft:block/blue_wool', purple: 'minecraft:block/magenta_concrete',
        smoke: 'minecraft:block/white_concrete', water: 'minecraft:block/blue_ice', particle: 'minecraft:block/spruce_planks'},
    elements: () => {
        const e = [];
        // the lawn, a stone path through it, a little pond
        e.push(box([0, 0, 0], [16, 1, 16], {side: 'lawn', up: 'lawn'}));
        e.push(box([6.5, 1, 0], [9.5, 1.2, 16], 'path'));
        e.push(box([11, 1, 11], [14.5, 1.15, 14.5], 'water'));
        // brick footings, log posts, beams
        for (const [x, z] of [[1, 1], [13, 1], [1, 13], [13, 13]]) {
            e.push(box([x - 0.5, 1, z - 0.5], [x + 2.5, 3, z + 2.5], 'brick'));
            e.push(box([x, 3, z], [x + 2, 12, z + 2], 'log'));
        }
        e.push(box([3, 10, 1.25], [13, 12, 2.75], 'wood'), box([3, 10, 13.25], [13, 12, 14.75], 'wood'));
        e.push(box([1.25, 10, 3], [2.75, 12, 13], 'wood'), box([13.25, 10, 3], [14.75, 12, 13], 'wood'));
        // diagonal braces
        e.push(...both(box([3, 7, 1.5], [3.8, 11, 2.5], 'log', {rot: {angle: 45, axis: 'z', origin: [3, 9.5, 2]}})));
        // flower boxes on the front and back, full of flowers
        const flowers = ['red', 'yellow', 'pink', 'blue', 'purple', 'red', 'yellow', 'pink'];
        for (const z of [0, 15]) {
            e.push(box([3, 7.5, z], [13, 9, z + 1], 'wood'));
            e.push(box([3.2, 9, z + 0.15], [12.8, 9.5, z + 0.85], 'lawn'));
            flowers.forEach((f, i) => e.push(box([3.4 + i * 1.2, 9.4, z + 0.2], [4.2 + i * 1.2, 10.2, z + 0.8], f)));
        }
        // the surface: spruce, a brick rim
        e.push(...surface('wood', 'wood', 'wood', 'log'));
        // lantern posts at the front corners: post, arm, a hanging lantern
        const post = [
            box([0.2, 14.75, 0.2], [1.2, 20, 1.2], 'log'),
            box([1.2, 19.3, 0.45], [3.2, 19.8, 0.95], 'log'),
            box([2.6, 18.3, 0.6], [2.8, 19.3, 0.8], 'iron'),
            box([2.05, 17.6, 0.05], [3.35, 18.3, 1.35], 'iron'),
            box([2.15, 16.2, 0.15], [3.25, 17.6, 1.25], 'light'),
            box([2.05, 16, 0.05], [3.35, 16.2, 1.35], 'iron'),
        ];
        e.push(...post, ...post.map(mirror));
        // the chimney at the back corner, smoke puffing out of it
        e.push(box([12.5, 14.75, 12.5], [15.5, 19.5, 15.5], 'brick'), box([12.2, 19.5, 12.2], [15.8, 20, 15.8], 'brick'));
        e.push(box([13.2, 20.5, 13.2], [14.8, 22, 14.8], 'smoke'), box([13.6, 22.8, 13.4], [15.6, 24.4, 15.4], 'smoke'), box([14.4, 25.2, 13.9], [15.6, 26.4, 15.1], 'smoke'));
        return e;
    }
};

// ── Adventure: the start of every adventure: a grass block, a crafting table holding up the top, a diamond pickaxe
// stuck in its corner, a creeper peeking over the other, dandelions in the grass ──
tables.adventure = {
    name: 'Adventure Card Table',
    textures: {grass: 'minecraft:block/grass_block_side', lawn: 'minecraft:block/moss_block', dirt: 'minecraft:block/dirt',
        craft_top: 'minecraft:block/crafting_table_top', craft_front: 'minecraft:block/crafting_table_front', craft_side: 'minecraft:block/crafting_table_side',
        planks: 'minecraft:block/oak_planks', log: 'minecraft:block/oak_log', diamond: 'minecraft:block/diamond_block',
        creeper: 'minecraft:block/green_concrete_powder', dark: 'minecraft:block/black_concrete', flower: 'minecraft:block/yellow_concrete',
        particle: 'minecraft:block/oak_planks'},
    elements: () => {
        const e = [];
        // the grass block: grass sides (the top strip of the grass texture), lawn on top
        e.push(box([0.5, 0, 0.5], [15.5, 3, 15.5], {side: 'grass', up: 'lawn', down: 'dirt'}, {uv: {north: [0, 0, 15, 3], south: [0, 0, 15, 3], east: [0, 0, 15, 3], west: [0, 0, 15, 3]}}));
        for (const [x, z] of [[2, 2.5], [12.5, 3], [3, 12.5], [13, 12]]) {
            e.push(box([x, 3, z], [x + 0.3, 4.2, z + 0.3], 'lawn'), box([x - 0.3, 4.2, z - 0.3], [x + 0.6, 4.8, z + 0.6], 'flower'));
        }
        // the crafting table holding it up
        e.push(box([3.5, 3, 3.5], [12.5, 10.5, 12.5], {north: 'craft_front', south: 'craft_front', east: 'craft_side', west: 'craft_side', up: 'craft_top', down: 'planks'},
            {uv: {north: [0, 0, 16, 16], south: [0, 0, 16, 16], east: [0, 0, 16, 16], west: [0, 0, 16, 16], up: [0, 0, 16, 16]}}));
        e.push(box([6, 10.5, 6], [10, 12, 10], {side: 'log', ends: 'planks'}));
        // the surface: oak
        e.push(...surface('planks', 'planks', 'log'));
        // the diamond pickaxe stuck in the back right corner, leaning
        const lean = {angle: -22.5, axis: 'z', origin: [13.5, 14.75, 13.5]};
        e.push(box([13.1, 14, 13.1], [13.9, 21, 13.9], 'planks', {rot: lean}));
        e.push(box([10, 20.5, 13], [17, 21.6, 14], 'diamond', {rot: lean}));
        e.push(box([9.2, 19.3, 13], [10.3, 20.6, 14], 'diamond', {rot: lean}), box([16.7, 19.3, 13], [17.8, 20.6, 14], 'diamond', {rot: lean}));
        // the creeper peeking over the front left corner
        e.push(box([0.3, 14.75, 0.3], [3.7, 18.15, 3.7], 'creeper'));
        e.push(box([0.75, 16.7, 0.2], [1.6, 17.55, 0.3], 'dark'), box([2.4, 16.7, 0.2], [3.25, 17.55, 0.3], 'dark'));
        e.push(box([1.6, 15.85, 0.2], [2.4, 16.7, 0.3], 'dark'), box([1.18, 15.2, 0.2], [2.82, 15.85, 0.3], 'dark'));
        e.push(box([1.18, 14.9, 0.2], [1.6, 15.2, 0.3], 'dark'), box([2.4, 14.9, 0.2], [2.82, 15.2, 0.3], 'dark'));
        return e;
    }
};

// ── Bumblebee: the table is a fuzzy bumblebee: striped body, big shiny eyes and rosy cheeks on the front, antennae,
// six little legs, see-through wings on top and a stinger; standing in a patch of cornflowers ──
tables.bumblebee = {
    name: 'Bumblebee Card Table',
    textures: {fuzz: 'minecraft:block/yellow_wool', stripe: 'minecraft:block/brown_wool', dark: 'minecraft:block/black_wool',
        shine: 'minecraft:block/cyan_concrete', blush: 'minecraft:block/pink_wool', comb: 'minecraft:block/honeycomb_block',
        wing: 'minecraft:block/white_stained_glass', lawn: 'minecraft:block/moss_block', petal: 'minecraft:block/blue_wool',
        petal2: 'minecraft:block/light_blue_concrete', particle: 'minecraft:block/yellow_wool'},
    render_type: 'minecraft:translucent',
    elements: () => {
        const e = [];
        // the flower patch
        e.push(box([0.5, 0, 0.5], [15.5, 1, 15.5], 'lawn'));
        for (const [x, z] of [[1.5, 1.5], [12.5, 2], [2, 12.5], [13, 12.5], [7, 1], [1, 7]]) {
            e.push(box([x + 0.5, 1, z + 0.5], [x + 0.9, 3, z + 0.9], 'lawn'));
            e.push(box([x, 3, z], [x + 1.4, 3.6, z + 1.4], 'petal'), box([x + 0.3, 3.6, z + 0.3], [x + 1.1, 4, z + 1.1], 'petal2'));
        }
        // six legs
        for (const z of [4, 7.5, 11]) {
            e.push(box([3.5, 1, z], [4.5, 5.5, z + 1], 'dark'), box([11.5, 1, z], [12.5, 5.5, z + 1], 'dark'));
        }
        // the body: fuzz, brown stripes wrapping it
        e.push(box([2, 5, 2.5], [14, 12, 14], 'fuzz'));
        for (const z of [6, 9, 12]) e.push(box([1.9, 4.9, z], [14.1, 12, z + 1.5], 'stripe'));
        // the face: big eyes with a shine, rosy cheeks, a little smile
        e.push(box([3.2, 7.5, 2.4], [6.4, 10.5, 2.5], 'dark'), box([9.6, 7.5, 2.4], [12.8, 10.5, 2.5], 'dark'));
        e.push(box([4.6, 9.2, 2.35], [5.4, 10, 2.4], 'shine'), box([11, 9.2, 2.35], [11.8, 10, 2.4], 'shine'));
        e.push(box([3, 6.3, 2.4], [5.2, 7.2, 2.5], 'blush'), box([10.8, 6.3, 2.4], [13, 7.2, 2.5], 'blush'));
        e.push(box([7.2, 6.5, 2.4], [8.8, 6.9, 2.5], 'dark'));
        e.push(box([2.8, 10.8, 2.4], [6.8, 11.6, 2.5], 'stripe'), box([9.2, 10.8, 2.4], [13.2, 11.6, 2.5], 'stripe'));
        // the stinger
        e.push(box([7.4, 7.6, 14], [8.6, 8.8, 15.5], 'dark'), box([7.7, 7.9, 15.5], [8.3, 8.5, 16.5], 'dark'));
        // the surface: honeycomb
        e.push(...surface('comb', 'fuzz', 'stripe', 'fuzz'));
        // antennae, curling forward from the front
        e.push(...both(box([4.5, 14.75, 0.8], [5.2, 18, 1.5], 'stripe'), box([3.6, 17.6, -0.6], [5.2, 18.4, 1.5], 'stripe'), box([3.3, 17.3, -1], [4.3, 18.5, 0], 'dark')));
        // the wings on top at the back, see-through, raised
        e.push(...both(box([1, 14.75, 11], [7, 15, 17], 'wing', {rot: {angle: 22.5, axis: 'z', origin: [7, 14.8, 14]}})));
        e.push(...both(box([2, 14.75, 13], [7, 15, 19], 'wing', {rot: {angle: 45, axis: 'z', origin: [7, 14.8, 16]}})));
        return e;
    }
};

const ids = Object.keys(tables);
const lang = {};
for (const id of ids) {
    const t = tables[id];
    const model = {parent: 'minecraft:block/block', textures: Object.assign({art: 'capitalism:block/card_table_' + id + '_top'}, t.textures), elements: t.elements()};
    if (t.render_type) model.render_type = t.render_type;
    for (const el of model.elements) for (const k of ['from', 'to']) el[k] = el[k].map(v => Math.round(v * 1000) / 1000);
    model.display = {
        gui: {rotation: [30, 225, 0], translation: [0, -1.5, 0], scale: [0.5, 0.5, 0.5]},
        ground: {rotation: [0, 0, 0], translation: [0, 3, 0], scale: [0.25, 0.25, 0.25]},
        fixed: {rotation: [0, 0, 0], translation: [0, 0, 0], scale: [0.45, 0.45, 0.45]},
        thirdperson_righthand: {rotation: [75, 45, 0], translation: [0, 2.5, 0], scale: [0.3, 0.3, 0.3]},
        firstperson_righthand: {rotation: [0, 45, 0], translation: [0, 0, 0], scale: [0.35, 0.35, 0.35]},
        firstperson_lefthand: {rotation: [0, 225, 0], translation: [0, 0, 0], scale: [0.35, 0.35, 0.35]},
    };
    const bad = model.elements.filter(el => [...el.from, ...el.to].some(v => v < -16 || v > 32));
    if (bad.length) throw new Error(id + ': element out of range ' + JSON.stringify(bad[0]));
    const name = 'card_table_' + id;
    fs.writeFileSync(path.join(A, 'models', 'block', name + '.json'), JSON.stringify(model, null, 1) + '\n');
    const variants = {};
    [['north', 0], ['east', 90], ['south', 180], ['west', 270]].forEach(([f, y]) => {
        variants['facing=' + f] = y ? {model: 'capitalism:block/' + name, y} : {model: 'capitalism:block/' + name};
    });
    fs.writeFileSync(path.join(A, 'blockstates', name + '.json'), JSON.stringify({variants}, null, 2) + '\n');
    fs.writeFileSync(path.join(A, 'items', name + '.json'), JSON.stringify({model: {type: 'minecraft:model', model: 'capitalism:block/' + name}}, null, 2) + '\n');
    fs.writeFileSync(path.join(R, 'data', 'capitalism', 'loot_table', 'blocks', name + '.json'), JSON.stringify({
        type: 'minecraft:block',
        pools: [{condition: {type: 'minecraft:survives_explosion'}, entries: [{type: 'minecraft:item', name: 'capitalism:' + name}], rolls: 1}],
        random_sequence: 'capitalism:blocks/' + name
    }, null, 2) + '\n');
    lang['block.capitalism.' + name] = t.name;
}
// the axe tag, the lang names (added once, next to the Card Table's)
const tagFile = path.join(R, 'data', 'minecraft', 'tags', 'block', 'mineable', 'axe.json');
const tag = JSON.parse(fs.readFileSync(tagFile, 'utf8'));
for (const id of ids) if (!tag.values.includes('capitalism:card_table_' + id)) tag.values.splice(tag.values.indexOf('capitalism:card_table') + 1, 0, 'capitalism:card_table_' + id);
fs.writeFileSync(tagFile, JSON.stringify(tag, null, 2) + '\n');
const langFile = path.join(A, 'lang', 'en_us.json');
let text = fs.readFileSync(langFile, 'utf8');
const nl = text.includes('\r\n') ? '\r\n' : '\n';
const anchor = '  "block.capitalism.card_table": "Card Table"';
if (!text.includes(anchor)) throw new Error('lang anchor');
for (const [k, v] of Object.entries(lang)) {
    if (text.includes('"' + k + '"')) continue;
    text = text.replace(anchor, '  "' + k + '": "' + v + '",' + nl + anchor);
}
fs.writeFileSync(langFile, text);
console.log('built ' + ids.join(', '));
