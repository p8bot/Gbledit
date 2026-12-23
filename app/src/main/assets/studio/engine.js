import * as THREE from 'three';
import { OrbitControls } from 'three/addons/controls/OrbitControls.js';
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js';
import { GLTFExporter } from 'three/addons/loaders/GLTFExporter.js';
import { buildSkinnedDemoBot, buildModularDemoBot, buildVirtualSkeleton } from './demoModels.js';
import { ProceduralAnimator, createEmptyMapping, suggestRigMapping, RIG_SLOTS } from './animator.js';

const bridge = window.RigLabBridge || null;

const state = {
  modelName: '',
  currentRoot: null,
  nodeMap: new Map(),
  bones: [],
  skinsCount: 0,
  hasSkins: false,
  animations: [],
  mixer: null,
  activeClipAction: null,
  selectedClipName: '',
  sourceMode: 'procedural', // 'procedural' | 'clip'
  fallbackMode: 'pivots',   // 'pivots' | 'virtual_skeleton'
  virtualRig: null,
  mapping: createEmptyMapping(),
  playing: true,
  animParams: {
    mode: 'IDLE',
    speed: 1.0,
    amplitude: 1.0,
    lean: 0.0,
  },
  overlays: {
    skeleton: true,
    bbox: false,
    wireframe: false,
    grid: true,
    axes: true,
  },
  selectedNodeName: '',
  inspector: null,
  grappleTarget: new THREE.Vector3(-1.35, 2.15, 0.85),
  isDraggingGrapple: false,
};

let scene, camera, renderer, controls, clock;
let gridHelper, axesHelper, bboxHelper = null;
let boneOverlayGroup, selectedMarker;
let grappleGroup, grappleSphere, grappleHalo, tetherLine;
let raycaster, pointerNdc, dragPlane, dragOffset;
let lastFrameTime = performance.now();
let fpsFrames = 0;
let fpsAccum = 0;

const animator = new ProceduralAnimator((level, tag, msg) => log(level, tag, msg));
const gltfLoader = new GLTFLoader();
const gltfExporter = new GLTFExporter();

function log(level, tag, message) {
  const ts = Date.now();
  if (bridge && bridge.onLog) {
    bridge.onLog(level, tag, String(message), ts);
  } else {
    console.log(`[${level}][${tag}] ${message}`);
  }
}

function setOverlay(show, title = '', desc = '', showRetry = false, hideSpinner = false) {
  const el = document.getElementById('status-overlay');
  const t = document.getElementById('overlay-title');
  const d = document.getElementById('overlay-desc');
  const sp = document.getElementById('overlay-spinner');
  const rb = document.getElementById('overlay-retry');
  if (!el) return;
  el.classList.toggle('hidden', !show);
  if (title) t.textContent = title;
  if (desc) d.textContent = desc;
  sp.classList.toggle('hidden', hideSpinner);
  rb.classList.toggle('hidden', !showRetry);
}

function updateHud() {
  const nameEl = document.getElementById('hud-model-name');
  const dotEl = document.getElementById('hud-dot');
  const animEl = document.getElementById('hud-anim-label');
  const hintEl = document.getElementById('grapple-hint');
  if (nameEl) nameEl.textContent = state.modelName || 'Sin modelo';
  if (dotEl) dotEl.classList.toggle('warn', !state.hasSkins);
  if (animEl) {
    animEl.textContent = state.sourceMode === 'clip'
      ? (state.selectedClipName || 'CLIP')
      : state.animParams.mode;
  }
  if (hintEl) {
    hintEl.classList.toggle('hidden', !(state.sourceMode === 'procedural' && state.animParams.mode === 'GRAPPLE'));
  }
}

function init() {
  const canvas = document.getElementById('gl-canvas');
  scene = new THREE.Scene();
  scene.background = new THREE.Color(0x070b14);
  scene.fog = new THREE.FogExp2(0x070b14, 0.065);

  const w = window.innerWidth || 360;
  const h = window.innerHeight || 400;
  camera = new THREE.PerspectiveCamera(42, w / h, 0.05, 120);
  camera.position.set(2.4, 1.9, 3.6);

  renderer = new THREE.WebGLRenderer({ canvas, antialias: true, powerPreference: 'high-performance' });
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
  renderer.setSize(w, h);
  renderer.shadowMap.enabled = true;
  renderer.shadowMap.type = THREE.PCFSoftShadowMap;
  renderer.toneMapping = THREE.ACESFilmicToneMapping;
  renderer.toneMappingExposure = 1.18;

  controls = new OrbitControls(camera, renderer.domElement);
  controls.enableDamping = true;
  controls.dampingFactor = 0.07;
  controls.target.set(0, 1.0, 0);
  controls.minDistance = 0.8;
  controls.maxDistance = 18;
  controls.update();

  // Three-point studio lighting + rim glow
  scene.add(new THREE.HemisphereLight(0xcbe8ff, 0x162032, 0.95));
  const keyLight = new THREE.DirectionalLight(0xffffff, 1.85);
  keyLight.position.set(3.5, 6.0, 4.5);
  keyLight.castShadow = true;
  keyLight.shadow.mapSize.set(1024, 1024);
  keyLight.shadow.camera.near = 0.5;
  keyLight.shadow.camera.far = 20;
  const s = 3.2;
  keyLight.shadow.camera.left = -s;
  keyLight.shadow.camera.right = s;
  keyLight.shadow.camera.top = s;
  keyLight.shadow.camera.bottom = -s;
  scene.add(keyLight);

  const rimLight = new THREE.DirectionalLight(0x22d3ee, 0.9);
  rimLight.position.set(-4.0, 3.2, -3.5);
  scene.add(rimLight);

  // Subtle shadow catcher floor
  const floor = new THREE.Mesh(
    new THREE.CircleGeometry(14, 48),
    new THREE.MeshStandardMaterial({ color: 0x0b1220, roughness: 0.92, metalness: 0.08 })
  );
  floor.rotation.x = -Math.PI / 2;
  floor.receiveShadow = true;
  scene.add(floor);

  gridHelper = new THREE.GridHelper(12, 24, 0x22d3ee, 0x1e293b);
  gridHelper.position.y = 0.002;
  scene.add(gridHelper);

  axesHelper = new THREE.AxesHelper(1.2);
  axesHelper.position.y = 0.005;
  scene.add(axesHelper);

  // Bone structure overlay group
  boneOverlayGroup = new THREE.Group();
  boneOverlayGroup.name = '__RigLab_BoneOverlay__';
  scene.add(boneOverlayGroup);

  selectedMarker = new THREE.Mesh(
    new THREE.OctahedronGeometry(0.08, 0),
    new THREE.MeshBasicMaterial({ color: 0xf43f5e, wireframe: false, depthTest: false, transparent: true, opacity: 0.95 })
  );
  selectedMarker.renderOrder = 999;
  selectedMarker.visible = false;
  scene.add(selectedMarker);

  // Interactive 3D grapple sphere + tether cable
  grappleGroup = new THREE.Group();
  grappleGroup.visible = false;
  grappleSphere = new THREE.Mesh(
    new THREE.SphereGeometry(0.14, 18, 18),
    new THREE.MeshStandardMaterial({
      color: 0xf59e0b,
      emissive: 0xd97706,
      emissiveIntensity: 1.2,
      roughness: 0.25,
    })
  );
  grappleHalo = new THREE.Mesh(
    new THREE.RingGeometry(0.20, 0.25, 32),
    new THREE.MeshBasicMaterial({ color: 0xfde68a, side: THREE.DoubleSide, transparent: true, opacity: 0.85 })
  );
  grappleGroup.add(grappleSphere);
  grappleGroup.add(grappleHalo);
  grappleGroup.position.copy(state.grappleTarget);
  scene.add(grappleGroup);

  const tetherGeo = new THREE.BufferGeometry().setFromPoints([new THREE.Vector3(), new THREE.Vector3()]);
  const tetherMat = new THREE.LineBasicMaterial({ color: 0xfbbf24, linewidth: 2 });
  tetherLine = new THREE.Line(tetherGeo, tetherMat);
  tetherLine.visible = false;
  scene.add(tetherLine);

  raycaster = new THREE.Raycaster();
  pointerNdc = new THREE.Vector2();
  dragPlane = new THREE.Plane();
  dragOffset = new THREE.Vector3();

  setupPointerEvents(canvas);
  window.addEventListener('resize', handleResize);
  document.getElementById('overlay-retry')?.addEventListener('click', () => location.reload());

  clock = new THREE.Clock();
  window.__riglabLoaded = true;
  setOverlay(false);
  log('INFO', 'ENGINE', 'Three.js r170 inicializado · GLTFLoader y GLTFExporter listos');

  loadDemo('demo_skinned');
  if (bridge && bridge.onReady) bridge.onReady();
  animate();
}

function setupPointerEvents(canvas) {
  const updateNdc = (ev) => {
    const rect = canvas.getBoundingClientRect();
    pointerNdc.x = ((ev.clientX - rect.left) / rect.width) * 2 - 1;
    pointerNdc.y = -((ev.clientY - rect.top) / rect.height) * 2 + 1;
  };

  canvas.addEventListener('pointerdown', (ev) => {
    if (!grappleGroup.visible) return;
    updateNdc(ev);
    raycaster.setFromCamera(pointerNdc, camera);
    const hit = raycaster.intersectObject(grappleSphere, true);
    if (hit.length > 0) {
      state.isDraggingGrapple = true;
      controls.enabled = false;
      const camDir = new THREE.Vector3();
      camera.getWorldDirection(camDir);
      dragPlane.setFromNormalAndCoplanarPoint(camDir.negate(), grappleGroup.position);
      const intersectPt = new THREE.Vector3();
      raycaster.ray.intersectPlane(dragPlane, intersectPt);
      dragOffset.copy(grappleGroup.position).sub(intersectPt);
      canvas.setPointerCapture(ev.pointerId);
      log('EVENT', 'GRAPPLE', 'GRAPPLE_ATTACH · Ajustando objetivo 3D');
    }
  });

  canvas.addEventListener('pointermove', (ev) => {
    if (!state.isDraggingGrapple) return;
    updateNdc(ev);
    raycaster.setFromCamera(pointerNdc, camera);
    const intersectPt = new THREE.Vector3();
    if (raycaster.ray.intersectPlane(dragPlane, intersectPt)) {
      intersectPt.add(dragOffset);
      intersectPt.x = Math.max(-4.0, Math.min(4.0, intersectPt.x));
      intersectPt.y = Math.max(0.25, Math.min(4.5, intersectPt.y));
      intersectPt.z = Math.max(-4.0, Math.min(4.0, intersectPt.z));
      state.grappleTarget.copy(intersectPt);
      grappleGroup.position.copy(intersectPt);
      if (bridge && bridge.onGrappleTargetChanged) {
        bridge.onGrappleTargetChanged(
          Number(intersectPt.x.toFixed(2)),
          Number(intersectPt.y.toFixed(2)),
          Number(intersectPt.z.toFixed(2))
        );
      }
    }
  });

  const endDrag = () => {
    if (state.isDraggingGrapple) {
      state.isDraggingGrapple = false;
      controls.enabled = true;
      log(
        'EVENT',
        'GRAPPLE',
        `GRAPPLE_RELEASE · Nuevo anclaje (${state.grappleTarget.x.toFixed(2)}, ${state.grappleTarget.y.toFixed(2)}, ${state.grappleTarget.z.toFixed(2)})`
      );
    }
  };
  canvas.addEventListener('pointerup', endDrag);
  canvas.addEventListener('pointercancel', endDrag);
}

function handleResize() {
  if (!renderer || !camera) return;
  const w = window.innerWidth || 360;
  const h = window.innerHeight || 400;
  camera.aspect = w / h;
  camera.updateProjectionMatrix();
  renderer.setSize(w, h);
}

function clearCurrentModel() {
  if (state.currentRoot) {
    scene.remove(state.currentRoot);
    state.currentRoot = null;
  }
  if (state.virtualRig) {
    scene.remove(state.virtualRig.group);
    state.virtualRig = null;
  }
  if (bboxHelper) {
    scene.remove(bboxHelper);
    bboxHelper = null;
  }
  if (state.mixer) {
    state.mixer.stopAllAction();
    state.mixer = null;
  }
  state.activeClipAction = null;
  state.nodeMap.clear();
  state.bones = [];
  clearBoneOverlay();
}

function attachModel(root, animations, modelName, autoMap = true) {
  clearCurrentModel();

  state.modelName = modelName;
  state.currentRoot = root;
  state.animations = animations || [];

  // Normalize position so feet sit cleanly on y = 0
  const rawBox = new THREE.Box3().setFromObject(root);
  if (!rawBox.isEmpty()) {
    const center = new THREE.Vector3();
    rawBox.getCenter(center);
    root.position.x -= center.x;
    root.position.z -= center.z;
    root.position.y -= rawBox.min.y;
  }

  scene.add(root);
  root.updateMatrixWorld(true);

  const info = inspectModel(root, animations, modelName);
  state.inspector = info;
  state.hasSkins = info.hasSkins;
  state.skinsCount = info.skinCount;

  // Build lookup map
  root.traverse((obj) => {
    if (obj.name && !state.nodeMap.has(obj.name)) {
      state.nodeMap.set(obj.name, obj);
    }
    if (obj.isBone) state.bones.push(obj);
  });

  animator.captureRestPose(root);

  if (state.animations.length > 0) {
    state.mixer = new THREE.AnimationMixer(root);
    state.selectedClipName = state.animations[0].name;
  } else {
    state.selectedClipName = '';
    if (state.sourceMode === 'clip') state.sourceMode = 'procedural';
  }

  // Only suggest mapping initially so we never overwrite explicit manual tweaks
  if (autoMap) {
    const names = info.nodes.map((n) => n.name).filter((n) => n && n.length > 0);
    state.mapping = suggestRigMapping(names);
  } else {
    state.mapping = createEmptyMapping();
  }

  bboxHelper = new THREE.Box3Helper(new THREE.Box3().setFromObject(root), 0x38bdf8);
  bboxHelper.visible = state.overlays.bbox;
  scene.add(bboxHelper);

  applyWireframe(state.overlays.wireframe);
  frameCameraToObject(root);
  rebuildBoneOverlay();
  updateHud();

  if (!info.hasSkins) {
    log('WARN', 'INSPECT', `Modelo "${modelName}" sin skin/huesos. Modo Pivotes/Nodos disponible.`);
  } else {
    log('INFO', 'INSPECT', `Cargado "${modelName}" · ${info.boneCount} huesos · ${info.triangles} tris · ${info.animationCount} clips`);
  }

  if (bridge && bridge.onModelInspected) {
    bridge.onModelInspected(JSON.stringify({ inspector: info, mapping: state.mapping }));
  }
}

function inspectModel(root, animations, modelName) {
  let triangles = 0;
  let vertices = 0;
  let meshCount = 0;
  let skinCount = 0;
  const matSet = new Map();
  const bonesList = [];
  const nodesList = [];
  const seenNames = new Set();

  const walk = (obj, depth) => {
    const safeName = obj.name || `${obj.type}_${nodesList.length}`;
    if (!obj.name) obj.name = safeName;
    if (!seenNames.has(safeName)) {
      seenNames.add(safeName);
      nodesList.push({
        name: safeName,
        type: obj.type,
        depth,
        isBone: !!obj.isBone,
        isMesh: !!obj.isMesh,
        isSkinned: !!obj.isSkinnedMesh,
        parent: obj.parent ? (obj.parent.name || '') : '',
      });
    }

    if (obj.isBone) {
      bonesList.push({ name: safeName, parent: obj.parent?.name || '', index: bonesList.length });
    }
    if (obj.isMesh && obj.geometry) {
      meshCount++;
      const geo = obj.geometry;
      if (geo.attributes.position) vertices += geo.attributes.position.count;
      triangles += geo.index ? Math.floor(geo.index.count / 3) : Math.floor((geo.attributes.position?.count || 0) / 3);
      if (obj.isSkinnedMesh && obj.skeleton) skinCount++;

      const mats = Array.isArray(obj.material) ? obj.material : [obj.material];
      mats.forEach((m) => {
        if (m && !matSet.has(m.uuid)) {
          matSet.set(m.uuid, m.name || m.type || 'Material');
        }
      });
    }
    obj.children.forEach((ch) => walk(ch, depth + 1));
  };
  walk(root, 0);

  const box = new THREE.Box3().setFromObject(root);
  const size = new THREE.Vector3();
  const center = new THREE.Vector3();
  box.getSize(size);
  box.getCenter(center);

  return {
    modelName,
    hasSkins: skinCount > 0 || bonesList.length > 0,
    skinCount,
    boneCount: bonesList.length,
    meshCount,
    triangles,
    vertices,
    materialCount: matSet.size,
    materials: Array.from(matSet.values()),
    animationCount: (animations || []).length,
    animations: (animations || []).map((a) => ({
      name: a.name || 'UnnamedClip',
      duration: Number(a.duration.toFixed(2)),
      tracks: a.tracks.length,
    })),
    bones: bonesList,
    nodes: nodesList,
    boundingBox: {
      min: [r2(box.min.x), r2(box.min.y), r2(box.min.z)],
      max: [r2(box.max.x), r2(box.max.y), r2(box.max.z)],
      size: [r2(size.x), r2(size.y), r2(size.z)],
      center: [r2(center.x), r2(center.y), r2(center.z)],
    },
  };
}

function r2(n) {
  return Number.isFinite(n) ? Number(n.toFixed(2)) : 0;
}

function frameCameraToObject(obj) {
  const box = new THREE.Box3().setFromObject(obj);
  if (box.isEmpty()) return;
  const size = new THREE.Vector3();
  const center = new THREE.Vector3();
  box.getSize(size);
  box.getCenter(center);
  const maxDim = Math.max(size.x, size.y, size.z, 0.8);
  const dist = maxDim * 2.15;
  controls.target.copy(center);
  camera.position.set(center.x + dist * 0.62, center.y + dist * 0.42, center.z + dist * 0.92);
  controls.update();
}

function clearBoneOverlay() {
  while (boneOverlayGroup.children.length > 0) {
    const ch = boneOverlayGroup.children.pop();
    if (ch.geometry) ch.geometry.dispose();
    if (ch.material) ch.material.dispose();
  }
}

function rebuildBoneOverlay() {
  clearBoneOverlay();
  if (!state.overlays.skeleton) return;

  const targetBones = state.virtualRig ? state.virtualRig.bones : state.bones;
  if (targetBones.length === 0) return;

  // High-visibility joint spheres + bone link line segments (mobile crispness)
  const sphereGeo = new THREE.OctahedronGeometry(0.036, 0);
  const sphereMat = new THREE.MeshBasicMaterial({ color: 0x34d399, depthTest: false, transparent: true, opacity: 0.92 });
  const linkPositions = [];

  for (const b of targetBones) {
    const m = new THREE.Mesh(sphereGeo, sphereMat);
    m.userData.boneRef = b;
    m.renderOrder = 950;
    boneOverlayGroup.add(m);
    if (b.parent && (b.parent.isBone || b.parent === state.virtualRig?.group)) {
      linkPositions.push(0, 0, 0, 0, 0, 0);
    }
  }

  if (linkPositions.length > 0) {
    const lineGeo = new THREE.BufferGeometry();
    lineGeo.setAttribute('position', new THREE.Float32BufferAttribute(linkPositions, 3));
    const lineMat = new THREE.LineBasicMaterial({ color: 0x22d3ee, depthTest: false, transparent: true, opacity: 0.95 });
    const lines = new THREE.LineSegments(lineGeo, lineMat);
    lines.userData.isBoneLines = true;
    lines.renderOrder = 940;
    boneOverlayGroup.add(lines);
  }
}

const _wpA = new THREE.Vector3();
const _wpB = new THREE.Vector3();
function updateBoneOverlayTransforms() {
  if (!state.overlays.skeleton) {
    boneOverlayGroup.visible = false;
    return;
  }
  const targetBones = state.virtualRig ? state.virtualRig.bones : state.bones;
  boneOverlayGroup.visible = targetBones.length > 0;
  if (!boneOverlayGroup.visible) return;

  let lineObj = null;
  for (const ch of boneOverlayGroup.children) {
    if (ch.userData.boneRef) {
      ch.userData.boneRef.getWorldPosition(_wpA);
      ch.position.copy(_wpA);
    } else if (ch.userData.isBoneLines) {
      lineObj = ch;
    }
  }

  if (lineObj) {
    const arr = lineObj.geometry.attributes.position.array;
    let idx = 0;
    for (const b of targetBones) {
      if (b.parent && (b.parent.isBone || b.parent === state.virtualRig?.group)) {
        b.getWorldPosition(_wpA);
        b.parent.getWorldPosition(_wpB);
        arr[idx++] = _wpB.x; arr[idx++] = _wpB.y; arr[idx++] = _wpB.z;
        arr[idx++] = _wpA.x; arr[idx++] = _wpA.y; arr[idx++] = _wpA.z;
      }
    }
    lineObj.geometry.attributes.position.needsUpdate = true;
  }
}

function applyWireframe(enabled) {
  if (!state.currentRoot) return;
  state.currentRoot.traverse((obj) => {
    if (obj.isMesh && obj.material) {
      const mats = Array.isArray(obj.material) ? obj.material : [obj.material];
      mats.forEach((m) => { if (m && 'wireframe' in m) m.wireframe = enabled; });
    }
  });
}

function loadDemo(which) {
  state.fallbackMode = 'pivots';
  if (which === 'demo_modular') {
    const d = buildModularDemoBot();
    attachModel(d.root, d.animations, d.modelName, true);
  } else {
    const d = buildSkinnedDemoBot();
    attachModel(d.root, d.animations, d.modelName, true);
  }
}

function setFallbackMode(mode) {
  state.fallbackMode = mode;
  if (state.virtualRig) {
    scene.remove(state.virtualRig.group);
    state.virtualRig = null;
  }
  if (!state.currentRoot) return;

  if (mode === 'virtual_skeleton') {
    const box = new THREE.Box3().setFromObject(state.currentRoot);
    state.virtualRig = buildVirtualSkeleton(box);
    scene.add(state.virtualRig.group);
    state.virtualRig.bones.forEach((b) => state.nodeMap.set(b.name, b));
    animator.captureRestPose(state.virtualRig.group);
    for (const slot of RIG_SLOTS) {
      state.mapping[slot].nodeName = state.virtualRig.mapping[slot] || '';
    }
    state.overlays.skeleton = true;
    rebuildBoneOverlay();
    log('INFO', 'RIG', 'Esqueleto virtual de prueba generado y enlazado a los 9 slots.');
  } else {
    animator.restoreRestPose(state.currentRoot);
    const names = (state.inspector?.nodes || []).map((n) => n.name);
    state.mapping = suggestRigMapping(names);
    rebuildBoneOverlay();
    log('INFO', 'RIG', 'Modo Pivotes/Nodos activado para animar piezas separadas.');
  }

  if (bridge && bridge.onModelInspected) {
    bridge.onModelInspected(JSON.stringify({ inspector: state.inspector, mapping: state.mapping }));
  }
}

function base64ToArrayBuffer(b64) {
  const binary = atob(b64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes.buffer;
}

function arrayBufferToBase64(buffer) {
  const bytes = new Uint8Array(buffer);
  const chunk = 0x8000;
  let binary = '';
  for (let i = 0; i < bytes.length; i += chunk) {
    binary += String.fromCharCode.apply(null, bytes.subarray(i, i + chunk));
  }
  return btoa(binary);
}

function animate() {
  requestAnimationFrame(animate);
  const dt = Math.min(clock.getDelta(), 0.05);

  const now = performance.now();
  fpsFrames++;
  fpsAccum += now - lastFrameTime;
  lastFrameTime = now;
  if (fpsAccum >= 600) {
    const fps = Math.round((fpsFrames * 1000) / fpsAccum);
    const fpsEl = document.getElementById('hud-fps');
    if (fpsEl) fpsEl.textContent = `${fps} FPS`;
    fpsFrames = 0;
    fpsAccum = 0;
  }

  controls.update();

  // Animate active clip OR procedural engine
  let tetherEnd = null;
  const activeRoot = state.virtualRig ? state.virtualRig.group : state.currentRoot;

  if (state.playing && state.currentRoot) {
    if (state.sourceMode === 'clip' && state.mixer && state.activeClipAction) {
      state.mixer.update(dt * state.animParams.speed);
    } else {
      tetherEnd = animator.update(
        dt,
        activeRoot,
        state.nodeMap,
        state.mapping,
        state.animParams,
        state.grappleTarget
      );
    }
  } else if (state.sourceMode === 'procedural' && state.animParams.mode === 'GRAPPLE' && activeRoot) {
    tetherEnd = animator.update(0, activeRoot, state.nodeMap, state.mapping, state.animParams, state.grappleTarget);
  }

  // Grapple 3D gizmo + cable
  const showGrapple = state.sourceMode === 'procedural' && state.animParams.mode === 'GRAPPLE';
  grappleGroup.visible = showGrapple;
  tetherLine.visible = showGrapple && !!tetherEnd;
  if (showGrapple) {
    grappleGroup.position.copy(state.grappleTarget);
    grappleHalo.lookAt(camera.position);
    const pulse = 1 + Math.sin(now * 0.008) * 0.14;
    grappleHalo.scale.set(pulse, pulse, pulse);
    if (tetherEnd) {
      const posArr = tetherLine.geometry.attributes.position.array;
      posArr[0] = tetherEnd.x; posArr[1] = tetherEnd.y; posArr[2] = tetherEnd.z;
      posArr[3] = state.grappleTarget.x; posArr[4] = state.grappleTarget.y; posArr[5] = state.grappleTarget.z;
      tetherLine.geometry.attributes.position.needsUpdate = true;
    }
  }

  if (bboxHelper && state.currentRoot) {
    bboxHelper.box.setFromObject(state.currentRoot);
    bboxHelper.visible = state.overlays.bbox;
  }

  // Selected bone reticle
  if (state.selectedNodeName && state.nodeMap.has(state.selectedNodeName)) {
    const obj = state.nodeMap.get(state.selectedNodeName);
    obj.getWorldPosition(_wpA);
    selectedMarker.position.copy(_wpA);
    selectedMarker.visible = true;
    selectedMarker.rotation.y += dt * 2.5;
  } else {
    selectedMarker.visible = false;
  }

  updateBoneOverlayTransforms();
  renderer.render(scene, camera);
}

// Public API called from Kotlin via evaluateJavascript
window.RigLab = {
  loadDemo,
  loadGlbBase64(filename, base64) {
    try {
      log('INFO', 'LOADER', `Parseando "${filename}" con GLTFLoader…`);
      const buf = base64ToArrayBuffer(base64);
      gltfLoader.parse(
        buf,
        '',
        (gltf) => {
          attachModel(gltf.scene, gltf.animations || [], filename, false);
        },
        (err) => {
          const msg = err?.message || 'Error al parsear el archivo .glb';
          log('ERROR', 'LOADER', msg);
          if (bridge && bridge.onLoadError) bridge.onLoadError(msg);
        }
      );
    } catch (e) {
      const msg = e?.message || 'Error decodificando archivo .glb';
      log('ERROR', 'LOADER', msg);
      if (bridge && bridge.onLoadError) bridge.onLoadError(msg);
    }
  },
  setFallbackMode,
  setMapping(mappingJson) {
    try {
      state.mapping = JSON.parse(mappingJson);
      animator.restoreRestPose(state.virtualRig ? state.virtualRig.group : state.currentRoot);
      log('INFO', 'RIG', 'Mapeo manual y offsets actualizados en vivo');
    } catch (e) {
      log('ERROR', 'RIG', e.message);
    }
  },
  autoSuggestMapping() {
    const names = state.virtualRig
      ? state.virtualRig.bones.map((b) => b.name)
      : (state.inspector?.nodes || []).map((n) => n.name);
    state.mapping = suggestRigMapping(names);
    log('INFO', 'RIG', 'Auto-sugerencia aplicada sobre los nombres detectados.');
    if (bridge && bridge.onModelInspected) {
      bridge.onModelInspected(JSON.stringify({ inspector: state.inspector, mapping: state.mapping }));
    }
  },
  setAnimationMode(mode) {
    state.sourceMode = 'procedural';
    if (state.mixer) state.mixer.stopAllAction();
    state.animParams.mode = mode;
    animator.setMode(mode);
    updateHud();
  },
  setSourceMode(source) {
    state.sourceMode = source;
    if (source === 'clip' && state.selectedClipName) {
      this.playClip(state.selectedClipName);
    } else if (state.mixer) {
      state.mixer.stopAllAction();
    }
    updateHud();
  },
  playClip(clipName) {
    if (!state.mixer || !state.animations.length) return;
    const clip = state.animations.find((a) => a.name === clipName);
    if (!clip) return;
    state.sourceMode = 'clip';
    state.selectedClipName = clip.name;
    state.mixer.stopAllAction();
    state.activeClipAction = state.mixer.clipAction(clip);
    state.activeClipAction.reset().play();
    log('EVENT', 'CLIP', `Reproduciendo clip embebido "${clip.name}" (${clip.duration.toFixed(2)}s)`);
    updateHud();
  },
  setAnimParams(speed, amplitude, lean) {
    state.animParams.speed = speed;
    state.animParams.amplitude = amplitude;
    state.animParams.lean = lean;
  },
  setPlaying(playing) {
    state.playing = !!playing;
    log('INFO', 'PLAY', playing ? 'Animación reanudada' : 'Animación en pausa');
  },
  resetPose() {
    animator.restoreRestPose(state.currentRoot);
    if (state.virtualRig) animator.restoreRestPose(state.virtualRig.group);
    if (state.mixer) state.mixer.stopAllAction();
    log('INFO', 'RIG', 'Pose restaurada a bind/rest pose');
  },
  resetCamera() {
    if (state.currentRoot) frameCameraToObject(state.currentRoot);
    log('INFO', 'CAM', 'Cámara orbital centrada');
  },
  setGrappleTarget(x, y, z) {
    state.grappleTarget.set(x, y, z);
    grappleGroup.position.set(x, y, z);
  },
  setOverlay(key, enabled) {
    state.overlays[key] = !!enabled;
    if (key === 'grid') gridHelper.visible = !!enabled;
    if (key === 'axes') axesHelper.visible = !!enabled;
    if (key === 'bbox' && bboxHelper) bboxHelper.visible = !!enabled;
    if (key === 'wireframe') applyWireframe(!!enabled);
    if (key === 'skeleton') rebuildBoneOverlay();
  },
  selectNode(name) {
    state.selectedNodeName = name || '';
    if (name) log('INFO', 'NODE', `Seleccionado nodo/hueso: "${name}"`);
  },
  exportJson() {
    const payload = {
      generator: 'RigLab 3D (Three.js)',
      modelName: state.modelName,
      exportedAt: new Date().toISOString(),
      hasSkins: state.hasSkins,
      fallbackMode: state.fallbackMode,
      metrics: {
        triangles: state.inspector?.triangles || 0,
        vertices: state.inspector?.vertices || 0,
        bones: state.inspector?.boneCount || 0,
        materials: state.inspector?.materialCount || 0,
        boundingBox: state.inspector?.boundingBox || null,
      },
      mapping: state.mapping,
      animation: {
        sourceMode: state.sourceMode,
        ...state.animParams,
        grappleTarget: [r2(state.grappleTarget.x), r2(state.grappleTarget.y), r2(state.grappleTarget.z)],
      },
    };
    const json = JSON.stringify(payload, null, 2);
    const filename = `${(state.modelName || 'rig').replace(/[^a-zA-Z0-9_-]/g, '_')}_riglab.json`;
    log('INFO', 'EXPORT', `JSON generado (${filename})`);
    if (bridge && bridge.onExportJsonReady) bridge.onExportJsonReady(filename, json);
  },
  exportGlb() {
    if (!state.currentRoot) {
      log('ERROR', 'EXPORT', 'No hay modelo cargado para exportar.');
      return;
    }
    const warning = !state.hasSkins
      ? 'El modelo original no tenía skin compatible. Se exporta con jerarquía de nodos/pivotes sin pesos re-pintados.'
      : '';
    if (warning) log('WARN', 'EXPORT', warning);
    log('INFO', 'EXPORT', 'Compilando escena a binario .glb con GLTFExporter…');

    const exportGroup = new THREE.Group();
    exportGroup.name = 'RigLab_Export';
    // Clone or export root temporarily
    const prevParent = state.currentRoot.parent;
    const prevRigParent = state.virtualRig ? state.virtualRig.group.parent : null;

    const targets = [state.currentRoot];
    if (state.virtualRig) targets.push(state.virtualRig.group);

    gltfExporter.parse(
      targets.length === 1 ? targets[0] : targets,
      (result) => {
        if (result instanceof ArrayBuffer) {
          const b64 = arrayBufferToBase64(result);
          const filename = `${(state.modelName || 'model').replace(/[^a-zA-Z0-9_-]/g, '_')}_riglab.glb`;
          log('INFO', 'EXPORT', `GLB exportado: ${(result.byteLength / 1024).toFixed(1)} KB`);
          if (bridge && bridge.onExportGlbReady) {
            bridge.onExportGlbReady(filename, b64, state.hasSkins, warning);
          }
        }
      },
      (err) => {
        const msg = err?.message || 'Error ejecutando GLTFExporter';
        log('ERROR', 'EXPORT', msg);
      },
      { binary: true, animations: state.animations }
    );
    void prevParent; void prevRigParent; void exportGroup;
  },
};

init();
