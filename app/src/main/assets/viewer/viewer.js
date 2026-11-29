// The 3D viewer. The app opens index.html?type=glb&mode=full&background=e9e9ee&color=ffd166 and serves the saved file
// as "model"; "view" is the point of view to start from, as snapshot() gave it before. It talks back through
// window.Host: ready(), snapshot(jpeg, view), missing(), failed(reason). In full mode the
// app calls window.resetView(), window.turnModel() and window.takePreview(background).
import * as THREE from "three";
import { OrbitControls } from "./three/addons/controls/OrbitControls.js";
import { RoomEnvironment } from "./three/addons/environments/RoomEnvironment.js";
import { FBXLoader } from "./three/addons/loaders/FBXLoader.js";
import { GLTFLoader } from "./three/addons/loaders/GLTFLoader.js";
import { OBJLoader } from "./three/addons/loaders/OBJLoader.js";
import { STLLoader } from "./three/addons/loaders/STLLoader.js";
import { MeshoptDecoder } from "./three/addons/libs/meshopt_decoder.module.js";
import { buildBBModel } from "./bbmodel.js";

const query = new URLSearchParams(location.search);
const type = query.get("type") ?? "glb";
const preview = query.get("mode") === "preview";
const colour = (name, fallback) => new THREE.Color("#" + (query.get(name) ?? fallback));
const PREVIEW_SIZE = 800;
const host = window.Host ?? { ready() {}, snapshot() {}, missing() {}, failed(reason) { console.error(reason); } };

let missing = false;
const manager = new THREE.LoadingManager();
let loading = false;
let settled = () => {};
const allLoaded = new Promise((resolve) => (settled = resolve));
manager.onStart = () => (loading = true);
manager.onLoad = () => settled();
manager.onError = () => (missing = true); // a texture or another file kept apart from the model

/** The plain material of shapes that come without one. */
const plain = () => new THREE.MeshStandardMaterial({ color: colour("color", "ffd166"), roughness: 0.65, metalness: 0.05, side: THREE.DoubleSide });

async function readModel(buffer) {
  const text = () => new TextDecoder().decode(buffer);
  if (type === "glb" || type === "gltf") {
    const loader = new GLTFLoader(manager).setMeshoptDecoder(MeshoptDecoder);
    const gltf = await loader.parseAsync(type === "gltf" ? text() : buffer, "./");
    return { object: gltf.scene, animations: gltf.animations };
  }
  if (type === "stl") {
    const geometry = new STLLoader().parse(buffer);
    geometry.computeVertexNormals(); // many STL files leave the stored ones empty
    const material = plain();
    material.vertexColors = !!geometry.attributes.color;
    if (material.vertexColors) material.color.set("#ffffff");
    const mesh = new THREE.Mesh(geometry, material);
    mesh.rotation.x = -Math.PI / 2; // printing files point upwards along Z
    return { object: mesh };
  }
  if (type === "obj") {
    const object = new OBJLoader(manager).parse(text());
    // Materials live in a separate .mtl file, which a single saved file does not bring along.
    if (/^\s*mtllib\s/m.test(text())) missing = true;
    object.traverse((node) => { if (node.isMesh) { node.material = plain(); if (!node.geometry.attributes.normal) node.geometry.computeVertexNormals(); } });
    return { object };
  }
  if (type === "fbx") {
    const object = new FBXLoader(manager).parse(buffer, "./");
    return { object, animations: object.animations };
  }
  if (type === "bbmodel") {
    const built = await buildBBModel(THREE, JSON.parse(text()));
    missing ||= built.missing;
    return { object: built.object, blocky: true };
  }
  throw new Error("unsupported");
}

/** The saved point of view, or null when there is none or it does not make sense. */
function readView(text) {
  try {
    const view = JSON.parse(text);
    const numbers = (list, length) => Array.isArray(list) && list.length === length && list.every(Number.isFinite);
    return numbers(view.turn, 4) && numbers(view.at, 3) && numbers(view.from, 3) && view.width > 0 ? view : null;
  } catch {
    return null;
  }
}

async function show() {
  const answer = await fetch("./model");
  if (!answer.ok) throw new Error("unreadable");
  const { object, animations, blocky } = await readModel(await answer.arrayBuffer());
  if (loading) await Promise.race([allLoaded, new Promise((resolve) => setTimeout(resolve, 8000))]);

  const bounds = new THREE.Box3().setFromObject(object);
  if (bounds.isEmpty()) throw new Error("empty");
  const sphere = bounds.getBoundingSphere(new THREE.Sphere());

  const renderer = new THREE.WebGLRenderer({ antialias: true, preserveDrawingBuffer: preview });
  renderer.setPixelRatio(preview ? 1 : Math.min(window.devicePixelRatio, 2));
  if (preview) renderer.domElement.style.objectFit = "cover";
  document.body.append(renderer.domElement);

  const scene = new THREE.Scene();
  renderer.setClearColor(colour("background", "e9e9ee"));
  // The model hangs from the middle of its shape, so that turning it keeps it in place.
  const pivot = new THREE.Group();
  const holder = new THREE.Group();
  pivot.position.copy(sphere.center);
  holder.position.copy(sphere.center).negate();
  holder.add(object);
  pivot.add(holder);
  scene.add(pivot);
  const camera = new THREE.PerspectiveCamera(35, 1, sphere.radius / 100, sphere.radius * 100);
  if (blocky) {
    // Pixel textures keep their colours: soft, even light.
    scene.add(new THREE.AmbientLight(0xffffff, 2.2));
  } else {
    // A soft room around the model, so that metal and glossy surfaces have something to reflect.
    renderer.toneMapping = THREE.NeutralToneMapping;
    const room = new THREE.PMREMGenerator(renderer);
    scene.environment = room.fromScene(new RoomEnvironment(), 0.04).texture;
    scene.environmentIntensity = 0.45;
    scene.add(new THREE.HemisphereLight(0xffffff, 0x444455, 0.6));
  }
  const lamp = new THREE.DirectionalLight(0xffffff, blocky ? 1.1 : 0.9);
  lamp.position.set(0.4, 0.8, 1);
  camera.add(lamp);
  scene.add(camera);

  const controls = preview ? null : new OrbitControls(camera, renderer.domElement);
  // Block models look north: their front is seen from the other side.
  const from = (blocky ? new THREE.Vector3(-0.8, 0.55, -1) : new THREE.Vector3(0.8, 0.55, 1)).normalize();

  // Half the height of the middle square of the screen, one step away from the camera: the preview shows that square.
  const squareHalf = () => Math.tan(THREE.MathUtils.degToRad(camera.fov / 2)) * Math.min(1, camera.aspect);

  // A point of view is how the model is turned, where one looks (from the middle of the shape), from which side and how
  // wide the square is there. Lengths are in radii of the model, so that it holds on any screen.
  let start = preview ? null : readView(query.get("view"));

  function currentView() {
    const away = camera.position.clone().sub(controls.target);
    return {
      turn: pivot.quaternion.toArray(),
      at: controls.target.clone().sub(sphere.center).divideScalar(sphere.radius).toArray(),
      from: away.clone().normalize().toArray(),
      width: (away.length() * squareHalf()) / sphere.radius,
    };
  }

  function frame() {
    // Far enough for the whole shape to fit in the narrower side of the picture.
    const narrow = Math.atan(squareHalf());
    const whole = (sphere.radius / Math.sin(narrow)) * 1.02;
    const target = sphere.center.clone();
    const side = from.clone();
    let distance = whole;
    pivot.quaternion.identity();
    if (start) {
      pivot.quaternion.fromArray(start.turn).normalize();
      target.addScaledVector(new THREE.Vector3().fromArray(start.at), sphere.radius);
      side.fromArray(start.from).normalize();
      distance = (start.width * sphere.radius) / squareHalf();
    }
    camera.position.copy(target).addScaledVector(side, distance);
    camera.lookAt(target);
    if (controls) {
      controls.target.copy(target);
      controls.minDistance = Math.min(sphere.radius * 0.2, distance);
      controls.maxDistance = Math.max(whole * 4, distance);
      controls.update();
    }
  }
  const draw = () => renderer.render(scene, camera);

  function resize() {
    const width = preview ? PREVIEW_SIZE : Math.max(1, window.innerWidth);
    const height = preview ? PREVIEW_SIZE : Math.max(1, window.innerHeight);
    renderer.setSize(width, height, false);
    camera.aspect = width / height;
    camera.updateProjectionMatrix();
  }
  resize();
  frame();
  controls?.addEventListener("change", draw);
  // The page may get its size only after the model is there: look at the whole model again.
  addEventListener("resize", () => { resize(); frame(); draw(); });
  window.resetView = () => { frame(); draw(); };

  // A quarter turn clockwise as seen, around the model's axis closest to the line of sight: a model saved lying on its
  // side or upside down can be stood up, and stays straight while it is turned with a finger.
  window.turnModel = () => {
    const sight = camera.getWorldDirection(new THREE.Vector3());
    const sizes = sight.toArray().map(Math.abs);
    const main = sizes.indexOf(Math.max(...sizes));
    const axis = new THREE.Vector3().setComponent(main, Math.sign(sight.getComponent(main)));
    pivot.rotateOnWorldAxis(axis, Math.PI / 2);
    draw();
  };

  // The picture of what is inside the square in the middle of the screen, as the app marks it.
  window.takePreview = (background) => {
    start = currentView(); // from now on this is also where the viewer starts
    const fov = camera.fov;
    const half = squareHalf();
    camera.fov = THREE.MathUtils.radToDeg(Math.atan(half) * 2);
    camera.aspect = 1;
    camera.updateProjectionMatrix();
    renderer.setPixelRatio(1);
    renderer.setSize(PREVIEW_SIZE, PREVIEW_SIZE, false);
    renderer.setClearColor(new THREE.Color("#" + background));
    draw();
    const picture = renderer.domElement.toDataURL("image/jpeg", 0.9); // read at once, before the screen is redrawn
    camera.fov = fov;
    renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2));
    renderer.setClearColor(colour("background", "e9e9ee"));
    resize();
    draw();
    host.snapshot(picture, JSON.stringify(start));
  };

  if (!preview && animations?.length) {
    const mixer = new THREE.AnimationMixer(object);
    mixer.clipAction(animations[0]).play();
    const clock = new THREE.Clock();
    renderer.setAnimationLoop(() => { mixer.update(clock.getDelta()); draw(); });
  } else {
    if (animations?.length) { const mixer = new THREE.AnimationMixer(object); mixer.clipAction(animations[0]).play(); mixer.update(0); }
    draw();
  }

  if (missing) host.missing();
  // One frame later the picture is surely on the canvas.
  requestAnimationFrame(() => {
    draw();
    if (preview) host.snapshot(renderer.domElement.toDataURL("image/jpeg", 0.9), "");
    host.ready();
  });
}

show().catch((error) => {
  const reason = /draco|ktx/i.test(String(error)) ? "compressed" : /fetch|load|buffer|uri/i.test(String(error)) && type === "gltf" ? "missing" : "unreadable";
  console.error(error);
  host.failed(reason);
});
