// Reads a Blockbench project (.bbmodel): a JSON file with cubes and meshes, grouped in a tree, with the textures
// written inside it. It shows the model at rest; animations are not played.

/** The corners of each side of a cube seen from outside: top left, top right, bottom right, bottom left. */
function cubeSide(side, [x1, y1, z1], [x2, y2, z2]) {
  switch (side) {
    case "north": return [[x2, y2, z1], [x1, y2, z1], [x1, y1, z1], [x2, y1, z1]];
    case "south": return [[x1, y2, z2], [x2, y2, z2], [x2, y1, z2], [x1, y1, z2]];
    case "east": return [[x2, y2, z2], [x2, y2, z1], [x2, y1, z1], [x2, y1, z2]];
    case "west": return [[x1, y2, z1], [x1, y2, z2], [x1, y1, z2], [x1, y1, z1]];
    case "up": return [[x1, y2, z1], [x2, y2, z1], [x2, y2, z2], [x1, y2, z2]];
    case "down": return [[x1, y1, z2], [x2, y1, z2], [x2, y1, z1], [x1, y1, z1]];
    default: return null;
  }
}

/** A mesh face lists its corners in any order: the order that covers the largest area is the one around its edge. */
function around(points) {
  if (points.length !== 4) return [0, 1, 2, 3].slice(0, points.length);
  const area = (order) => {
    let x = 0, y = 0, z = 0;
    order.forEach((i, n) => {
      const a = points[i], b = points[order[(n + 1) % 4]];
      x += a[1] * b[2] - a[2] * b[1];
      y += a[2] * b[0] - a[0] * b[2];
      z += a[0] * b[1] - a[1] * b[0];
    });
    return Math.hypot(x, y, z);
  };
  return [[0, 1, 2, 3], [0, 1, 3, 2], [0, 2, 1, 3]].reduce((best, order) => (area(order) > area(best) + 1e-6 ? order : best));
}

async function loadImage(source) {
  const image = new Image();
  image.src = source;
  await image.decode();
  return image;
}

export async function buildBBModel(THREE, model) {
  if (!Array.isArray(model?.elements)) throw new Error("unreadable");
  let missing = false;
  const sheet = { width: model.resolution?.width || 16, height: model.resolution?.height || 16 };

  // One material for each texture, and one for the sides without any.
  const textures = await Promise.all((model.textures ?? []).map(async (t) => {
    if (!String(t.source ?? "").startsWith("data:image/")) { missing = true; return null; }
    const image = await loadImage(t.source);
    const width = t.uv_width || sheet.width;
    const height = t.uv_height || sheet.height;
    // An animated texture stacks its pictures one below the other: the first one is shown.
    const frames = Math.max(1, Math.round((image.height / image.width) / (height / width)));
    const map = new THREE.Texture(image);
    map.magFilter = THREE.NearestFilter;
    map.minFilter = THREE.NearestFilter;
    map.generateMipmaps = false;
    map.colorSpace = THREE.SRGBColorSpace;
    map.needsUpdate = true;
    return { width, height: height * frames, uuid: t.uuid, material: new THREE.MeshLambertMaterial({ map, alphaTest: 0.1, side: THREE.DoubleSide }) };
  }));
  const bare = new THREE.MeshLambertMaterial({ color: 0xb9bcc4, side: THREE.DoubleSide });
  const textureOf = (face) => (typeof face.texture === "number" ? textures[face.texture] : textures.find((t) => t && t.uuid === face.texture)) ?? null;

  const parts = new Map(); // material -> the triangles drawn with it
  function triangle(material, matrix, corners) {
    let part = parts.get(material);
    if (!part) parts.set(material, (part = { position: [], uv: [] }));
    for (const { at, uv } of corners) {
      const p = new THREE.Vector3(...at).applyMatrix4(matrix);
      part.position.push(p.x, p.y, p.z);
      part.uv.push(...uv);
    }
  }
  function polygon(material, matrix, corners) {
    for (let i = 2; i < corners.length; i++) triangle(material, matrix, [corners[0], corners[i], corners[i - 1]]);
  }

  /** Where something placed at [origin] with [rotation] stands, inside a parent placed at [parentOrigin]. */
  function place(parent, parentOrigin, origin = [0, 0, 0], rotation = [0, 0, 0]) {
    const turn = new THREE.Euler(...[0, 1, 2].map((i) => THREE.MathUtils.degToRad(rotation[i] || 0)), "ZYX");
    const at = new THREE.Vector3(...[0, 1, 2].map((i) => (origin[i] || 0) - (parentOrigin[i] || 0)));
    return parent.clone().multiply(new THREE.Matrix4().compose(at, new THREE.Quaternion().setFromEuler(turn), new THREE.Vector3(1, 1, 1)));
  }

  function cube(element, matrix) {
    const origin = element.origin ?? [0, 0, 0];
    const grow = element.inflate || 0;
    const low = element.from.map((v, i) => v - grow - origin[i]);
    const high = element.to.map((v, i) => v + grow - origin[i]);
    for (const [side, face] of Object.entries(element.faces ?? {})) {
      const points = cubeSide(side, low, high);
      if (!points || !face || face.texture === null) continue; // a side switched off in Blockbench
      const texture = textureOf(face);
      const [u1, v1, u2, v2] = face.uv ?? [0, 0, 0, 0];
      const w = texture?.width ?? sheet.width, h = texture?.height ?? sheet.height;
      const flat = [[u1, v1], [u2, v1], [u2, v2], [u1, v2]].map(([u, v]) => [u / w, 1 - v / h]);
      const turns = Math.round((face.rotation || 0) / 90);
      polygon(texture?.material ?? bare, matrix, points.map((at, i) => ({ at, uv: flat[(i - turns + 8) % 4] })));
    }
  }

  function mesh(element, matrix) {
    for (const face of Object.values(element.faces ?? {})) {
      const keys = (face?.vertices ?? []).filter((k) => element.vertices?.[k]);
      if (keys.length < 3 || face.texture === null) continue;
      const texture = textureOf(face);
      const w = texture?.width ?? sheet.width, h = texture?.height ?? sheet.height;
      const points = keys.map((k) => element.vertices[k]);
      polygon(texture?.material ?? bare, matrix, around(points).map((i) => {
        const [u, v] = face.uv?.[keys[i]] ?? [0, 0];
        return { at: points[i], uv: [u / w, 1 - v / h] };
      }));
    }
  }

  const elements = new Map(model.elements.map((e) => [e.uuid, e]));
  const groups = new Map((model.groups ?? []).map((g) => [g.uuid, g]));
  const used = new Set();
  function draw(element, parent, parentOrigin) {
    if (element.visibility === false) return;
    const matrix = place(parent, parentOrigin, element.origin, element.rotation);
    if (element.type === "mesh") mesh(element, matrix);
    else if ((element.type ?? "cube") === "cube" && element.from && element.to) cube(element, matrix);
  }
  function walk(nodes, parent, parentOrigin, depth) {
    for (const node of nodes) {
      if (typeof node === "string") {
        const element = elements.get(node);
        if (element) { used.add(node); draw(element, parent, parentOrigin); }
      } else if (node && depth < 64) {
        // Newer files keep a group's own data in "groups" and only its children in the tree.
        const group = { ...groups.get(node.uuid), ...node };
        if (group.visibility === false) { collect(group.children ?? []); continue; }
        const origin = group.origin ?? [0, 0, 0];
        walk(group.children ?? [], place(parent, parentOrigin, origin, group.rotation), origin, depth + 1);
      }
    }
  }
  /** Marks what is inside a hidden group, so it is not drawn as loose. */
  function collect(nodes) {
    for (const node of nodes) if (typeof node === "string") used.add(node); else collect(node?.children ?? []);
  }
  const root = new THREE.Matrix4();
  walk(model.outliner ?? [], root, [0, 0, 0], 0);
  for (const element of model.elements) if (!used.has(element.uuid)) draw(element, root, [0, 0, 0]);

  const object = new THREE.Group();
  for (const [material, part] of parts) {
    const geometry = new THREE.BufferGeometry();
    geometry.setAttribute("position", new THREE.Float32BufferAttribute(part.position, 3));
    geometry.setAttribute("uv", new THREE.Float32BufferAttribute(part.uv, 2));
    geometry.computeVertexNormals();
    object.add(new THREE.Mesh(geometry, material));
  }
  return { object, missing };
}
