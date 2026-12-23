import * as THREE from 'three';

const DEG2RAD = Math.PI / 180;

export const RIG_SLOTS = [
  'root', 'head', 'torso',
  'arm_L', 'hand_L',
  'arm_R', 'hand_R',
  'leg_L', 'leg_R',
];

export function createEmptyMapping() {
  const m = {};
  for (const slot of RIG_SLOTS) {
    m[slot] = {
      nodeName: '',
      rotOffset: [0, 0, 0],
      posOffset: [0, 0, 0],
      axisSign: [1, 1, 1],
    };
  }
  return m;
}

/**
 * Computes light-weight auto-suggestions based on common bone/node naming conventions.
 * Invoked only on explicit user action or initial built-in demo load.
 */
export function suggestRigMapping(nodeNames) {
  const mapping = createEmptyMapping();
  const patterns = {
    root: [/^hips$/i, /hip/i, /pelvis/i, /root/i, /vRig_Hips/i],
    head: [/^head$/i, /head_unit/i, /cranium/i, /vRig_Head/i],
    torso: [/spine/i, /torso/i, /chest/i, /upperbody/i, /vRig_Torso/i],
    arm_L: [/upperarm.*l/i, /arm_left/i, /arm.*_l$/i, /l_.*arm/i, /left.*arm/i, /vRig_Arm_L/i],
    hand_L: [/hand.*l/i, /hand_left/i, /claw.*l/i, /wrist.*l/i, /vRig_Hand_L/i],
    arm_R: [/upperarm.*r/i, /arm_right/i, /arm.*_r$/i, /r_.*arm/i, /right.*arm/i, /vRig_Arm_R/i],
    hand_R: [/hand.*r/i, /hand_right/i, /claw.*r/i, /wrist.*r/i, /vRig_Hand_R/i],
    leg_L: [/upperleg.*l/i, /leg_left/i, /thigh.*l/i, /leg.*_l$/i, /left.*leg/i, /vRig_Leg_L/i],
    leg_R: [/upperleg.*r/i, /leg_right/i, /thigh.*r/i, /leg.*_r$/i, /right.*leg/i, /vRig_Leg_R/i],
  };

  for (const slot of RIG_SLOTS) {
    const regexList = patterns[slot];
    for (const rx of regexList) {
      const found = nodeNames.find((n) => rx.test(n));
      if (found) {
        mapping[slot].nodeName = found;
        break;
      }
    }
  }
  return mapping;
}

/**
 * Procedural animation engine driving 8 game-ready locomotion/action states
 * plus real-time 3D grapple arm aiming & stretching, emitting console events.
 */
export class ProceduralAnimator {
  constructor(onEvent) {
    this.onEvent = onEvent;
    this.restPoses = new Map();
    this.phase = 0;
    this.lastEventBucket = {};
    this.currentMode = 'IDLE';

    // Temp math objects reused per frame (zero GC pressure)
    this._q = new THREE.Quaternion();
    this._e = new THREE.Euler(0, 0, 0, 'XYZ');
    this._worldArm = new THREE.Vector3();
    this._worldHand = new THREE.Vector3();
    this._dirWorld = new THREE.Vector3();
    this._dirLocal = new THREE.Vector3();
    this._down = new THREE.Vector3(0, -1, 0);
    this._parentQuat = new THREE.Quaternion();
    this._aimQuat = new THREE.Quaternion();
  }

  captureRestPose(root) {
    this.restPoses.clear();
    if (!root) return;
    root.traverse((obj) => {
      if (obj.name) {
        this.restPoses.set(obj.uuid, {
          pos: obj.position.clone(),
          quat: obj.quaternion.clone(),
          scale: obj.scale.clone(),
        });
      }
    });
  }

  restoreRestPose(root) {
    if (!root) return;
    root.traverse((obj) => {
      const rest = this.restPoses.get(obj.uuid);
      if (rest) {
        obj.position.copy(rest.pos);
        obj.quaternion.copy(rest.quat);
        obj.scale.copy(rest.scale);
      }
    });
  }

  setMode(mode) {
    if (this.currentMode !== mode) {
      this.currentMode = mode;
      this.phase = 0;
      this.lastEventBucket = {};
      if (mode === 'SLIDE') this.onEvent('EVENT', 'SLIDE', 'SLIDE_START · Centro de gravedad descendido');
      if (mode === 'JUMP') this.onEvent('EVENT', 'JUMP', 'JUMP_LAUNCH · Impulso vertical iniciado');
      if (mode === 'FALL') this.onEvent('EVENT', 'FALL', 'FALL_WIND · Estado aéreo sin soporte');
      if (mode === 'GRAPPLE') this.onEvent('EVENT', 'GRAPPLE', 'GRAPPLE_FIRE · Cable enlazado al objetivo 3D');
    }
  }

  _emitOnce(key, bucket, level, tag, msg) {
    if (this.lastEventBucket[key] !== bucket) {
      this.lastEventBucket[key] = bucket;
      this.onEvent(level, tag, msg);
    }
  }

  applySlot(nodeMap, mapping, slot, rx, ry, rz, px = 0, py = 0, pz = 0, sx = 1, sy = 1, sz = 1) {
    const cfg = mapping[slot];
    if (!cfg || !cfg.nodeName) return null;
    const obj = nodeMap.get(cfg.nodeName);
    if (!obj) return null;
    const rest = this.restPoses.get(obj.uuid);
    if (!rest) return obj;

    const sign = cfg.axisSign || [1, 1, 1];
    const rOff = cfg.rotOffset || [0, 0, 0];
    const pOff = cfg.posOffset || [0, 0, 0];

    this._e.set(
      rx * sign[0] + rOff[0] * DEG2RAD,
      ry * sign[1] + rOff[1] * DEG2RAD,
      rz * sign[2] + rOff[2] * DEG2RAD,
      'XYZ'
    );
    this._q.setFromEuler(this._e);
    obj.quaternion.copy(rest.quat).multiply(this._q);
    obj.position.set(
      rest.pos.x + px + pOff[0],
      rest.pos.y + py + pOff[1],
      rest.pos.z + pz + pOff[2]
    );
    obj.scale.set(rest.scale.x * sx, rest.scale.y * sy, rest.scale.z * sz);
    return obj;
  }

  update(dt, root, nodeMap, mapping, params, grappleTargetPos) {
    if (!root) return null;
    this.restoreRestPose(root);

    const speed = params.speed ?? 1.0;
    const amp = params.amplitude ?? 1.0;
    const lean = (params.lean ?? 0.0) * DEG2RAD;
    const mode = params.mode || 'IDLE';

    this.phase += dt * speed;
    const t = this.phase;

    let tetherEnd = null;

    switch (mode) {
      case 'IDLE': {
        const s = Math.sin(t * 2.1);
        const s2 = Math.sin(t * 1.05);
        this.applySlot(nodeMap, mapping, 'root', 0, 0, 0, 0, s * 0.025 * amp, 0);
        this.applySlot(nodeMap, mapping, 'torso', lean + s * 0.04 * amp, s2 * 0.05 * amp, 0, 0, 0, 0, 1 + s * 0.015 * amp, 1, 1 + s * 0.015 * amp);
        this.applySlot(nodeMap, mapping, 'head', -s * 0.04 * amp, s2 * 0.14 * amp, 0);
        this.applySlot(nodeMap, mapping, 'arm_L', s * 0.06 * amp, 0, 0.08 + Math.abs(s) * 0.04 * amp);
        this.applySlot(nodeMap, mapping, 'hand_L', -0.1, 0, 0);
        this.applySlot(nodeMap, mapping, 'arm_R', -s * 0.06 * amp, 0, -0.08 - Math.abs(s) * 0.04 * amp);
        this.applySlot(nodeMap, mapping, 'hand_R', -0.1, 0, 0);
        this.applySlot(nodeMap, mapping, 'leg_L', 0, 0, 0.02);
        this.applySlot(nodeMap, mapping, 'leg_R', 0, 0, -0.02);

        if (s > 0.96) this._emitOnce('breath', Math.floor(t / 3.0), 'EVENT', 'IDLE', 'BREATH_PEAK · Ciclo respiratorio completo');
        break;
      }

      case 'WALK': {
        const w = t * 5.2;
        const swing = Math.sin(w) * amp;
        const bob = Math.abs(Math.cos(w)) * 0.055 * amp;
        this.applySlot(nodeMap, mapping, 'root', 0, swing * 0.08, 0, 0, bob - 0.02, 0);
        this.applySlot(nodeMap, mapping, 'torso', lean + 0.08, -swing * 0.16, 0);
        this.applySlot(nodeMap, mapping, 'head', -0.04, swing * 0.10, 0);
        this.applySlot(nodeMap, mapping, 'arm_L', -swing * 0.65, 0, 0.07);
        this.applySlot(nodeMap, mapping, 'hand_L', -0.25 - Math.max(0, swing) * 0.3, 0, 0);
        this.applySlot(nodeMap, mapping, 'arm_R', swing * 0.65, 0, -0.07);
        this.applySlot(nodeMap, mapping, 'hand_R', -0.25 - Math.max(0, -swing) * 0.3, 0, 0);
        this.applySlot(nodeMap, mapping, 'leg_L', swing * 0.72, 0, 0);
        this.applySlot(nodeMap, mapping, 'leg_R', -swing * 0.72, 0, 0);

        const stepIdx = Math.floor(w / Math.PI);
        if (Math.abs(Math.cos(w)) > 0.92) {
          this._emitOnce(
            'walk_step',
            stepIdx,
            'EVENT',
            'WALK',
            stepIdx % 2 === 0 ? 'FOOTSTEP_L · Contacto pie izquierdo' : 'FOOTSTEP_R · Contacto pie derecho'
          );
        }
        break;
      }

      case 'SPRINT': {
        const w = t * 9.5;
        const swing = Math.sin(w) * amp;
        const bob = Math.abs(Math.cos(w)) * 0.10 * amp;
        this.applySlot(nodeMap, mapping, 'root', 0.12, swing * 0.12, 0, 0, bob - 0.04, 0);
        this.applySlot(nodeMap, mapping, 'torso', lean + 0.34, -swing * 0.24, 0);
        this.applySlot(nodeMap, mapping, 'head', -0.28, swing * 0.14, 0);
        this.applySlot(nodeMap, mapping, 'arm_L', -swing * 1.15 - 0.15, 0, 0.16);
        this.applySlot(nodeMap, mapping, 'hand_L', -0.65, 0, 0);
        this.applySlot(nodeMap, mapping, 'arm_R', swing * 1.15 - 0.15, 0, -0.16);
        this.applySlot(nodeMap, mapping, 'hand_R', -0.65, 0, 0);
        this.applySlot(nodeMap, mapping, 'leg_L', swing * 1.12, 0, 0);
        this.applySlot(nodeMap, mapping, 'leg_R', -swing * 1.12, 0, 0);

        const stepIdx = Math.floor(w / Math.PI);
        if (Math.abs(Math.cos(w)) > 0.90) {
          this._emitOnce(
            'sprint_step',
            stepIdx,
            'EVENT',
            'SPRINT',
            stepIdx % 2 === 0 ? 'FOOTSTEP_L · Impacto rápido (Sprint)' : 'FOOTSTEP_R · Impacto rápido (Sprint)'
          );
        }
        break;
      }

      case 'SLIDE': {
        const vib = Math.sin(t * 22) * 0.015 * amp;
        this.applySlot(nodeMap, mapping, 'root', -0.35, 0.15, 0, 0, -0.36 * amp + vib, 0);
        this.applySlot(nodeMap, mapping, 'torso', lean - 0.62, -0.18, 0.08);
        this.applySlot(nodeMap, mapping, 'head', 0.45, 0.12, -0.05);
        this.applySlot(nodeMap, mapping, 'arm_L', 0.75, 0, 0.48);
        this.applySlot(nodeMap, mapping, 'arm_R', -0.35, 0, -0.58);
        this.applySlot(nodeMap, mapping, 'leg_L', -1.05 * amp, 0, 0.08);
        this.applySlot(nodeMap, mapping, 'leg_R', 0.68 * amp, 0, -0.22);

        this._emitOnce('slide_spark', Math.floor(t * 2.2), 'EVENT', 'SLIDE', 'SLIDE_SPARK · Fricción en suelo detectada');
        break;
      }

      case 'JUMP': {
        const cycle = (t * 0.85) % 1.0;
        let lift = 0;
        let crouch = 0;
        if (cycle < 0.18) {
          crouch = Math.sin((cycle / 0.18) * Math.PI) * 0.24 * amp;
          this._emitOnce('jmp_launch', Math.floor(t * 0.85), 'EVENT', 'JUMP', 'JUMP_LAUNCH · Despegue de impulso');
        } else {
          const p = (cycle - 0.18) / 0.82;
          lift = Math.sin(p * Math.PI) * 0.68 * amp;
          if (p > 0.45 && p < 0.56) {
            this._emitOnce('jmp_apex', Math.floor(t * 0.85), 'EVENT', 'JUMP', 'APEX · Punto más alto del salto');
          }
        }
        const tucked = Math.min(1, lift * 1.4);
        this.applySlot(nodeMap, mapping, 'root', 0.08 * tucked, 0, 0, 0, lift - crouch, 0);
        this.applySlot(nodeMap, mapping, 'torso', lean + 0.18 * tucked + crouch, 0, 0);
        this.applySlot(nodeMap, mapping, 'head', -0.15 * tucked, 0, 0);
        this.applySlot(nodeMap, mapping, 'arm_L', -1.35 * tucked, 0, 0.35 * tucked + 0.08);
        this.applySlot(nodeMap, mapping, 'arm_R', -1.35 * tucked, 0, -0.35 * tucked - 0.08);
        this.applySlot(nodeMap, mapping, 'leg_L', -0.78 * tucked + crouch * 1.8, 0, 0);
        this.applySlot(nodeMap, mapping, 'leg_R', 0.35 * tucked + crouch * 1.8, 0, 0);
        break;
      }

      case 'FALL': {
        const flail = Math.sin(t * 6.5) * amp;
        const bob = Math.sin(t * 3.2) * 0.06 * amp;
        this.applySlot(nodeMap, mapping, 'root', 0.16, Math.sin(t * 1.5) * 0.08, 0, 0, 0.32 + bob, 0);
        this.applySlot(nodeMap, mapping, 'torso', lean - 0.18, 0, flail * 0.06);
        this.applySlot(nodeMap, mapping, 'head', 0.25, flail * 0.08, 0);
        this.applySlot(nodeMap, mapping, 'arm_L', -2.1 + flail * 0.25, 0, 0.55 + flail * 0.12);
        this.applySlot(nodeMap, mapping, 'arm_R', -2.1 - flail * 0.25, 0, -0.55 + flail * 0.12);
        this.applySlot(nodeMap, mapping, 'leg_L', 0.45 + flail * 0.18, 0, 0.14);
        this.applySlot(nodeMap, mapping, 'leg_R', -0.35 - flail * 0.18, 0, -0.14);

        this._emitOnce('fall_wind', Math.floor(t * 1.2), 'EVENT', 'FALL', 'FALL_WIND · Velocidad terminal simulada');
        break;
      }

      case 'LAND': {
        const cycle = (t * 0.78) % 1.0;
        const impact = cycle < 0.28 ? Math.sin((cycle / 0.28) * Math.PI * 0.5) : Math.max(0, 1 - (cycle - 0.28) / 0.55);
        const drop = impact * 0.32 * amp;
        this.applySlot(nodeMap, mapping, 'root', impact * 0.22, 0, 0, 0, -drop, 0);
        this.applySlot(nodeMap, mapping, 'torso', lean + impact * 0.48, 0, 0);
        this.applySlot(nodeMap, mapping, 'head', -impact * 0.32, 0, 0);
        this.applySlot(nodeMap, mapping, 'arm_L', -0.35 * impact, 0, 0.65 * impact + 0.08);
        this.applySlot(nodeMap, mapping, 'arm_R', -0.35 * impact, 0, -0.65 * impact - 0.08);
        this.applySlot(nodeMap, mapping, 'leg_L', -0.78 * impact, 0, 0.08);
        this.applySlot(nodeMap, mapping, 'leg_R', -0.78 * impact, 0, -0.08);

        if (cycle > 0.04 && cycle < 0.2) {
          this._emitOnce('land_imp', Math.floor(t * 0.78), 'EVENT', 'LAND', 'LAND_IMPACT · Absorción de impacto en rodillas');
        }
        break;
      }

      case 'GRAPPLE': {
        const swing = Math.sin(t * 2.8) * 0.08 * amp;
        this.applySlot(nodeMap, mapping, 'root', 0.12 + swing, -0.18, 0.05, 0, 0.24 + Math.cos(t * 2.8) * 0.05 * amp, 0);
        this.applySlot(nodeMap, mapping, 'torso', lean + 0.15, -0.25, 0.05);
        this.applySlot(nodeMap, mapping, 'head', -0.22, -0.32, 0);
        this.applySlot(nodeMap, mapping, 'arm_L', 0.35, 0, 0.38);
        this.applySlot(nodeMap, mapping, 'leg_L', -0.68 + swing, 0, 0.08);
        this.applySlot(nodeMap, mapping, 'leg_R', 0.45 - swing, 0, -0.08);

        // Aim & stretch right arm directly toward the 3D draggable grapple target
        root.updateMatrixWorld(true);
        const armObj = this.applySlot(nodeMap, mapping, 'arm_R', 0, 0, 0);
        if (armObj && grappleTargetPos) {
          armObj.getWorldPosition(this._worldArm);
          this._dirWorld.subVectors(grappleTargetPos, this._worldArm);
          const dist = Math.max(0.001, this._dirWorld.length());
          this._dirWorld.normalize();

          if (armObj.parent) {
            armObj.parent.getWorldQuaternion(this._parentQuat);
            this._dirLocal.copy(this._dirWorld).applyQuaternion(this._parentQuat.clone().invert()).normalize();
          } else {
            this._dirLocal.copy(this._dirWorld);
          }

          this._aimQuat.setFromUnitVectors(this._down, this._dirLocal);
          const rest = this.restPoses.get(armObj.uuid);
          const cfg = mapping.arm_R;
          const rOff = cfg?.rotOffset || [0, 0, 0];
          this._e.set(rOff[0] * DEG2RAD, rOff[1] * DEG2RAD, rOff[2] * DEG2RAD, 'XYZ');
          this._q.setFromEuler(this._e);
          armObj.quaternion.copy(this._aimQuat).multiply(this._q);

          // Subtle elastic stretch along bone length when pulling hard
          if (rest) {
            const stretch = Math.min(1.55, 1.0 + Math.max(0, dist - 1.0) * 0.16 * amp);
            armObj.scale.set(rest.scale.x, rest.scale.y * stretch, rest.scale.z);
          }

          // Track head toward target slightly
          const headObj = mapping.head?.nodeName ? nodeMap.get(mapping.head.nodeName) : null;
          if (headObj && headObj.parent) {
            headObj.parent.getWorldQuaternion(this._parentQuat);
            const hPos = new THREE.Vector3();
            headObj.getWorldPosition(hPos);
            const lookDir = new THREE.Vector3().subVectors(grappleTargetPos, hPos);
            const yaw = Math.atan2(lookDir.x, lookDir.z);
            const pitch = -Math.atan2(lookDir.y, Math.hypot(lookDir.x, lookDir.z)) * 0.45;
            this._e.set(pitch, Math.max(-0.9, Math.min(0.9, yaw)) * 0.65, 0);
            const hRest = this.restPoses.get(headObj.uuid);
            if (hRest) {
              headObj.quaternion.copy(hRest.quat).multiply(this._q.setFromEuler(this._e));
            }
          }

          root.updateMatrixWorld(true);
          const handObj = mapping.hand_R?.nodeName ? nodeMap.get(mapping.hand_R.nodeName) : null;
          if (handObj) {
            handObj.getWorldPosition(this._worldHand);
            tetherEnd = this._worldHand.clone();
          } else {
            tetherEnd = this._worldArm.clone();
          }
        }
        break;
      }
    }

    return tetherEnd;
  }
}
