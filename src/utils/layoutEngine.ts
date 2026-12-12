import { ControlButtonData, ControlProfile, GlobalSettings, MacroStep } from '../types/controls';
import {
  isPojavControlJson,
  parsePojavControlJson,
  serializeProfileToPojavJson,
} from './pojavJsonCodec';

export function snapToGrid(valuePx: number, gridSizePx: number, enabled: boolean): number {
  if (!enabled || gridSizePx <= 1) return valuePx;
  return Math.round(valuePx / gridSizePx) * gridSizePx;
}

export function clampButtonPosition(
  rawXPx: number,
  rawYPx: number,
  buttonWidthPx: number,
  buttonHeightPx: number,
  canvasWidthPx: number,
  canvasHeightPx: number,
  gridSnapEnabled: boolean,
  gridSizePx: number
): { xFraction: number; yFraction: number } {
  const safeW = Math.max(1, canvasWidthPx);
  const safeH = Math.max(1, canvasHeightPx);
  const maxLeft = Math.max(0, safeW - buttonWidthPx);
  const maxTop = Math.max(0, safeH - buttonHeightPx);

  const clampedX = Math.min(maxLeft, Math.max(0, rawXPx));
  const clampedY = Math.min(maxTop, Math.max(0, rawYPx));

  const snappedX = Math.min(maxLeft, Math.max(0, snapToGrid(clampedX, gridSizePx, gridSnapEnabled)));
  const snappedY = Math.min(maxTop, Math.max(0, snapToGrid(clampedY, gridSizePx, gridSnapEnabled)));

  return {
    xFraction: Number((snappedX / safeW).toFixed(4)),
    yFraction: Number((snappedY / safeH).toFixed(4)),
  };
}

export function hitTestButton(
  buttons: ControlButtonData[],
  pxX: number,
  pxY: number,
  canvasWidthPx: number,
  canvasHeightPx: number
): ControlButtonData | null {
  for (let i = buttons.length - 1; i >= 0; i -= 1) {
    const btn = buttons[i];
    const left = btn.xFraction * canvasWidthPx;
    const top = btn.yFraction * canvasHeightPx;
    const right = left + btn.widthDp;
    const bottom = top + btn.heightDp;
    if (pxX >= left && pxX <= right && pxY >= top && pxY <= bottom) {
      return btn;
    }
  }
  return null;
}

export interface SwipeTransitionResult {
  releasedButton: ControlButtonData | null;
  pressedButton: ControlButtonData | null;
  nextActiveButtonId: string | null;
}

export function resolveSwipeTransition(
  buttons: ControlButtonData[],
  currentActiveButtonId: string | null,
  pointerX: number,
  pointerY: number,
  canvasWidthPx: number,
  canvasHeightPx: number,
  swipeDistancePx: number,
  swipeThresholdDp: number,
  swipeChainActive = false,
  globalSwipeableEnabled = true
): SwipeTransitionResult {
  if (!globalSwipeableEnabled || swipeDistancePx < swipeThresholdDp) {
    return {
      releasedButton: null,
      pressedButton: null,
      nextActiveButtonId: currentActiveButtonId,
    };
  }

  const currentBtn = currentActiveButtonId
    ? buttons.find((b) => b.id === currentActiveButtonId) ?? null
    : null;
  const hitBtn = hitTestButton(buttons, pointerX, pointerY, canvasWidthPx, canvasHeightPx);

  if (!hitBtn) {
    if (currentBtn && (currentBtn.swipeable || swipeChainActive)) {
      return {
        releasedButton: currentBtn.triggerMode === 'momentary' ? currentBtn : null,
        pressedButton: null,
        nextActiveButtonId: null,
      };
    }
    return {
      releasedButton: null,
      pressedButton: null,
      nextActiveButtonId: currentActiveButtonId,
    };
  }

  if (hitBtn.id === currentActiveButtonId || hitBtn.actionType === 'joystick') {
    return {
      releasedButton: null,
      pressedButton: null,
      nextActiveButtonId: currentActiveButtonId,
    };
  }

  const canSwipe = Boolean(swipeChainActive || currentBtn?.swipeable || hitBtn.swipeable);
  if (!canSwipe) {
    return {
      releasedButton: null,
      pressedButton: null,
      nextActiveButtonId: currentActiveButtonId,
    };
  }

  return {
    releasedButton: currentBtn && currentBtn.triggerMode === 'momentary' ? currentBtn : null,
    pressedButton: hitBtn,
    nextActiveButtonId: hitBtn.id,
  };
}

export interface ScheduledMacroEvent {
  atMs: number;
  eventType: 'KEY_DOWN' | 'KEY_UP' | 'MOUSE_DOWN' | 'MOUSE_UP';
  targetType: 'key' | 'mouse_button';
  keyCode: number;
  keyCodeName: string;
  mouseButton: number;
  label: string;
}

export function buildMacroExecutionTimeline(steps: MacroStep[]): ScheduledMacroEvent[] {
  const timeline: ScheduledMacroEvent[] = [];
  let cursorMs = 0;

  for (const step of steps) {
    const safeDelay = Math.min(5000, Math.max(10, Number(step.delayMs) || 35));
    if (step.action === 'delay') {
      cursorMs += safeDelay;
      continue;
    }

    const downType = step.targetType === 'mouse_button' ? 'MOUSE_DOWN' : 'KEY_DOWN';
    const upType = step.targetType === 'mouse_button' ? 'MOUSE_UP' : 'KEY_UP';

    if (step.action === 'down') {
      timeline.push({
        atMs: cursorMs,
        eventType: downType,
        targetType: step.targetType,
        keyCode: step.keyCode,
        keyCodeName: step.keyCodeName,
        mouseButton: step.mouseButton,
        label: step.label,
      });
      cursorMs += safeDelay;
    } else if (step.action === 'up') {
      timeline.push({
        atMs: cursorMs,
        eventType: upType,
        targetType: step.targetType,
        keyCode: step.keyCode,
        keyCodeName: step.keyCodeName,
        mouseButton: step.mouseButton,
        label: step.label,
      });
      cursorMs += safeDelay;
    } else if (step.action === 'tap') {
      timeline.push({
        atMs: cursorMs,
        eventType: downType,
        targetType: step.targetType,
        keyCode: step.keyCode,
        keyCodeName: step.keyCodeName,
        mouseButton: step.mouseButton,
        label: step.label,
      });
      cursorMs += safeDelay;
      timeline.push({
        atMs: cursorMs,
        eventType: upType,
        targetType: step.targetType,
        keyCode: step.keyCode,
        keyCodeName: step.keyCodeName,
        mouseButton: step.mouseButton,
        label: step.label,
      });
      cursorMs += 15;
    }
  }

  return timeline;
}

export function cloneButtonInList(
  buttons: ControlButtonData[],
  sourceButtonId: string,
  canvasWidthPx: number,
  canvasHeightPx: number,
  generateId: () => string = () => `btn_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`
): { buttons: ControlButtonData[]; cloned: ControlButtonData | null } {
  const source = buttons.find((b) => b.id === sourceButtonId);
  if (!source) {
    return { buttons, cloned: null };
  }

  const maxX = Math.max(0, (canvasWidthPx - source.widthDp) / Math.max(1, canvasWidthPx));
  const maxY = Math.max(0, (canvasHeightPx - source.heightDp) / Math.max(1, canvasHeightPx));
  const nextX = source.xFraction + 0.045 <= maxX ? source.xFraction + 0.045 : Math.max(0, source.xFraction - 0.045);
  const nextY = source.yFraction + 0.045 <= maxY ? source.yFraction + 0.045 : Math.max(0, source.yFraction - 0.045);

  const cloned: ControlButtonData = {
    ...source,
    id: generateId(),
    name: `${source.name} Clone`,
    xFraction: Number(nextX.toFixed(4)),
    yFraction: Number(nextY.toFixed(4)),
    macroSteps: source.macroSteps ? source.macroSteps.map((s) => ({ ...s, id: `${s.id}_${Math.random().toString(36).slice(2, 5)}` })) : undefined,
  };

  return {
    buttons: [...buttons, cloned],
    cloned,
  };
}

export function computeVirtualCursorDelta(
  deltaX: number,
  deltaY: number,
  currentPos: { x: number; y: number },
  canvasWidthPx: number,
  canvasHeightPx: number,
  settings: GlobalSettings
): { x: number; y: number; scaledDx: number; scaledDy: number } {
  const speed = settings.virtualCursorSpeed * settings.cameraSensitivity;
  const scaledDx = deltaX * speed * settings.axisMultiplierX;
  const scaledDy = deltaY * speed * settings.axisMultiplierY;

  return {
    x: Math.min(canvasWidthPx, Math.max(0, currentPos.x + scaledDx)),
    y: Math.min(canvasHeightPx, Math.max(0, currentPos.y + scaledDy)),
    scaledDx,
    scaledDy,
  };
}

export interface JoystickWasdResolution {
  w: boolean;
  a: boolean;
  s: boolean;
  d: boolean;
  knobX: number;
  knobY: number;
}

export function resolveJoystickWasd(
  dx: number,
  dy: number,
  maxRadiusPx: number,
  deadzone = 0.25
): JoystickWasdResolution {
  const safeRadius = Math.max(1, maxRadiusPx);
  const dist = Math.hypot(dx, dy);
  const scale = dist > safeRadius ? safeRadius / dist : 1;
  const knobX = dx * scale;
  const knobY = dy * scale;
  const normX = knobX / safeRadius;
  const normY = knobY / safeRadius;

  return {
    w: normY <= -deadzone,
    a: normX <= -deadzone,
    s: normY >= deadzone,
    d: normX >= deadzone,
    knobX,
    knobY,
  };
}

export function exportProfileToJson(profile: ControlProfile, settings: GlobalSettings): string {
  return JSON.stringify(serializeProfileToPojavJson(profile, settings), null, 2);
}

export function importProfileFromJson(
  rawJson: string,
  generateId: () => string = () => `prof_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`
): { profile: ControlProfile; settings?: Partial<GlobalSettings> } {
  const trimmed = rawJson.trim();
  if (!trimmed) {
    throw new Error('JSON file is empty.');
  }

  let parsed: unknown;
  try {
    parsed = JSON.parse(trimmed);
  } catch {
    throw new Error('Invalid JSON syntax.');
  }

  if (!parsed || typeof parsed !== 'object') {
    throw new Error('JSON root must be an object.');
  }

  const obj = parsed as Record<string, unknown>;

  if (isPojavControlJson(obj)) {
    return parsePojavControlJson(obj, generateId);
  }

  const rawProfile = (obj.profile && typeof obj.profile === 'object' ? obj.profile : obj) as Record<string, unknown>;

  if (typeof rawProfile.name !== 'string' || !Array.isArray(rawProfile.buttons)) {
    throw new Error(
      'Unrecognized JSON format. Expected original PojavLauncher (mControlDataList / mJoystickDataList) or BedrockPad layout.'
    );
  }

  const normalizedButtons: ControlButtonData[] = rawProfile.buttons.map((item, idx) => {
    const b = (item && typeof item === 'object' ? item : {}) as Record<string, unknown>;
    return {
      id: typeof b.id === 'string' && b.id ? b.id : `btn_${idx}_${Date.now()}`,
      name: typeof b.name === 'string' ? b.name : `Button ${idx + 1}`,
      label: typeof b.label === 'string' ? b.label : `K${idx + 1}`,
      actionType:
        b.actionType === 'mouse_button' ||
        b.actionType === 'special_cursor' ||
        b.actionType === 'macro' ||
        b.actionType === 'joystick'
          ? b.actionType
          : 'key',
      keyCode: typeof b.keyCode === 'number' ? b.keyCode : 62,
      keyCodeName: typeof b.keyCodeName === 'string' ? b.keyCodeName : 'KEYCODE_SPACE',
      mouseButton: typeof b.mouseButton === 'number' ? b.mouseButton : 0,
      xFraction: typeof b.xFraction === 'number' ? Math.min(1, Math.max(0, b.xFraction)) : 0.5,
      yFraction: typeof b.yFraction === 'number' ? Math.min(1, Math.max(0, b.yFraction)) : 0.5,
      widthDp: typeof b.widthDp === 'number' ? Math.min(180, Math.max(28, b.widthDp)) : 56,
      heightDp: typeof b.heightDp === 'number' ? Math.min(180, Math.max(28, b.heightDp)) : 56,
      cornerRadiusDp: typeof b.cornerRadiusDp === 'number' ? Math.min(999, Math.max(0, b.cornerRadiusDp)) : 2,
      bgOpacity: typeof b.bgOpacity === 'number' ? Math.min(1, Math.max(0.05, b.bgOpacity)) : 0.52,
      bgColorHex: typeof b.bgColorHex === 'string' ? b.bgColorHex : '#22252A',
      strokeWidthDp: typeof b.strokeWidthDp === 'number' ? Math.min(6, Math.max(0, b.strokeWidthDp)) : 1,
      strokeColorHex: typeof b.strokeColorHex === 'string' ? b.strokeColorHex : '#525866',
      textColorHex: typeof b.textColorHex === 'string' ? b.textColorHex : '#F8FAFC',
      triggerMode: b.triggerMode === 'toggle' ? 'toggle' : 'momentary',
      swipeable: Boolean(b.swipeable),
      swipeGroup: typeof b.swipeGroup === 'string' ? b.swipeGroup : null,
      macroSteps: Array.isArray(b.macroSteps) ? (b.macroSteps as MacroStep[]) : undefined,
      macroLoopWhileHeld: Boolean(b.macroLoopWhileHeld),
    };
  });

  const importedProfile: ControlProfile = {
    id: generateId(),
    name: rawProfile.name.trim() || 'Imported Profile',
    description: typeof rawProfile.description === 'string' ? rawProfile.description : 'Imported JSON layout',
    version: typeof rawProfile.version === 'number' ? rawProfile.version : 2,
    buttons: normalizedButtons,
    updatedAtEpochMs: Date.now(),
  };

  const importedSettings =
    obj.settings && typeof obj.settings === 'object' ? (obj.settings as Partial<GlobalSettings>) : undefined;

  return { profile: importedProfile, settings: importedSettings };
}

export interface TouchClusterWindow {
  leftPx: number;
  topPx: number;
  rightPx: number;
  bottomPx: number;
  buttons: ControlButtonData[];
}

export function computeTouchClusters(
  buttons: ControlButtonData[],
  screenW: number,
  screenH: number,
  densityScale = 1,
  adjacencyGapDp = 28,
  globalSwipeableEnabled = true
): TouchClusterWindow[] {
  if (buttons.length === 0) return [];
  const gapPx = adjacencyGapDp * densityScale;

  interface RectBox {
    btn: ControlButtonData;
    left: number;
    top: number;
    right: number;
    bottom: number;
  }

  const boxes: RectBox[] = buttons.map((btn) => {
    const left = btn.xFraction * screenW;
    const top = btn.yFraction * screenH;
    return {
      btn,
      left,
      top,
      right: left + btn.widthDp * densityScale,
      bottom: top + btn.heightDp * densityScale,
    };
  });

  const n = boxes.length;
  const visited = new Array<boolean>(n).fill(false);
  const clusters: TouchClusterWindow[] = [];

  const canSwipeMerge = (a: RectBox, b: RectBox): boolean => {
    if (!globalSwipeableEnabled) return false;
    if (a.btn.actionType === 'joystick' || b.btn.actionType === 'joystick') return false;
    if (!a.btn.swipeable && !b.btn.swipeable) return false;
    const sameGroup = Boolean(a.btn.swipeGroup) && a.btn.swipeGroup === b.btn.swipeGroup;
    const margin = sameGroup ? gapPx * 1.8 : gapPx;
    return !(
      a.right + margin < b.left ||
      b.right + margin < a.left ||
      a.bottom + margin < b.top ||
      b.bottom + margin < a.top
    );
  };

  for (let i = 0; i < n; i++) {
    if (visited[i]) continue;
    visited[i] = true;
    const queue = [i];
    const memberIndices: number[] = [];

    while (queue.length > 0) {
      const curr = queue.shift()!;
      memberIndices.push(curr);
      for (let j = 0; j < n; j++) {
        if (!visited[j] && canSwipeMerge(boxes[curr], boxes[j])) {
          visited[j] = true;
          queue.push(j);
        }
      }
    }

    let leftPx = Infinity;
    let topPx = Infinity;
    let rightPx = -Infinity;
    let bottomPx = -Infinity;
    const memberButtons: ControlButtonData[] = [];

    for (const idx of memberIndices) {
      const box = boxes[idx];
      leftPx = Math.min(leftPx, box.left);
      topPx = Math.min(topPx, box.top);
      rightPx = Math.max(rightPx, box.right);
      bottomPx = Math.max(bottomPx, box.bottom);
      memberButtons.push(box.btn);
    }

    clusters.push({
      leftPx,
      topPx,
      rightPx,
      bottomPx,
      buttons: memberButtons,
    });
  }

  return clusters;
}

