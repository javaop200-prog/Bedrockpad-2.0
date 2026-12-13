import React, { useEffect, useRef, useState } from 'react';
import {
  ArrowLeftRight,
  Check,
  ChevronDown,
  ChevronRight,
  Copy,
  Download,
  Edit3,
  Eye,
  EyeOff,
  Keyboard,
  Layers,
  MoreHorizontal,
  MousePointer2,
  Plus,
  Sliders,
  Trash2,
  Zap,
} from 'lucide-react';
import { MACRO_TEMPLATES } from '../data/presets';
import { findCatalogOption, shouldAutoFillControlLabel } from '../data/keyCatalog';
import {
  ControlButtonData,
  ControlProfile,
  GlobalSettings,
  InjectedEventLog,
  InputBackendMode,
  MacroStep,
  MacroStepAction,
  PermissionChecklistState,
} from '../types/controls';
import {
  buildMacroExecutionTimeline,
  clampButtonPosition,
  cloneButtonInList,
  computeVirtualCursorDelta,
  getVisibleInteractiveButtons,
  hitTestButton,
  resolveDrawerChildrenRects,
  resolveJoystickWasd,
  resolveSwipeTransition,
} from '../utils/layoutEngine';
import { hexArgbToCssRgba } from '../utils/pojavJsonCodec';
import {
  AddControlModal,
  ControlPropertiesModal,
  ImportJsonModal,
  PojavTopToolbar,
  ProfilesModal,
} from './PojavEditorModals';
import { KeyMappingPickerModal } from './KeyMappingPickerModal';

interface OverlayStudioViewProps {
  profiles: ControlProfile[];
  activeProfile: ControlProfile;
  settings: GlobalSettings;
  permissions: PermissionChecklistState;
  onSelectProfile: (id: string) => void;
  onCreateProfile: (name: string) => void;
  onDeleteProfile: (id: string) => void;
  onUpdateProfile: (updated: ControlProfile) => void;
  onUpdateSettings: (next: GlobalSettings) => void;
  onImportJsonText: (raw: string) => void;
  onExportJson: (profile: ControlProfile) => void;
}

const CANVAS_W = 920;
const CANVAS_H = 518;

export const OverlayStudioView: React.FC<OverlayStudioViewProps> = ({
  profiles,
  activeProfile,
  settings,
  permissions,
  onSelectProfile,
  onCreateProfile,
  onDeleteProfile,
  onUpdateProfile,
  onUpdateSettings,
  onImportJsonText,
  onExportJson,
}) => {
  const [isEditMode, setIsEditMode] = useState(false);
  const [isToolbarHidden, setIsToolbarHidden] = useState(false);
  const [showSideMenu, setShowSideMenu] = useState(false);
  const [showProfilesModal, setShowProfilesModal] = useState(false);
  const [showAddModal, setShowAddModal] = useState(false);
  const [showImportModal, setShowImportModal] = useState(false);
  const [propertiesButtonId, setPropertiesButtonId] = useState<string | null>(null);
  const [studioPickerTarget, setStudioPickerTarget] = useState<
    'quick_inspector' | { macroStepId: string; stepIndex: number } | null
  >(null);
  const [justSaved, setJustSaved] = useState(false);

  const [isHudVisible, setIsHudVisible] = useState(true);
  const [isVirtualCursorOn, setIsVirtualCursorOn] = useState(false);
  const [isOnScreenKeyboardOn, setIsOnScreenKeyboardOn] = useState(false);
  const [imeInputText, setImeInputText] = useState('/gamemode creative');
  const [selectedButtonId, setSelectedButtonId] = useState<string | null>(
    activeProfile.buttons[0]?.id ?? null
  );
  const [pressedIds, setPressedIds] = useState<Record<string, boolean>>({});
  const [latchedIds, setLatchedIds] = useState<Record<string, boolean>>({});
  const [openDrawerIds, setOpenDrawerIds] = useState<Record<string, boolean>>({});
  const [activeHotbarSlot, setActiveHotbarSlot] = useState<number>(1);
  const [virtualCursorPos, setVirtualCursorPos] = useState({ x: CANVAS_W / 2, y: CANVAS_H / 2 });
  const [joystickKnobs, setJoystickKnobs] = useState<Record<string, { xPct: number; yPct: number }>>({});
  const [eventLogs, setEventLogs] = useState<InjectedEventLog[]>([]);

  const joystickWasdRef = useRef<Record<string, { w: boolean; a: boolean; s: boolean; d: boolean }>>({});
  const macroTimersRef = useRef<number[]>([]);
  const viewportRef = useRef<HTMLDivElement | null>(null);
  const dragStateRef = useRef<{
    mode: 'edit-drag' | 'play-swipe' | 'cursor-move' | 'joystick-move';
    buttonId?: string;
    startClientX: number;
    startClientY: number;
    movedDistance?: number;
    origXPx?: number;
    origYPx?: number;
    lastClientX?: number;
    lastClientY?: number;
    activeSwipeButtonId?: string | null;
    swipeChainActive?: boolean;
  } | null>(null);

  const activeBackend: InputBackendMode =
    settings.preferShizuku && permissions.shizukuRunning && permissions.shizukuGranted
      ? 'shizuku'
      : 'accessibility';

  const appendLog = (
    eventType: InjectedEventLog['eventType'],
    code: string,
    detail: string
  ) => {
    const now = new Date();
    const ts = `${now.toTimeString().slice(0, 8)}.${String(now.getMilliseconds()).padStart(3, '0')}`;
    const entry: InjectedEventLog = {
      id: `${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
      timestamp: ts,
      backend: activeBackend,
      eventType,
      code,
      detail,
    };
    setEventLogs((prev) => [entry, ...prev].slice(0, 24));
  };

  const clearMacroTimers = () => {
    macroTimersRef.current.forEach((id) => window.clearTimeout(id));
    macroTimersRef.current = [];
  };

  useEffect(() => () => clearMacroTimers(), []);

  const runMacroSequence = (btn: ControlButtonData) => {
    clearMacroTimers();
    const steps = btn.macroSteps ?? [];
    const timeline = buildMacroExecutionTimeline(steps);
    if (timeline.length === 0) {
      appendLog('KEY_DOWN', 'MACRO_EMPTY', `${btn.label} has no steps`);
      return;
    }

    for (const ev of timeline) {
      const timerId = window.setTimeout(() => {
        appendLog(
          ev.eventType,
          ev.keyCodeName,
          `macro "${btn.label}" · ${ev.label} @ +${ev.atMs}ms`
        );
      }, ev.atMs);
      macroTimersRef.current.push(timerId);
    }
  };

  const dispatchButtonEvent = (btn: ControlButtonData, isDown: boolean) => {
    if (btn.actionType === 'drawer') {
      if (isDown) {
        setOpenDrawerIds((prev) => ({ ...prev, [btn.id]: !prev[btn.id] }));
      }
      return;
    }

    if (btn.actionType === 'special_cursor') {
      if (isDown) {
        setIsVirtualCursorOn((v) => !v);
      }
      return;
    }

    if (btn.actionType === 'macro') {
      if (isDown) {
        runMacroSequence(btn);
      } else if (btn.macroLoopWhileHeld) {
        clearMacroTimers();
      }
      return;
    }

    if (btn.actionType === 'touch_point') {
      const tx = Math.round((btn.tapXFraction ?? 0.5) * 100);
      const ty = Math.round((btn.tapYFraction ?? 0.5) * 100);
      appendLog(
        isDown ? 'TOUCH_DOWN' : 'TOUCH_UP',
        'TOUCH_POINT',
        `${btn.label} @ (${tx}%, ${ty}%)`
      );
      return;
    }

    if (isDown && /^[1-9]$/.test(btn.label)) {
      setActiveHotbarSlot(Number(btn.label));
    }

    if (btn.actionType === 'mouse_button') {
      appendLog(
        isDown ? 'MOUSE_DOWN' : 'MOUSE_UP',
        btn.keyCodeName,
        `at (${Math.round(virtualCursorPos.x)}, ${Math.round(virtualCursorPos.y)})`
      );
      return;
    }

    appendLog(
      isDown ? 'KEY_DOWN' : 'KEY_UP',
      btn.keyCodeName,
      `keyCode=${btn.keyCode} (${btn.label})`
    );
  };

  const applyJoystickWasdDiff = (
    buttonId: string,
    next: { w: boolean; a: boolean; s: boolean; d: boolean }
  ) => {
    const prev = joystickWasdRef.current[buttonId] ?? { w: false, a: false, s: false, d: false };
    const entries: Array<{ key: 'w' | 'a' | 's' | 'd'; code: string }> = [
      { key: 'w', code: 'KEYCODE_W' },
      { key: 'a', code: 'KEYCODE_A' },
      { key: 's', code: 'KEYCODE_S' },
      { key: 'd', code: 'KEYCODE_D' },
    ];
    for (const item of entries) {
      if (prev[item.key] !== next[item.key]) {
        appendLog(
          next[item.key] ? 'KEY_DOWN' : 'KEY_UP',
          item.code,
          `joystick ${item.key.toUpperCase()} (${next[item.key] ? 'hold' : 'release'})`
        );
      }
    }
    joystickWasdRef.current[buttonId] = next;
  };

  const updateJoystickAtCanvasCoords = (btn: ControlButtonData, canvasX: number, canvasY: number) => {
    const centerX = btn.xFraction * CANVAS_W + btn.widthDp / 2;
    const centerY = btn.yFraction * CANVAS_H + btn.heightDp / 2;
    const maxRadius = (Math.min(btn.widthDp, btn.heightDp) / 2) * 0.64;
    const res = resolveJoystickWasd(canvasX - centerX, canvasY - centerY, maxRadius, 0.25);

    setJoystickKnobs((prev) => ({
      ...prev,
      [btn.id]: {
        xPct: (res.knobX / btn.widthDp) * 100,
        yPct: (res.knobY / btn.heightDp) * 100,
      },
    }));
    applyJoystickWasdDiff(btn.id, { w: res.w, a: res.a, s: res.s, d: res.d });
  };

  const releaseJoystick = (buttonId: string) => {
    setJoystickKnobs((prev) => {
      const next = { ...prev };
      delete next[buttonId];
      return next;
    });
    applyJoystickWasdDiff(buttonId, { w: false, a: false, s: false, d: false });
  };

  // Physical keyboard test support in Play Mode
  useEffect(() => {
    if (isEditMode) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.repeat) return;
      const target = e.target as HTMLElement | null;
      if (target && (target.tagName === 'INPUT' || target.tagName === 'SELECT' || target.tagName === 'TEXTAREA')) return;
      const upper = e.key === ' ' ? 'SPACE' : e.key.toUpperCase();
      const match = activeProfile.buttons.find((b) => b.label.toUpperCase() === upper);
      if (match) {
        setPressedIds((prev) => ({ ...prev, [match.id]: true }));
        dispatchButtonEvent(match, true);
      }
    };
    const onKeyUp = (e: KeyboardEvent) => {
      const upper = e.key === ' ' ? 'SPACE' : e.key.toUpperCase();
      const match = activeProfile.buttons.find((b) => b.label.toUpperCase() === upper);
      if (match) {
        setPressedIds((prev) => {
          const next = { ...prev };
          delete next[match.id];
          return next;
        });
        dispatchButtonEvent(match, false);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    window.addEventListener('keyup', onKeyUp);
    return () => {
      window.removeEventListener('keydown', onKeyDown);
      window.removeEventListener('keyup', onKeyUp);
    };
  });

  const toCanvasCoords = (clientX: number, clientY: number) => {
    const rect = viewportRef.current?.getBoundingClientRect();
    if (!rect) return { x: 0, y: 0, scaleX: 1, scaleY: 1 };
    const scaleX = CANVAS_W / rect.width;
    const scaleY = CANVAS_H / rect.height;
    return {
      x: (clientX - rect.left) * scaleX,
      y: (clientY - rect.top) * scaleY,
      scaleX,
      scaleY,
    };
  };

  const findVisibleButtonById = (id: string): ControlButtonData | undefined => {
    const interactive = getVisibleInteractiveButtons(
      activeProfile.buttons,
      CANVAS_W,
      CANVAS_H,
      openDrawerIds
    );
    return interactive.find((b) => b.id === id);
  };

  const handleCanvasPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    const { x, y } = toCanvasCoords(e.clientX, e.clientY);
    const hit = hitTestButton(
      activeProfile.buttons,
      x,
      y,
      CANVAS_W,
      CANVAS_H,
      isEditMode ? {} : openDrawerIds
    );

    if (isEditMode) {
      if (hit) {
        setSelectedButtonId(hit.id);
        dragStateRef.current = {
          mode: 'edit-drag',
          buttonId: hit.id,
          startClientX: e.clientX,
          startClientY: e.clientY,
          movedDistance: 0,
          origXPx: hit.xFraction * CANVAS_W,
          origYPx: hit.yFraction * CANVAS_H,
        };
        e.currentTarget.setPointerCapture(e.pointerId);
      } else {
        setSelectedButtonId(null);
      }
      return;
    }

    if (hit) {
      if (hit.actionType === 'drawer') {
        dispatchButtonEvent(hit, true);
        return;
      }

      if (hit.actionType === 'joystick') {
        updateJoystickAtCanvasCoords(hit, x, y);
        dragStateRef.current = {
          mode: 'joystick-move',
          buttonId: hit.id,
          startClientX: e.clientX,
          startClientY: e.clientY,
        };
        e.currentTarget.setPointerCapture(e.pointerId);
        return;
      }

      if (hit.triggerMode === 'toggle') {
        const wasLatched = Boolean(latchedIds[hit.id]);
        setLatchedIds((prev) => ({ ...prev, [hit.id]: !wasLatched }));
        dispatchButtonEvent(hit, !wasLatched);
        if (settings.swipeableEnabled && hit.swipeable) {
          dragStateRef.current = {
            mode: 'play-swipe',
            startClientX: e.clientX,
            startClientY: e.clientY,
            activeSwipeButtonId: hit.id,
            swipeChainActive: true,
          };
          e.currentTarget.setPointerCapture(e.pointerId);
        }
        return;
      }

      setPressedIds((prev) => ({ ...prev, [hit.id]: true }));
      dispatchButtonEvent(hit, true);
      dragStateRef.current = {
        mode: 'play-swipe',
        startClientX: e.clientX,
        startClientY: e.clientY,
        activeSwipeButtonId: hit.id,
        swipeChainActive: settings.swipeableEnabled && hit.swipeable,
      };
      e.currentTarget.setPointerCapture(e.pointerId);
    } else if (isVirtualCursorOn) {
      dragStateRef.current = {
        mode: 'cursor-move',
        startClientX: e.clientX,
        startClientY: e.clientY,
        lastClientX: e.clientX,
        lastClientY: e.clientY,
      };
      e.currentTarget.setPointerCapture(e.pointerId);
    } else {
      dragStateRef.current = {
        mode: 'play-swipe',
        startClientX: e.clientX,
        startClientY: e.clientY,
        activeSwipeButtonId: null,
        swipeChainActive: false,
      };
      e.currentTarget.setPointerCapture(e.pointerId);
    }
  };

  const handleCanvasPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const drag = dragStateRef.current;
    if (!drag) return;

    const { x, y, scaleX, scaleY } = toCanvasCoords(e.clientX, e.clientY);

    if (drag.mode === 'edit-drag' && drag.buttonId) {
      const targetBtn = activeProfile.buttons.find((b) => b.id === drag.buttonId);
      if (!targetBtn) return;
      const dist = Math.hypot(e.clientX - drag.startClientX, e.clientY - drag.startClientY);
      drag.movedDistance = Math.max(drag.movedDistance ?? 0, dist);
      if ((drag.movedDistance ?? 0) <= 4) return;

      const dx = (e.clientX - drag.startClientX) * scaleX;
      const dy = (e.clientY - drag.startClientY) * scaleY;
      const nextPos = clampButtonPosition(
        (drag.origXPx ?? 0) + dx,
        (drag.origYPx ?? 0) + dy,
        targetBtn.widthDp,
        targetBtn.heightDp,
        CANVAS_W,
        CANVAS_H,
        settings.gridSnapEnabled,
        settings.gridSizeDp
      );
      onUpdateProfile({
        ...activeProfile,
        buttons: activeProfile.buttons.map((b) =>
          b.id === targetBtn.id
            ? {
                ...b,
                ...nextPos,
                xExpression: `${nextPos.xFraction.toFixed(4)} * \${screen_width}`,
                yExpression: `${nextPos.yFraction.toFixed(4)} * \${screen_height}`,
              }
            : b
        ),
      });
      return;
    }

    if (drag.mode === 'joystick-move' && drag.buttonId) {
      const stick = activeProfile.buttons.find((b) => b.id === drag.buttonId);
      if (stick) {
        updateJoystickAtCanvasCoords(stick, x, y);
      }
      return;
    }

    if (drag.mode === 'play-swipe') {
      const distDp = Math.hypot(
        (e.clientX - drag.startClientX) * scaleX,
        (e.clientY - drag.startClientY) * scaleY
      );
      const transition = resolveSwipeTransition(
        activeProfile.buttons,
        drag.activeSwipeButtonId ?? null,
        x,
        y,
        CANVAS_W,
        CANVAS_H,
        distDp,
        settings.swipeThresholdDp,
        Boolean(drag.swipeChainActive),
        settings.swipeableEnabled,
        openDrawerIds
      );

      if (transition.releasedButton) {
        const rel = transition.releasedButton;
        setPressedIds((prev) => {
          const next = { ...prev };
          delete next[rel.id];
          return next;
        });
        dispatchButtonEvent(rel, false);
      }

      if (transition.pressedButton && transition.pressedButton.actionType !== 'joystick') {
        const prs = transition.pressedButton;
        if (prs.triggerMode === 'toggle') {
          const wasLatched = Boolean(latchedIds[prs.id]);
          setLatchedIds((prev) => ({ ...prev, [prs.id]: !wasLatched }));
          dispatchButtonEvent(prs, !wasLatched);
        } else {
          setPressedIds((prev) => ({ ...prev, [prs.id]: true }));
          dispatchButtonEvent(prs, true);
        }
        if (prs.swipeable) {
          drag.swipeChainActive = true;
        }
      }

      drag.activeSwipeButtonId = transition.nextActiveButtonId;
      return;
    }

    if (drag.mode === 'cursor-move') {
      const rawDx = (e.clientX - (drag.lastClientX ?? e.clientX)) * scaleX;
      const rawDy = (e.clientY - (drag.lastClientY ?? e.clientY)) * scaleY;
      drag.lastClientX = e.clientX;
      drag.lastClientY = e.clientY;
      const moved = computeVirtualCursorDelta(
        rawDx,
        rawDy,
        virtualCursorPos,
        CANVAS_W,
        CANVAS_H,
        settings
      );
      setVirtualCursorPos({ x: moved.x, y: moved.y });
      appendLog(
        'MOUSE_MOVE',
        'ACTION_HOVER_MOVE',
        `dx=${moved.scaledDx.toFixed(1)}, dy=${moved.scaledDy.toFixed(1)}`
      );
    }
  };

  const handleCanvasPointerUp = () => {
    const drag = dragStateRef.current;
    if (drag?.mode === 'edit-drag' && drag.buttonId && (drag.movedDistance ?? 0) <= 4) {
      setPropertiesButtonId(drag.buttonId);
    }
    if (drag?.mode === 'joystick-move' && drag.buttonId) {
      releaseJoystick(drag.buttonId);
    }
    if (drag?.mode === 'play-swipe' && drag.activeSwipeButtonId) {
      const btn = findVisibleButtonById(drag.activeSwipeButtonId);
      if (btn && btn.triggerMode === 'momentary') {
        setPressedIds((prev) => {
          const next = { ...prev };
          delete next[btn.id];
          return next;
        });
        dispatchButtonEvent(btn, false);
      }
    }
    dragStateRef.current = null;
  };

  const selectedButton = activeProfile.buttons.find((b) => b.id === selectedButtonId) ?? null;
  const propertiesButton =
    activeProfile.buttons.find((b) => b.id === propertiesButtonId) ?? null;

  const updateSelectedButton = (patch: Partial<ControlButtonData>) => {
    if (!selectedButton) return;
    onUpdateProfile({
      ...activeProfile,
      buttons: activeProfile.buttons.map((b) =>
        b.id === selectedButton.id ? { ...b, ...patch } : b
      ),
    });
  };

  const addControlByType = (type: 'button' | 'joystick' | 'drawer') => {
    const id = `${type}_${Date.now()}`;
    let created: ControlButtonData;
    if (type === 'joystick') {
      created = {
        id,
        name: 'Joystick',
        label: 'STICK',
        actionType: 'joystick',
        keyCode: 0,
        keyCodeName: 'JOYSTICK_WASD',
        mouseButton: 0,
        xFraction: 0.42,
        yFraction: 0.38,
        xExpression: '0.4200 * ${screen_width}',
        yExpression: '0.3800 * ${screen_height}',
        widthDp: 120,
        heightDp: 120,
        cornerRadiusDp: 999,
        bgOpacity: 0.45,
        bgColorHex: '#4D000000',
        strokeWidthDp: 1,
        strokeColorHex: '#88FFFFFF',
        textColorHex: '#FFFFFFFF',
        triggerMode: 'momentary',
        swipeable: false,
        swipeGroup: null,
      };
    } else if (type === 'drawer') {
      created = {
        id,
        name: 'Drawer',
        label: 'Stack',
        actionType: 'drawer',
        keyCode: 0,
        keyCodeName: 'DRAWER_STACK',
        mouseButton: 0,
        xFraction: 0.48,
        yFraction: 0.30,
        xExpression: '0.4800 * ${screen_width}',
        yExpression: '0.3000 * ${screen_height}',
        widthDp: 68,
        heightDp: 42,
        cornerRadiusDp: 2,
        bgOpacity: 0.52,
        bgColorHex: '#4D000000',
        strokeWidthDp: 1,
        strokeColorHex: '#FFFFFFFF',
        textColorHex: '#FFFFFFFF',
        triggerMode: 'momentary',
        swipeable: false,
        swipeGroup: null,
        drawerOrientation: 'VERTICAL',
        drawerButtons: [
          {
            id: `${id}_sub1`,
            name: 'PRI',
            label: 'PRI',
            actionType: 'mouse_button',
            keyCode: 0,
            keyCodeName: 'BUTTON_PRIMARY',
            mouseButton: 1,
            xFraction: 0,
            yFraction: 0,
            widthDp: 68,
            heightDp: 40,
            cornerRadiusDp: 2,
            bgOpacity: 0.55,
            bgColorHex: '#4D000000',
            strokeWidthDp: 1,
            strokeColorHex: '#FFFFFFFF',
            textColorHex: '#FFFFFFFF',
            triggerMode: 'momentary',
            swipeable: true,
            swipeGroup: 'drawer',
          },
          {
            id: `${id}_sub2`,
            name: 'SEC',
            label: 'SEC',
            actionType: 'mouse_button',
            keyCode: 0,
            keyCodeName: 'BUTTON_SECONDARY',
            mouseButton: 2,
            xFraction: 0,
            yFraction: 0,
            widthDp: 68,
            heightDp: 40,
            cornerRadiusDp: 2,
            bgOpacity: 0.55,
            bgColorHex: '#4D000000',
            strokeWidthDp: 1,
            strokeColorHex: '#FFFFFFFF',
            textColorHex: '#FFFFFFFF',
            triggerMode: 'momentary',
            swipeable: true,
            swipeGroup: 'drawer',
          },
        ],
      };
    } else {
      created = {
        id,
        name: 'Custom',
        label: 'F3',
        actionType: 'key',
        keyCode: 133,
        keyCodeName: 'KEYCODE_F3',
        mouseButton: 0,
        xFraction: 0.48,
        yFraction: 0.42,
        xExpression: '0.4800 * ${screen_width}',
        yExpression: '0.4200 * ${screen_height}',
        widthDp: 58,
        heightDp: 50,
        cornerRadiusDp: 2,
        bgOpacity: 0.52,
        bgColorHex: '#4D000000',
        strokeWidthDp: 1,
        strokeColorHex: '#FFFFFFFF',
        textColorHex: '#FFFFFFFF',
        triggerMode: 'momentary',
        swipeable: true,
        swipeGroup: null,
      };
    }

    onUpdateProfile({
      ...activeProfile,
      buttons: [...activeProfile.buttons, created],
    });
    setSelectedButtonId(id);
    setShowAddModal(false);
    setIsEditMode(true);
  };

  const addMacroButton = () => {
    const id = `macro_${Date.now()}`;
    const tpl = MACRO_TEMPLATES[0];
    const created: ControlButtonData = {
      id,
      name: tpl.name,
      label: tpl.label,
      actionType: 'macro',
      keyCode: 0,
      keyCodeName: 'MACRO_SEQUENCE',
      mouseButton: 0,
      xFraction: 0.45,
      yFraction: 0.34,
      xExpression: '0.4500 * ${screen_width}',
      yExpression: '0.3400 * ${screen_height}',
      widthDp: 62,
      heightDp: 48,
      cornerRadiusDp: 2,
      bgOpacity: 0.52,
      bgColorHex: '#4D000000',
      strokeWidthDp: 1,
      strokeColorHex: '#FFFFFFFF',
      textColorHex: '#FFFFFFFF',
      triggerMode: 'momentary',
      swipeable: false,
      swipeGroup: null,
      macroSteps: tpl.steps.map((s) => ({ ...s, id: `${s.id}_${Date.now()}` })),
      macroLoopWhileHeld: false,
    };
    onUpdateProfile({
      ...activeProfile,
      buttons: [...activeProfile.buttons, created],
    });
    setSelectedButtonId(id);
    setIsEditMode(true);
  };

  const duplicateButtonById = (id: string) => {
    const { buttons, cloned } = cloneButtonInList(
      activeProfile.buttons,
      id,
      CANVAS_W,
      CANVAS_H
    );
    if (!cloned) return;
    onUpdateProfile({ ...activeProfile, buttons });
    setSelectedButtonId(cloned.id);
    setPropertiesButtonId(null);
  };

  const deleteButtonById = (id: string) => {
    const remaining = activeProfile.buttons.filter((b) => b.id !== id);
    onUpdateProfile({ ...activeProfile, buttons: remaining });
    setSelectedButtonId(remaining[0]?.id ?? null);
    setPropertiesButtonId(null);
  };

  const handleSaveProfileToolbar = () => {
    onUpdateProfile({ ...activeProfile, updatedAtEpochMs: Date.now() });
    setJustSaved(true);
    window.setTimeout(() => setJustSaved(false), 1500);
  };

  const renderOverlayTile = (
    btn: ControlButtonData,
    leftPx: number,
    topPx: number,
    widthPx: number,
    heightPx: number,
    isDrawerChild = false
  ) => {
    const isPressed = Boolean(pressedIds[btn.id] || latchedIds[btn.id]);
    const isSelected = isEditMode && selectedButtonId === btn.id;
    const isMacro = btn.actionType === 'macro';
    const isJoystick = btn.actionType === 'joystick';
    const isDrawer = btn.actionType === 'drawer';
    const isDrawerOpen = Boolean(openDrawerIds[btn.id]);
    const leftPct = ((leftPx / CANVAS_W) * 100).toFixed(2);
    const topPct = ((topPx / CANVAS_H) * 100).toFixed(2);
    const widthPct = ((widthPx / CANVAS_W) * 100).toFixed(2);
    const heightPct = ((heightPx / CANVAS_H) * 100).toFixed(2);
    const knob = joystickKnobs[btn.id] ?? { xPct: 0, yPct: 0 };

    const displayLabel =
      btn.actionType === 'special_cursor' && btn.label.toLowerCase() === 'mouse'
        ? isVirtualCursorOn
          ? 'Mouse ON'
          : 'Mouse OFF'
        : btn.label;

    const resolvedBgColor =
      isPressed && !isJoystick
        ? 'rgba(255, 255, 255, 0.28)'
        : isDrawer && isDrawerOpen && !isEditMode
        ? 'rgba(245, 158, 11, 0.26)'
        : hexArgbToCssRgba(btn.bgColorHex, btn.bgOpacity, '0, 0, 0');

    const resolvedBorderColor = isSelected
      ? '#38BDF8'
      : isDrawer && isDrawerOpen && !isEditMode
      ? '#FBBF24'
      : hexArgbToCssRgba(btn.strokeColorHex, 1, '255, 255, 255');

    return (
      <div
        key={btn.id}
        data-testid={`overlay-btn-${btn.id}`}
        style={{
          left: `${leftPct}%`,
          top: `${topPct}%`,
          width: `${widthPct}%`,
          height: `${heightPct}%`,
          borderRadius: isJoystick ? '9999px' : `${btn.cornerRadiusDp}px`,
          backgroundColor: resolvedBgColor,
          borderWidth: `${isSelected ? 2 : btn.strokeWidthDp}px`,
          borderColor: resolvedBorderColor,
          color: hexArgbToCssRgba(btn.textColorHex || '#FFFFFFFF', 1, '255, 255, 255'),
        }}
        className={`absolute z-20 flex items-center justify-center border font-sans text-[9px] font-medium tracking-tight backdrop-blur-[1px] transition-colors sm:text-[11px] lg:text-xs ${
          isEditMode ? 'cursor-grab active:cursor-grabbing' : 'cursor-pointer'
        } ${isDrawerChild ? 'shadow-md' : ''}`}
      >
        {isJoystick ? (
          <div
            data-testid={`joystick-knob-${btn.id}`}
            style={{
              transform: `translate(${knob.xPct}%, ${knob.yPct}%)`,
            }}
            className="pointer-events-none h-[36%] w-[36%] rounded-full bg-[#D1D5DB]/85 shadow-sm"
          />
        ) : (
          <span className="flex items-center gap-0.5 truncate px-1">
            <span className="truncate">{displayLabel}</span>
            {isDrawer &&
              (isDrawerOpen && !isEditMode ? (
                <ChevronDown className="h-2.5 w-2.5 shrink-0 text-amber-300" />
              ) : (
                <ChevronRight className="h-2.5 w-2.5 shrink-0 text-slate-300" />
              ))}
          </span>
        )}
        {isEditMode && btn.swipeable && !isJoystick && !isDrawer && (
          <ArrowLeftRight
            aria-hidden="true"
            className="pointer-events-none absolute right-0.5 top-0.5 h-2.5 w-2.5 text-sky-300/80"
          />
        )}
        {isMacro && isEditMode && (
          <Zap
            aria-hidden="true"
            className="pointer-events-none absolute left-0.5 top-0.5 h-2.5 w-2.5 text-slate-300/85"
          />
        )}
        {isDrawer && isEditMode && (
          <Layers
            aria-hidden="true"
            className="pointer-events-none absolute left-0.5 top-0.5 h-2.5 w-2.5 text-amber-300/90"
          />
        )}
      </div>
    );
  };

  return (
    <div className="mx-auto max-w-[1400px] space-y-6 px-6 py-6">
      {/* Studio Header Bar */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-xl font-bold text-slate-100">
            Interactive Overlay Studio
          </h1>
          <p className="text-xs text-slate-400">
            Active Profile: {activeProfile.name} · Target:{' '}
            {settings.selectedApps.find((a) => a.packageName === settings.activeAppPackage)?.label ??
              (settings.activeAppPackage || 'Overlay Only')}{' '}
            · Backend: {activeBackend === 'shizuku' ? 'Shizuku' : 'Accessibility Fallback'} · Sensitivity:{' '}
            {settings.cameraSensitivity.toFixed(1)}x
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <label className="sr-only" htmlFor="studio-profile-select">
            Select active profile
          </label>
          <select
            id="studio-profile-select"
            value={activeProfile.id}
            onChange={(e) => onSelectProfile(e.target.value)}
            className="rounded-lg border border-white/12 bg-[#131720] px-3 py-2 text-xs font-medium text-slate-100 focus:border-emerald-500 focus:outline-none"
          >
            {profiles.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name} ({p.buttons.length} keys)
              </option>
            ))}
          </select>

          <button
            type="button"
            onClick={() => {
              setIsEditMode(true);
              setShowAddModal(true);
            }}
            className="inline-flex items-center gap-1.5 rounded-lg border border-white/12 bg-[#131720] px-3 py-2 text-xs font-medium text-slate-200 hover:bg-white/10 cursor-pointer whitespace-nowrap"
          >
            <Plus className="h-3.5 w-3.5" />
            Add Control
          </button>

          <button
            type="button"
            onClick={addMacroButton}
            className="inline-flex items-center gap-1.5 rounded-lg border border-purple-500/35 bg-purple-500/10 px-3 py-2 text-xs font-medium text-purple-200 hover:bg-purple-500/20 cursor-pointer whitespace-nowrap"
          >
            <Zap className="h-3.5 w-3.5" />
            Add Macro
          </button>

          <button
            type="button"
            onClick={() => onExportJson(activeProfile)}
            className="inline-flex items-center gap-1.5 rounded-lg border border-white/12 bg-[#131720] px-3 py-2 text-xs font-medium text-slate-200 hover:bg-white/10 cursor-pointer whitespace-nowrap"
          >
            <Download className="h-3.5 w-3.5" />
            Export JSON
          </button>
        </div>
      </div>

      {/* Main Split: Landscape Overlay Canvas + Inspector / Event Stream */}
      <div className="grid grid-cols-1 gap-6 xl:grid-cols-12">
        {/* Landscape Device Viewport */}
        <div className="xl:col-span-8">
          <div className="rounded-2xl border border-white/12 bg-[#06080C] p-3">
            <div
              ref={viewportRef}
              data-testid="overlay-viewport"
              onPointerDown={handleCanvasPointerDown}
              onPointerMove={handleCanvasPointerMove}
              onPointerUp={handleCanvasPointerUp}
              onPointerCancel={handleCanvasPointerUp}
              className="relative w-full overflow-hidden rounded-xl border border-white/8 select-none touch-none"
              style={{ aspectRatio: '16 / 9' }}
            >
              {/* Stylized Minecraft Bedrock Landscape Backdrop */}
              <svg
                viewBox="0 0 920 518"
                className="pointer-events-none absolute inset-0 h-full w-full"
                preserveAspectRatio="none"
                aria-hidden="true"
              >
                <defs>
                  <linearGradient id="mcSky" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="0%" stopColor="#1B2A4A" />
                    <stop offset="55%" stopColor="#3B5B8C" />
                    <stop offset="100%" stopColor="#5C85B5" />
                  </linearGradient>
                </defs>
                <rect width="920" height="518" fill="url(#mcSky)" />
                <path
                  d="M0 320 L110 250 L200 290 L320 210 L450 280 L580 220 L710 270 L830 230 L920 280 L920 518 L0 518 Z"
                  fill="#23374D"
                />
                <rect x="0" y="340" width="920" height="178" fill="#2D5A36" />
                <rect x="0" y="340" width="920" height="12" fill="#3F7A47" />
                <rect x="640" y="290" width="52" height="52" fill="#4E7E46" stroke="#223A22" strokeWidth="2" />
                <rect x="692" y="290" width="52" height="52" fill="#6D543D" stroke="#2D2218" strokeWidth="2" />
                <rect x="692" y="238" width="52" height="52" fill="#4E7E46" stroke="#223A22" strokeWidth="2" />
                <line x1="452" y1="259" x2="468" y2="259" stroke="#F8FAFC" strokeWidth="2" strokeOpacity="0.8" />
                <line x1="460" y1="251" x2="460" y2="267" stroke="#F8FAFC" strokeWidth="2" strokeOpacity="0.8" />
              </svg>

              {/* Simulated Edge-to-Edge Display Cutout Punch-Hole */}
              <div
                aria-hidden="true"
                className="pointer-events-none absolute left-1.5 top-1/2 h-4 w-4 -translate-y-1/2 rounded-full bg-black border border-white/15 sm:h-5 sm:w-5"
              />

              {/* Edit Mode Snap Grid */}
              {isEditMode && settings.gridSnapEnabled && (
                <div
                  aria-hidden="true"
                  className="pointer-events-none absolute inset-0"
                  style={{
                    backgroundImage: `linear-gradient(to right, rgba(255,255,255,0.08) 1px, transparent 1px), linear-gradient(to bottom, rgba(255,255,255,0.08) 1px, transparent 1px)`,
                    backgroundSize: `${(settings.gridSizeDp / CANVAS_W) * 100}% ${(settings.gridSizeDp / CANVAS_H) * 100}%`,
                  }}
                />
              )}

              {/* Smooth Floating Ball + Side Menu on the Side */}
              <div
                onPointerDown={(e) => e.stopPropagation()}
                className="pointer-events-none absolute right-3 top-1/2 z-30 flex -translate-y-1/2 items-center gap-2 select-none"
              >
                {/* Smooth GPU-style animated Side Action Drawer */}
                <div
                  aria-hidden={!(showSideMenu && !isEditMode)}
                  className={`flex flex-col gap-1 rounded-xl border border-white/15 bg-[#131720]/95 p-2 shadow-2xl backdrop-blur-md min-w-[195px] origin-right transition-all duration-200 ease-out ${
                    showSideMenu && !isEditMode
                      ? 'opacity-100 scale-100 translate-x-0 pointer-events-auto'
                      : 'opacity-0 scale-95 translate-x-3 pointer-events-none invisible'
                  }`}
                >
                  <button
                    type="button"
                    tabIndex={showSideMenu && !isEditMode ? 0 : -1}
                    onClick={() => {
                      setIsEditMode(true);
                      setShowSideMenu(false);
                    }}
                    className="flex items-center gap-2 rounded-lg bg-sky-500/15 px-3 py-2 text-xs font-semibold text-sky-300 hover:bg-sky-500/25 cursor-pointer text-left"
                  >
                    <Edit3 className="h-3.5 w-3.5" />
                    Enable Edit Mode
                  </button>
                  <button
                    type="button"
                    tabIndex={showSideMenu && !isEditMode ? 0 : -1}
                    onClick={() => {
                      setIsEditMode(true);
                      setShowAddModal(true);
                      setShowSideMenu(false);
                    }}
                    className="flex items-center gap-2 rounded-lg border border-white/8 px-3 py-1.5 text-xs text-slate-200 hover:bg-white/10 cursor-pointer text-left"
                  >
                    <Plus className="h-3.5 w-3.5 text-emerald-400" />
                    Add New Control
                  </button>
                  <button
                    type="button"
                    tabIndex={showSideMenu && !isEditMode ? 0 : -1}
                    onClick={() => {
                      onUpdateSettings({
                        ...settings,
                        swipeableEnabled: !settings.swipeableEnabled,
                      });
                    }}
                    className="flex items-center justify-between gap-3 rounded-lg border border-white/8 px-3 py-1.5 text-xs text-slate-200 hover:bg-white/10 cursor-pointer"
                  >
                    <span className="flex items-center gap-1.5">
                      <ArrowLeftRight className="h-3.5 w-3.5 text-slate-400" />
                      Swipeable
                    </span>
                    <span
                      className={`font-bold ${
                        settings.swipeableEnabled ? 'text-emerald-400' : 'text-slate-400'
                      }`}
                    >
                      {settings.swipeableEnabled ? 'ON' : 'OFF'}
                    </span>
                  </button>
                  <button
                    type="button"
                    tabIndex={showSideMenu && !isEditMode ? 0 : -1}
                    onClick={() => setIsVirtualCursorOn((v) => !v)}
                    className="flex items-center justify-between gap-3 rounded-lg border border-white/8 px-3 py-1.5 text-xs text-slate-200 hover:bg-white/10 cursor-pointer"
                  >
                    <span className="flex items-center gap-1.5">
                      <MousePointer2 className="h-3.5 w-3.5 text-slate-400" />
                      Virtual Mouse
                    </span>
                    <span
                      className={`font-bold ${
                        isVirtualCursorOn ? 'text-sky-300' : 'text-slate-400'
                      }`}
                    >
                      {isVirtualCursorOn ? 'ON' : 'OFF'}
                    </span>
                  </button>
                  <button
                    type="button"
                    tabIndex={showSideMenu && !isEditMode ? 0 : -1}
                    onClick={() => setIsOnScreenKeyboardOn((v) => !v)}
                    className="flex items-center justify-between gap-3 rounded-lg border border-white/8 px-3 py-1.5 text-xs text-slate-200 hover:bg-white/10 cursor-pointer"
                  >
                    <span className="flex items-center gap-1.5">
                      <Keyboard className="h-3.5 w-3.5 text-slate-400" />
                      Keyboard (IME)
                    </span>
                    <span
                      className={`font-bold ${
                        isOnScreenKeyboardOn ? 'text-amber-300' : 'text-slate-400'
                      }`}
                    >
                      {isOnScreenKeyboardOn ? 'ON' : 'OFF'}
                    </span>
                  </button>
                  <button
                    type="button"
                    tabIndex={showSideMenu && !isEditMode ? 0 : -1}
                    onClick={() => setIsHudVisible((v) => !v)}
                    className="flex items-center gap-2 rounded-lg border border-white/8 px-3 py-1.5 text-xs text-slate-200 hover:bg-white/10 cursor-pointer text-left"
                  >
                    {isHudVisible ? (
                      <Eye className="h-3.5 w-3.5" />
                    ) : (
                      <EyeOff className="h-3.5 w-3.5" />
                    )}
                    {isHudVisible ? 'Hide HUD' : 'Show HUD'}
                  </button>
                </div>

                {/* Circular Floating Ball & Quick Menu Trigger */}
                <div className="pointer-events-auto flex flex-col items-center gap-1.5">
                  <button
                    type="button"
                    data-testid="side-floating-ball"
                    onClick={() => {
                      if (isEditMode) {
                        setIsEditMode(false);
                        setSelectedButtonId(null);
                        setPropertiesButtonId(null);
                      } else {
                        setIsEditMode(true);
                        setShowSideMenu(false);
                      }
                    }}
                    onContextMenu={(e) => {
                      e.preventDefault();
                      setShowSideMenu((v) => !v);
                    }}
                    aria-label={isEditMode ? 'Save and return to normal use' : 'Enable Edit Mode'}
                    title={
                      isEditMode
                        ? 'Click to Save Changes & Return to normal play'
                        : 'Click to Enable Edit Mode (Drag, tap to edit properties, or add controls)'
                    }
                    className={`relative flex h-12 w-12 items-center justify-center rounded-full shadow-2xl transition-all duration-200 ease-out cursor-pointer ${
                      isEditMode
                        ? 'bg-emerald-500 text-slate-950 ring-4 ring-emerald-400/40 hover:bg-emerald-400 scale-105'
                        : 'border-2 border-sky-400/60 bg-[#141A24]/92 text-sky-300 hover:border-sky-400 hover:scale-105'
                    }`}
                  >
                    {isEditMode ? (
                      <Check className="h-6 w-6 stroke-[2.5]" />
                    ) : (
                      <Edit3 className="h-5 w-5" />
                    )}
                    <span
                      className={`absolute -bottom-1 rounded-full px-1.5 text-[9px] font-bold tracking-wider ${
                        isEditMode ? 'bg-slate-950 text-emerald-300' : 'bg-sky-500 text-slate-950'
                      }`}
                    >
                      {isEditMode ? 'SAVE' : 'EDIT'}
                    </span>
                  </button>

                  {!isEditMode && (
                    <button
                      type="button"
                      data-testid="floating-ball-menu-toggle"
                      aria-label={showSideMenu ? 'Collapse floating ball menu' : 'Expand floating ball menu'}
                      aria-expanded={showSideMenu}
                      onClick={() => setShowSideMenu((v) => !v)}
                      className="flex h-6 w-9 items-center justify-center rounded-full border border-white/15 bg-[#141A24]/90 text-slate-300 hover:border-sky-400/60 hover:text-sky-300 transition-colors cursor-pointer"
                    >
                      <MoreHorizontal className="h-3.5 w-3.5" />
                    </button>
                  )}
                </div>
              </div>

              {/* PojavLauncher-Style Top Control Editor Toolbar */}
              {isEditMode && (
                <PojavTopToolbar
                  profiles={profiles}
                  activeProfile={activeProfile}
                  isHidden={isToolbarHidden}
                  justSaved={justSaved}
                  onSelectProfile={onSelectProfile}
                  onOpenProfiles={() => setShowProfilesModal(true)}
                  onToggleHidden={() => setIsToolbarHidden((v) => !v)}
                  onOpenAdd={() => setShowAddModal(true)}
                  onSave={handleSaveProfileToolbar}
                  onOpenImport={() => setShowImportModal(true)}
                  onExport={() => onExportJson(activeProfile)}
                  onCloseEditMode={() => {
                    setIsEditMode(false);
                    setIsToolbarHidden(false);
                    setSelectedButtonId(null);
                    setPropertiesButtonId(null);
                  }}
                />
              )}

              {/* Simulated Android On-Screen Keyboard (IME) layer beneath floating overlay buttons */}
              {isOnScreenKeyboardOn && (
                <div
                  data-testid="on-screen-keyboard"
                  onPointerDown={(e) => e.stopPropagation()}
                  className="absolute inset-x-0 bottom-0 z-10 border-t border-white/15 bg-[#0F131B]/92 px-3 py-2 backdrop-blur-sm"
                >
                  <div className="mb-1.5 flex items-center justify-between gap-2 rounded-lg border border-white/10 bg-[#181E2B] px-2.5 py-1">
                    <span className="text-[10px] font-medium text-slate-400 shrink-0">
                      IME Chat:
                    </span>
                    <input
                      type="text"
                      aria-label="On-screen keyboard chat input"
                      value={imeInputText}
                      onChange={(e) => setImeInputText(e.target.value)}
                      className="min-w-0 flex-1 bg-transparent font-mono text-[11px] text-slate-100 focus:outline-none"
                    />
                  </div>
                  <div className="flex flex-col items-center gap-1">
                    {['QWERTYUIOP', 'ASDFGHJKL', 'ZXCVBNM'].map((row) => (
                      <div key={row} className="flex items-center justify-center gap-1">
                        {row.split('').map((ch) => (
                          <button
                            key={ch}
                            type="button"
                            onClick={() => {
                              setImeInputText((prev) => prev + ch.toLowerCase());
                              appendLog('KEY_DOWN', `IME_${ch}`, `Soft keyboard "${ch}"`);
                            }}
                            className="h-6 w-6 rounded bg-[#232B3B] font-mono text-[10px] font-medium text-slate-200 hover:bg-slate-600 cursor-pointer sm:h-7 sm:w-8"
                          >
                            {ch}
                          </button>
                        ))}
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* Floating Overlay Virtual Buttons, Drawers & Joystick */}
              {(isHudVisible || isEditMode) &&
                activeProfile.buttons.map((btn) => {
                  const leftPx = btn.xFraction * CANVAS_W;
                  const topPx = btn.yFraction * CANVAS_H;
                  const drawerChildren =
                    !isEditMode && btn.actionType === 'drawer' && openDrawerIds[btn.id]
                      ? resolveDrawerChildrenRects(btn, CANVAS_W, CANVAS_H, 1)
                      : [];

                  return (
                    <React.Fragment key={btn.id}>
                      {renderOverlayTile(btn, leftPx, topPx, btn.widthDp, btn.heightDp, false)}
                      {drawerChildren.map((item) =>
                        renderOverlayTile(
                          item.child,
                          item.leftPx,
                          item.topPx,
                          item.widthPx,
                          item.heightPx,
                          true
                        )
                      )}
                    </React.Fragment>
                  );
                })}

              {/* Virtual Mouse Cursor Pointer */}
              {isVirtualCursorOn && (
                <div
                  data-testid="virtual-cursor"
                  style={{
                    left: `${(virtualCursorPos.x / CANVAS_W) * 100}%`,
                    top: `${(virtualCursorPos.y / CANVAS_H) * 100}%`,
                    width: `${settings.virtualCursorSizeDp}px`,
                    height: `${settings.virtualCursorSizeDp}px`,
                  }}
                  className="pointer-events-none absolute z-30 -translate-x-1/2 -translate-y-1/2 rounded-full border-2 border-slate-950 bg-slate-100/90 shadow"
                />
              )}
            </div>
          </div>

          <div className="mt-2.5 flex flex-wrap items-center justify-between gap-2 text-xs text-slate-400">
            <p>
              {isEditMode
                ? 'Edit Mode: Drag any control to move, or tap a control to open PojavLauncher Control properties.'
                : 'Play Mode: Tap controls, drag the Joystick for WASD, tap Drawers to expand/collapse, or slide across swipeable keys (1–9).'}
            </p>
            <span className="font-mono text-slate-300 shrink-0">
              Hotbar Slot: {activeHotbarSlot}
            </span>
          </div>
        </div>

        {/* Right Side Panel: Button Inspector (Edit Mode) + Input Injector Event Stream */}
        <div className="space-y-4 xl:col-span-4">
          {isEditMode && selectedButton ? (
            <section className="rounded-2xl border border-white/8 bg-[#131720] p-5 space-y-4">
              <div className="flex items-center justify-between border-b border-white/6 pb-3">
                <div className="flex items-center gap-2">
                  <Edit3 className="h-4 w-4 text-emerald-400" />
                  <h2 className="font-display text-sm font-semibold text-slate-100">
                    Quick Inspector
                  </h2>
                </div>
                <div className="flex items-center gap-1.5">
                  <button
                    type="button"
                    onClick={() => setPropertiesButtonId(selectedButton.id)}
                    className="inline-flex items-center gap-1 rounded-lg border border-sky-500/35 bg-sky-500/15 px-2.5 py-1.5 text-xs font-semibold text-sky-300 hover:bg-sky-500/25 cursor-pointer"
                  >
                    <Sliders className="h-3.5 w-3.5" />
                    Properties
                  </button>
                  <button
                    type="button"
                    onClick={() => duplicateButtonById(selectedButton.id)}
                    aria-label="Clone button"
                    className="inline-flex items-center gap-1 rounded-lg border border-white/12 bg-[#1A202C] px-2.5 py-1.5 text-xs font-medium text-slate-200 hover:bg-white/10 cursor-pointer"
                  >
                    <Copy className="h-3.5 w-3.5" />
                  </button>
                  <button
                    type="button"
                    onClick={() => deleteButtonById(selectedButton.id)}
                    aria-label="Delete button"
                    className="rounded-lg border border-white/10 p-1.5 text-slate-400 hover:text-red-400 cursor-pointer"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-xs text-slate-400" htmlFor="btn-label-input">
                    Name
                  </label>
                  <input
                    id="btn-label-input"
                    type="text"
                    value={selectedButton.label}
                    onChange={(e) =>
                      updateSelectedButton({ label: e.target.value, name: e.target.value })
                    }
                    className="w-full rounded-lg border border-white/10 bg-[#0B0E14] px-2.5 py-1.5 text-xs text-slate-100 focus:border-emerald-500 focus:outline-none"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs text-slate-400" htmlFor="btn-key-select">
                    Key mapping
                  </label>
                  <button
                    id="btn-key-select"
                    type="button"
                    onClick={() => setStudioPickerTarget('quick_inspector')}
                    className="flex w-full items-center justify-between gap-2 rounded-lg border border-white/10 bg-[#0B0E14] px-2.5 py-1.5 text-left text-xs text-slate-100 hover:border-emerald-500/70 focus:border-emerald-500 focus:outline-none cursor-pointer"
                  >
                    <span className="truncate">
                      {findCatalogOption(
                        selectedButton.actionType,
                        selectedButton.keyCode,
                        selectedButton.mouseButton,
                        selectedButton.keyCodeName
                      )?.label ?? selectedButton.keyCodeName}
                    </span>
                    <ChevronDown className="h-3.5 w-3.5 shrink-0 text-slate-400" />
                  </button>
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <div className="mb-1 flex justify-between text-xs text-slate-400">
                    <span>Width</span>
                    <span className="font-mono">{selectedButton.widthDp}dp</span>
                  </div>
                  <input
                    type="range"
                    aria-label="Button width"
                    min={20}
                    max={180}
                    value={selectedButton.widthDp}
                    onChange={(e) => updateSelectedButton({ widthDp: Number(e.target.value) })}
                    className="w-full accent-emerald-500 cursor-pointer"
                  />
                </div>
                <div>
                  <div className="mb-1 flex justify-between text-xs text-slate-400">
                    <span>Height</span>
                    <span className="font-mono">{selectedButton.heightDp}dp</span>
                  </div>
                  <input
                    type="range"
                    aria-label="Button height"
                    min={20}
                    max={180}
                    value={selectedButton.heightDp}
                    onChange={(e) => updateSelectedButton({ heightDp: Number(e.target.value) })}
                    className="w-full accent-emerald-500 cursor-pointer"
                  />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <div className="mb-1 flex justify-between text-xs text-slate-400">
                    <span>Corner Radius</span>
                    <span className="font-mono">{selectedButton.cornerRadiusDp}dp</span>
                  </div>
                  <input
                    type="range"
                    aria-label="Corner radius"
                    min={0}
                    max={32}
                    value={selectedButton.cornerRadiusDp}
                    onChange={(e) =>
                      updateSelectedButton({ cornerRadiusDp: Number(e.target.value) })
                    }
                    className="w-full accent-emerald-500 cursor-pointer"
                  />
                </div>
                <div>
                  <div className="mb-1 flex justify-between text-xs text-slate-400">
                    <span>Opacity</span>
                    <span className="font-mono">{Math.round(selectedButton.bgOpacity * 100)}%</span>
                  </div>
                  <input
                    type="range"
                    aria-label="Background opacity"
                    min={0}
                    max={1}
                    step={0.05}
                    value={selectedButton.bgOpacity}
                    onChange={(e) => updateSelectedButton({ bgOpacity: Number(e.target.value) })}
                    className="w-full accent-emerald-500 cursor-pointer"
                  />
                </div>
              </div>

              <div className="flex items-center justify-between border-t border-white/6 pt-3">
                <span className="text-xs text-slate-300">Swipe / Slide-to-Activate</span>
                <button
                  type="button"
                  role="switch"
                  aria-checked={selectedButton.swipeable}
                  aria-label="Swipeable Slide-to-Activate"
                  onClick={() => updateSelectedButton({ swipeable: !selectedButton.swipeable })}
                  className={`relative inline-flex h-5 w-10 items-center rounded-full transition-colors cursor-pointer ${
                    selectedButton.swipeable ? 'bg-emerald-500' : 'bg-slate-700'
                  }`}
                >
                  <span
                    className={`inline-block h-3.5 w-3.5 transform rounded-full bg-white transition-transform ${
                      selectedButton.swipeable ? 'translate-x-5' : 'translate-x-1'
                    }`}
                  />
                </button>
              </div>

              {selectedButton.actionType === 'macro' && (
                <div className="space-y-3 border-t border-white/6 pt-3">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-semibold text-purple-300">
                      Macro Sequence ({selectedButton.macroSteps?.length ?? 0} steps)
                    </span>
                    <button
                      type="button"
                      onClick={() => {
                        const nextStep: MacroStep = {
                          id: `ms_${Date.now()}`,
                          action: 'tap',
                          targetType: 'key',
                          keyCode: 62,
                          keyCodeName: 'KEYCODE_SPACE',
                          mouseButton: 0,
                          label: 'SPACE',
                          delayMs: 45,
                        };
                        updateSelectedButton({
                          macroSteps: [...(selectedButton.macroSteps ?? []), nextStep],
                        });
                      }}
                      className="inline-flex items-center gap-1 rounded-md border border-purple-500/30 bg-purple-500/10 px-2 py-1 text-[11px] font-medium text-purple-200 hover:bg-purple-500/20 cursor-pointer"
                    >
                      <Plus className="h-3 w-3" />
                      Add Step
                    </button>
                  </div>

                  <div className="max-h-40 space-y-1.5 overflow-y-auto pr-1">
                    {(selectedButton.macroSteps ?? []).map((step, idx) => (
                      <div
                        key={step.id}
                        className="flex items-center gap-1.5 rounded-lg border border-white/8 bg-[#0B0E14] p-1.5"
                      >
                        <select
                          aria-label={`Macro step ${idx + 1} action`}
                          value={step.action}
                          onChange={(e) => {
                            const action = e.target.value as MacroStepAction;
                            const next = (selectedButton.macroSteps ?? []).map((s) =>
                              s.id === step.id ? { ...s, action } : s
                            );
                            updateSelectedButton({ macroSteps: next });
                          }}
                          className="rounded border border-white/10 bg-[#131720] px-1.5 py-1 text-[11px] text-slate-200"
                        >
                          <option value="tap">TAP</option>
                          <option value="down">DOWN</option>
                          <option value="up">UP</option>
                          <option value="delay">WAIT</option>
                        </select>

                        {step.action !== 'delay' && (
                          <button
                            type="button"
                            aria-label={`Macro step ${idx + 1} key`}
                            onClick={() =>
                              setStudioPickerTarget({ macroStepId: step.id, stepIndex: idx })
                            }
                            className="flex min-w-0 flex-1 items-center justify-between gap-1.5 rounded border border-white/10 bg-[#131720] px-2 py-1 text-left text-[11px] text-slate-200 hover:border-emerald-400/60 cursor-pointer"
                          >
                            <span className="truncate">
                              {findCatalogOption(
                                step.targetType,
                                step.keyCode,
                                step.mouseButton,
                                step.keyCodeName
                              )?.label ?? step.label}
                            </span>
                            <ChevronDown className="h-3 w-3 shrink-0 text-slate-400" />
                          </button>
                        )}

                        <input
                          type="number"
                          aria-label={`Macro step ${idx + 1} delay ms`}
                          min={10}
                          max={3000}
                          step={5}
                          value={step.delayMs}
                          onChange={(e) => {
                            const delayMs = Number(e.target.value) || 30;
                            const next = (selectedButton.macroSteps ?? []).map((s) =>
                              s.id === step.id ? { ...s, delayMs } : s
                            );
                            updateSelectedButton({ macroSteps: next });
                          }}
                          className="w-14 rounded border border-white/10 bg-[#131720] px-1.5 py-1 font-mono text-[11px] text-slate-200"
                        />

                        <button
                          type="button"
                          aria-label={`Remove macro step ${idx + 1}`}
                          onClick={() => {
                            const next = (selectedButton.macroSteps ?? []).filter(
                              (s) => s.id !== step.id
                            );
                            updateSelectedButton({ macroSteps: next });
                          }}
                          className="p-1 text-slate-400 hover:text-red-400 cursor-pointer"
                        >
                          <Trash2 className="h-3 w-3" />
                        </button>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </section>
          ) : (
            <section className="rounded-2xl border border-white/8 bg-[#131720] p-5">
              <div className="mb-3 flex items-center justify-between">
                <h2 className="font-display text-sm font-semibold text-slate-100">
                  Input Injector Stream
                </h2>
                <button
                  type="button"
                  onClick={() => setEventLogs([])}
                  className="text-xs text-slate-400 hover:text-slate-200 cursor-pointer"
                >
                  Clear
                </button>
              </div>

              {eventLogs.length === 0 ? (
                <div className="rounded-xl border border-white/6 bg-[#0B0E14] px-4 py-8 text-center text-xs text-slate-400">
                  Press any virtual button, expand the Combat drawer, or slide across the 1–9 hotbar
                  to inspect dispatched KeyEvent and MotionEvent calls.
                </div>
              ) : (
                <div className="max-h-[360px] space-y-1.5 overflow-y-auto pr-1">
                  {eventLogs.map((log) => (
                    <div
                      key={log.id}
                      className="flex items-center justify-between gap-2 rounded-lg border border-white/6 bg-[#0B0E14] px-3 py-2 font-mono text-[11px]"
                    >
                      <div className="flex items-center gap-2 truncate">
                        <span
                          className={
                            log.eventType.endsWith('DOWN')
                              ? 'text-emerald-400'
                              : log.eventType.endsWith('UP')
                              ? 'text-amber-300'
                              : 'text-sky-300'
                          }
                        >
                          {log.eventType}
                        </span>
                        <span className="text-slate-100">{log.code}</span>
                      </div>
                      <span className="text-slate-500 shrink-0">{log.backend}</span>
                    </div>
                  ))}
                </div>
              )}
            </section>
          )}
        </div>
      </div>

      {/* Modals */}
      {showProfilesModal && (
        <ProfilesModal
          profiles={profiles}
          activeProfileId={activeProfile.id}
          onSelectProfile={onSelectProfile}
          onCreateProfile={onCreateProfile}
          onDeleteProfile={onDeleteProfile}
          onClose={() => setShowProfilesModal(false)}
        />
      )}

      {showAddModal && (
        <AddControlModal
          onAddType={addControlByType}
          onClose={() => setShowAddModal(false)}
        />
      )}

      {showImportModal && (
        <ImportJsonModal
          onImport={onImportJsonText}
          onClose={() => setShowImportModal(false)}
        />
      )}

      {propertiesButton && (
        <ControlPropertiesModal
          button={propertiesButton}
          canvasW={CANVAS_W}
          canvasH={CANVAS_H}
          onApply={(updated) => {
            onUpdateProfile({
              ...activeProfile,
              buttons: activeProfile.buttons.map((b) =>
                b.id === updated.id ? updated : b
              ),
            });
            setPropertiesButtonId(null);
          }}
          onDuplicate={() => duplicateButtonById(propertiesButton.id)}
          onDelete={() => deleteButtonById(propertiesButton.id)}
          onClose={() => setPropertiesButtonId(null)}
        />
      )}
      {studioPickerTarget !== null && selectedButton && (() => {
        const isQuick = studioPickerTarget === 'quick_inspector';
        const macroStep =
          !isQuick
            ? (selectedButton.macroSteps ?? []).find(
                (s) => s.id === (studioPickerTarget as { macroStepId: string }).macroStepId
              )
            : null;
        return (
          <KeyMappingPickerModal
            title={
              isQuick
                ? 'Quick Inspector Key Mapping'
                : `Macro Step ${(studioPickerTarget as { stepIndex: number }).stepIndex + 1} Key`
            }
            scope={isQuick ? 'all' : 'key_or_mouse'}
            currentKeyCodeName={isQuick ? selectedButton.keyCodeName : macroStep?.keyCodeName}
            currentActionType={isQuick ? selectedButton.actionType : macroStep?.targetType}
            currentKeyCode={isQuick ? selectedButton.keyCode : macroStep?.keyCode}
            currentMouseButton={isQuick ? selectedButton.mouseButton : macroStep?.mouseButton}
            onSelect={(opt) => {
              if (isQuick) {
                updateSelectedButton({
                  label: shouldAutoFillControlLabel(selectedButton.label)
                    ? opt.shortLabel
                    : selectedButton.label,
                  name: shouldAutoFillControlLabel(selectedButton.name)
                    ? opt.shortLabel
                    : selectedButton.name,
                  actionType: opt.actionType,
                  keyCode: opt.keyCode,
                  keyCodeName: opt.keyCodeName,
                  mouseButton: opt.mouseButton,
                  macroSteps:
                    opt.actionType === 'macro' && !selectedButton.macroSteps?.length
                      ? MACRO_TEMPLATES[0].steps.map((s) => ({ ...s }))
                      : selectedButton.macroSteps,
                });
              } else {
                const targetId = (studioPickerTarget as { macroStepId: string }).macroStepId;
                const next = (selectedButton.macroSteps ?? []).map((s) =>
                  s.id === targetId
                    ? {
                        ...s,
                        targetType: (
                          opt.actionType === 'mouse_button' ? 'mouse_button' : 'key'
                        ) as 'key' | 'mouse_button',
                        keyCode: opt.keyCode,
                        keyCodeName: opt.keyCodeName,
                        mouseButton: opt.mouseButton,
                        label: opt.shortLabel,
                      }
                    : s
                );
                updateSelectedButton({ macroSteps: next });
              }
            }}
            onClose={() => setStudioPickerTarget(null)}
          />
        );
      })()}
    </div>
  );
};
