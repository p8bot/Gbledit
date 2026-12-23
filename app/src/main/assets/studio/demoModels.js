import * as THREE from 'three';

/**
 * Generates a real SkinnedMesh + Skeleton humanoid character ("Vanguard-09")
 * with 11 named bones and 2 embedded AnimationClips so the studio is immediately
 * usable with real skinning, bone visualization, and clip playback.
 */
export function buildSkinnedDemoBot() {
  const root = new THREE.Group();
  root.name = 'Vanguard09_Root';

  const makeBone = (name, x, y, z, parent) => {
    const b = new THREE.Bone();
    b.name = name;
    b.position.set(x, y, z);
    if (parent) parent.add(b);
    return b;
  };

  // Hierarchy matching standard game humanoid rigs
  const hips = makeBone('Hips', 0, 0.96, 0, null);
  const torso = makeBone('Spine_Torso', 0, 0.16, 0, hips);
  const head = makeBone('Head', 0, 0.48, 0, torso);
  const armL = makeBone('UpperArm_L', 0.28, 0.34, 0, torso);
  const handL = makeBone('Hand_L', 0.04, -0.52, 0, armL);
  const armR = makeBone('UpperArm_R', -0.28, 0.34, 0, torso);
  const handR = makeBone('Hand_R', -0.04, -0.52, 0, armR);
  const legL = makeBone('UpperLeg_L', 0.13, -0.04, 0, hips);
  const legR = makeBone('UpperLeg_R', -0.13, -0.04, 0, hips);
  const footL = makeBone('Foot_L', 0, -0.84, 0.05, legL);
  const footR = makeBone('Foot_R', 0, -0.84, 0.05, legR);

  const bones = [hips, torso, head, armL, handL, armR, handR, legL, legR, footL, footR];
  const skeleton = new THREE.Skeleton(bones);

  // Build merged skinned geometry with explicit boneIndex per part
  const parts = [];
  const addPart = (geo, boneIdx, tx, ty, tz, matIdx = 0) => {
    const g = geo.index ? geo.toNonIndexed() : geo.clone();
    g.translate(tx, ty, tz);
    const count = g.attributes.position.count;
    const indices = new Uint16Array(count * 4);
    const weights = new Float32Array(count * 4);
    for (let i = 0; i < count; i++) {
      indices[i * 4] = boneIdx;
      weights[i * 4] = 1.0;
    }
    g.setAttribute('skinIndex', new THREE.Uint16BufferAttribute(indices, 4));
    g.setAttribute('skinWeight', new THREE.Float32BufferAttribute(weights, 4));
    g.userData.matIdx = matIdx;
    parts.push(g);
  };

  // Materials: 0 armor slate, 1 dark joint, 2 glowing cyan visor, 3 amber accent
  const materials = [
    new THREE.MeshStandardMaterial({ color: 0x334155, roughness: 0.42, metalness: 0.65, name: 'Armor_Slate' }),
    new THREE.MeshStandardMaterial({ color: 0x162032, roughness: 0.6, metalness: 0.4, name: 'Undersuit_Dark' }),
    new THREE.MeshStandardMaterial({ color: 0x22d3ee, emissive: 0x0ea5e9, emissiveIntensity: 1.1, roughness: 0.2, metalness: 0.2, name: 'Visor_Cyan' }),
    new THREE.MeshStandardMaterial({ color: 0xf59e0b, emissive: 0xb45309, emissiveIntensity: 0.45, roughness: 0.35, metalness: 0.5, name: 'Core_Amber' }),
  ];

  // Pelvis / Hips (bone 0)
  addPart(new THREE.BoxGeometry(0.32, 0.16, 0.22), 0, 0, 0.96, 0, 1);
  addPart(new THREE.BoxGeometry(0.34, 0.08, 0.24), 0, 0, 0.98, 0, 0);

  // Torso (bone 1)
  addPart(new THREE.BoxGeometry(0.38, 0.40, 0.25), 1, 0, 1.32, 0, 0);
  addPart(new THREE.BoxGeometry(0.14, 0.14, 0.06), 1, 0, 1.36, 0.13, 3);
  addPart(new THREE.BoxGeometry(0.28, 0.18, 0.12), 1, 0, 1.35, -0.15, 1);

  // Head (bone 2)
  addPart(new THREE.BoxGeometry(0.24, 0.24, 0.24), 2, 0, 1.72, 0, 0);
  addPart(new THREE.BoxGeometry(0.20, 0.08, 0.06), 2, 0, 1.73, 0.11, 2);
  addPart(new THREE.CylinderGeometry(0.015, 0.015, 0.14, 8), 2, 0.12, 1.88, -0.04, 2);

  // Left arm (bone 3) + Hand (bone 4)
  addPart(new THREE.BoxGeometry(0.15, 0.15, 0.15), 3, 0.29, 1.47, 0, 0);
  addPart(new THREE.CylinderGeometry(0.055, 0.048, 0.42, 10), 3, 0.30, 1.24, 0, 1);
  addPart(new THREE.BoxGeometry(0.09, 0.13, 0.09), 4, 0.32, 0.94, 0.01, 0);

  // Right arm (bone 5) + Hand (bone 6)
  addPart(new THREE.BoxGeometry(0.15, 0.15, 0.15), 5, -0.29, 1.47, 0, 0);
  addPart(new THREE.CylinderGeometry(0.055, 0.048, 0.42, 10), 5, -0.30, 1.24, 0, 1);
  addPart(new THREE.BoxGeometry(0.09, 0.13, 0.09), 6, -0.32, 0.94, 0.01, 3);

  // Left leg (bone 7) + Foot (bone 9)
  addPart(new THREE.CylinderGeometry(0.075, 0.062, 0.78, 10), 7, 0.13, 0.50, 0, 0);
  addPart(new THREE.BoxGeometry(0.12, 0.10, 0.11), 7, 0.13, 0.52, 0.04, 1);
  addPart(new THREE.BoxGeometry(0.13, 0.09, 0.24), 9, 0.13, 0.045, 0.045, 0);

  // Right leg (bone 8) + Foot (bone 10)
  addPart(new THREE.CylinderGeometry(0.075, 0.062, 0.78, 10), 8, -0.13, 0.50, 0, 0);
  addPart(new THREE.BoxGeometry(0.12, 0.10, 0.11), 8, -0.13, 0.52, 0.04, 1);
  addPart(new THREE.BoxGeometry(0.13, 0.09, 0.24), 10, -0.13, 0.045, 0.045, 0);

  // Merge attributes into a single multi-group SkinnedMesh
  const merged = mergePartGeometries(parts);
  const skinnedMesh = new THREE.SkinnedMesh(merged, materials);
  skinnedMesh.name = 'Vanguard09_Mesh';
  skinnedMesh.castShadow = true;
  skinnedMesh.receiveShadow = true;
  skinnedMesh.add(hips);
  skinnedMesh.bind(skeleton);

  root.add(skinnedMesh);

  // Embedded AnimationClips so "Clips GLB" mode works immediately
  const idleClip = new THREE.AnimationClip('Idle_Native', 2.4, [
    new THREE.VectorKeyframeTrack('Hips.position', [0, 1.2, 2.4], [0, 0.96, 0, 0, 0.99, 0, 0, 0.96, 0]),
    new THREE.QuaternionKeyframeTrack(
      'Spine_Torso.quaternion',
      [0, 1.2, 2.4],
      [
        ...qArr(0, 0, 0),
        ...qArr(0.04, 0, 0),
        ...qArr(0, 0, 0),
      ]
    ),
    new THREE.QuaternionKeyframeTrack(
      'Head.quaternion',
      [0, 0.8, 1.6, 2.4],
      [
        ...qArr(0, 0, 0),
        ...qArr(-0.04, 0.18, 0),
        ...qArr(0.02, -0.14, 0),
        ...qArr(0, 0, 0),
      ]
    ),
  ]);

  const waveClip = new THREE.AnimationClip('Wave_Native', 1.6, [
    new THREE.QuaternionKeyframeTrack(
      'UpperArm_R.quaternion',
      [0, 0.4, 0.8, 1.2, 1.6],
      [
        ...qArr(0, 0, -2.55),
        ...qArr(0, 0, -2.15),
        ...qArr(0, 0, -2.65),
        ...qArr(0, 0, -2.15),
        ...qArr(0, 0, -2.55),
      ]
    ),
    new THREE.QuaternionKeyframeTrack(
      'Spine_Torso.quaternion',
      [0, 0.8, 1.6],
      [...qArr(0, -0.1, 0), ...qArr(0, 0.1, 0), ...qArr(0, -0.1, 0)]
    ),
    new THREE.QuaternionKeyframeTrack(
      'Head.quaternion',
      [0, 0.8, 1.6],
      [...qArr(-0.06, -0.1, 0.05), ...qArr(-0.02, 0.1, -0.05), ...qArr(-0.06, -0.1, 0.05)]
    ),
  ]);

  return { root, animations: [idleClip, waveClip], modelName: 'Vanguard-09 (Skinned)' };
}

/**
 * Generates an unskinned modular robot with separate Group/Mesh pivot nodes
 * to demonstrate no-bone detection, Pivot Mode, and Virtual Skeleton overlay.
 */
export function buildModularDemoBot() {
  const root = new THREE.Group();
  root.name = 'CrateBot_StaticRoot';

  const bodyMat = new THREE.MeshStandardMaterial({ color: 0x475569, roughness: 0.55, metalness: 0.35, name: 'Crate_Steel' });
  const accentMat = new THREE.MeshStandardMaterial({ color: 0xf59e0b, roughness: 0.4, metalness: 0.4, name: 'Hazard_Amber' });
  const eyeMat = new THREE.MeshStandardMaterial({ color: 0x34d399, emissive: 0x10b981, emissiveIntensity: 1.0, name: 'LED_Emerald' });

  const pelvis = new THREE.Group();
  pelvis.name = 'pelvis_node';
  pelvis.position.set(0, 0.88, 0);
  root.add(pelvis);

  const pelvisMesh = new THREE.Mesh(new THREE.BoxGeometry(0.38, 0.16, 0.28), accentMat);
  pelvisMesh.name = 'pelvis_mesh';
  pelvisMesh.castShadow = true;
  pelvis.add(pelvisMesh);

  const torso = new THREE.Group();
  torso.name = 'torso_box';
  torso.position.set(0, 0.18, 0);
  pelvis.add(torso);

  const torsoMesh = new THREE.Mesh(new THREE.BoxGeometry(0.46, 0.44, 0.34), bodyMat);
  torsoMesh.name = 'torso_chassis';
  torsoMesh.position.set(0, 0.22, 0);
  torsoMesh.castShadow = true;
  torso.add(torsoMesh);

  const head = new THREE.Group();
  head.name = 'head_unit';
  head.position.set(0, 0.48, 0);
  torso.add(head);

  const headMesh = new THREE.Mesh(new THREE.BoxGeometry(0.32, 0.26, 0.28), accentMat);
  headMesh.position.set(0, 0.14, 0);
  headMesh.castShadow = true;
  head.add(headMesh);

  const visor = new THREE.Mesh(new THREE.BoxGeometry(0.24, 0.08, 0.05), eyeMat);
  visor.position.set(0, 0.15, 0.14);
  head.add(visor);

  const armL = new THREE.Group();
  armL.name = 'arm_left_pivot';
  armL.position.set(0.31, 0.36, 0);
  torso.add(armL);
  const armLMesh = new THREE.Mesh(new THREE.BoxGeometry(0.14, 0.42, 0.14), bodyMat);
  armLMesh.position.set(0, -0.20, 0);
  armLMesh.castShadow = true;
  armL.add(armLMesh);

  const handL = new THREE.Group();
  handL.name = 'hand_left_claw';
  handL.position.set(0, -0.44, 0);
  armL.add(handL);
  const handLMesh = new THREE.Mesh(new THREE.BoxGeometry(0.13, 0.13, 0.16), accentMat);
  handLMesh.position.set(0, -0.05, 0.02);
  handLMesh.castShadow = true;
  handL.add(handLMesh);

  const armR = new THREE.Group();
  armR.name = 'arm_right_pivot';
  armR.position.set(-0.31, 0.36, 0);
  torso.add(armR);
  const armRMesh = new THREE.Mesh(new THREE.BoxGeometry(0.14, 0.42, 0.14), bodyMat);
  armRMesh.position.set(0, -0.20, 0);
  armRMesh.castShadow = true;
  armR.add(armRMesh);

  const handR = new THREE.Group();
  handR.name = 'hand_right_claw';
  handR.position.set(0, -0.44, 0);
  armR.add(handR);
  const handRMesh = new THREE.Mesh(new THREE.BoxGeometry(0.13, 0.13, 0.16), eyeMat);
  handRMesh.position.set(0, -0.05, 0.02);
  handRMesh.castShadow = true;
  handR.add(handRMesh);

  const legL = new THREE.Group();
  legL.name = 'leg_left_pillar';
  legL.position.set(0.15, -0.08, 0);
  pelvis.add(legL);
  const legLMesh = new THREE.Mesh(new THREE.BoxGeometry(0.15, 0.72, 0.17), bodyMat);
  legLMesh.position.set(0, -0.40, 0);
  legLMesh.castShadow = true;
  legL.add(legLMesh);

  const legR = new THREE.Group();
  legR.name = 'leg_right_pillar';
  legR.position.set(-0.15, -0.08, 0);
  pelvis.add(legR);
  const legRMesh = new THREE.Mesh(new THREE.BoxGeometry(0.15, 0.72, 0.17), bodyMat);
  legRMesh.position.set(0, -0.40, 0);
  legRMesh.castShadow = true;
  legR.add(legRMesh);

  return { root, animations: [], modelName: 'CrateBot (Sin Skin)' };
}

/**
 * Generates a virtual test rig of THREE.Bones scaled proportionally to a model's Box3
 * for static / unskinned meshes so developers can visualize and animate a test skeleton.
 */
export function buildVirtualSkeleton(box) {
  const size = new THREE.Vector3();
  const center = new THREE.Vector3();
  box.getSize(size);
  box.getCenter(center);

  const h = Math.max(size.y, 1.0);
  const w = Math.max(size.x * 0.42, h * 0.18);

  const group = new THREE.Group();
  group.name = 'VirtualRig_Root';

  const make = (name, x, y, z, parent) => {
    const b = new THREE.Bone();
    b.name = name;
    b.position.set(x, y, z);
    if (parent) parent.add(b);
    return b;
  };

  const hips = make('vRig_Hips', center.x, box.min.y + h * 0.50, center.z, null);
  const torso = make('vRig_Torso', 0, h * 0.12, 0, hips);
  const head = make('vRig_Head', 0, h * 0.25, 0, torso);
  const armL = make('vRig_Arm_L', w * 0.72, h * 0.18, 0, torso);
  const handL = make('vRig_Hand_L', w * 0.08, -h * 0.26, 0, armL);
  const armR = make('vRig_Arm_R', -w * 0.72, h * 0.18, 0, torso);
  const handR = make('vRig_Hand_R', -w * 0.08, -h * 0.26, 0, armR);
  const legL = make('vRig_Leg_L', w * 0.34, -h * 0.04, 0, hips);
  const legR = make('vRig_Leg_R', -w * 0.34, -h * 0.04, 0, hips);

  group.add(hips);
  const bones = [hips, torso, head, armL, handL, armR, handR, legL, legR];
  const mapping = {
    root: 'vRig_Hips',
    torso: 'vRig_Torso',
    head: 'vRig_Head',
    arm_L: 'vRig_Arm_L',
    hand_L: 'vRig_Hand_L',
    arm_R: 'vRig_Arm_R',
    hand_R: 'vRig_Hand_R',
    leg_L: 'vRig_Leg_L',
    leg_R: 'vRig_Leg_R',
  };
  return { group, bones, mapping };
}

function qArr(x, y, z) {
  const q = new THREE.Quaternion().setFromEuler(new THREE.Euler(x, y, z, 'XYZ'));
  return [q.x, q.y, q.z, q.w];
}

function mergePartGeometries(geometries) {
  let totalVerts = 0;
  for (const g of geometries) totalVerts += g.attributes.position.count;

  const pos = new Float32Array(totalVerts * 3);
  const norm = new Float32Array(totalVerts * 3);
  const uv = new Float32Array(totalVerts * 2);
  const skinIdx = new Uint16Array(totalVerts * 4);
  const skinWt = new Float32Array(totalVerts * 4);

  const out = new THREE.BufferGeometry();
  let offset = 0;
  for (const g of geometries) {
    const count = g.attributes.position.count;
    pos.set(g.attributes.position.array, offset * 3);
    norm.set(g.attributes.normal.array, offset * 3);
    if (g.attributes.uv) {
      uv.set(g.attributes.uv.array, offset * 2);
    }
    skinIdx.set(g.attributes.skinIndex.array, offset * 4);
    skinWt.set(g.attributes.skinWeight.array, offset * 4);
    out.addGroup(offset, count, g.userData.matIdx || 0);
    offset += count;
    g.dispose();
  }

  out.setAttribute('position', new THREE.BufferAttribute(pos, 3));
  out.setAttribute('normal', new THREE.BufferAttribute(norm, 3));
  out.setAttribute('uv', new THREE.BufferAttribute(uv, 2));
  out.setAttribute('skinIndex', new THREE.Uint16BufferAttribute(skinIdx, 4));
  out.setAttribute('skinWeight', new THREE.Float32BufferAttribute(skinWt, 4));
  return out;
}
