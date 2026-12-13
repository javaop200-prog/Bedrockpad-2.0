import {
  ControlButtonData,
  ControlProfile,
  DrawerOrientation,
  GlobalSettings,
  MacroStep,
} from '../types/controls';

export interface PojavControlData {
  name: string;
  keycodes: number[];
  dynamicX: string;
  dynamicY: string;
  width: number;
  height: number;
  bgColor: number;
  strokeColor: number;
  strokeWidth: number;
  cornerRadius: number;
  opacity: number;
  isToggle: boolean;
  isSwipeable: boolean;
  passThruEnabled: boolean;
  displayInGame: boolean;
  displayInMenu: boolean;
  isDynamicBtn: boolean;
  // Optional metadata preserved for BedrockPad round-trips (ignored by Pojav Gson)
  bedrockpadId?: string;
  bedrockpadName?: string;
  bedrockpadActionType?: ControlButtonData['actionType'];
  bedrockpadMacroSteps?: MacroStep[];
  bedrockpadMacroLoopWhileHeld?: boolean;
  bedrockpadSwipeGroup?: string | null;
  bedrockpadTapX?: number;
  bedrockpadTapY?: number;
}

export interface PojavDrawerData {
  properties: Partial<PojavControlData>;
  buttonProperties: Array<Partial<PojavControlData>>;
  orientation?: string;
  isOpen?: boolean;
}

export interface PojavJoystickData {
  dynamicX: string;
  dynamicY: string;
  width: number;
  height: number;
  bgColor: number;
  strokeColor: number;
  strokeWidth: number;
  opacity: number;
  forwardLock?: boolean;
  absolute?: boolean;
  displayInGame?: boolean;
  displayInMenu?: boolean;
  bedrockpadId?: string;
  bedrockpadName?: string;
  bedrockpadLabel?: string;
}

export interface PojavLayoutJson {
  version: number;
  scaledAt: number;
  mControlDataList: PojavControlData[];
  mDrawerDataList: PojavDrawerData[];
  mJoystickDataList: PojavJoystickData[];
  // Optional metadata for BedrockPad profile round-trip (ignored by Pojav Gson)
  name?: string;
  description?: string;
  settings?: GlobalSettings;
}

// PojavLauncher ControlData.SPECIALBTN_* constants
export const POJAV_SPECIAL = {
  KEYBOARD: -1,
  TOGGLECTRL: -2,
  MOUSEPRI: -3,
  MOUSESEC: -4,
  VIRTUALMOUSE: -5,
  MOUSEMID: -6,
  SCROLLUP: -7,
  SCROLLDOWN: -8,
  MENU: -9,
} as const;

// Bidirectional GLFW <-> Android KeyEvent keycode table
const GLFW_TO_ANDROID: Record<number, { keyCode: number; keyCodeName: string; defaultLabel: string }> = {
  32: { keyCode: 62, keyCodeName: 'KEYCODE_SPACE', defaultLabel: 'SPACE' },
  39: { keyCode: 75, keyCodeName: 'KEYCODE_APOSTROPHE', defaultLabel: "'" },
  44: { keyCode: 55, keyCodeName: 'KEYCODE_COMMA', defaultLabel: ',' },
  45: { keyCode: 69, keyCodeName: 'KEYCODE_MINUS', defaultLabel: '-' },
  46: { keyCode: 56, keyCodeName: 'KEYCODE_PERIOD', defaultLabel: '.' },
  47: { keyCode: 76, keyCodeName: 'KEYCODE_SLASH', defaultLabel: '/' },
  59: { keyCode: 74, keyCodeName: 'KEYCODE_SEMICOLON', defaultLabel: ';' },
  61: { keyCode: 70, keyCodeName: 'KEYCODE_EQUALS', defaultLabel: '=' },
  91: { keyCode: 71, keyCodeName: 'KEYCODE_LEFT_BRACKET', defaultLabel: '[' },
  92: { keyCode: 73, keyCodeName: 'KEYCODE_BACKSLASH', defaultLabel: '\\' },
  93: { keyCode: 72, keyCodeName: 'KEYCODE_RIGHT_BRACKET', defaultLabel: ']' },
  96: { keyCode: 68, keyCodeName: 'KEYCODE_GRAVE', defaultLabel: '`' },
  256: { keyCode: 111, keyCodeName: 'KEYCODE_ESCAPE', defaultLabel: 'ESC' },
  257: { keyCode: 66, keyCodeName: 'KEYCODE_ENTER', defaultLabel: 'ENTER' },
  258: { keyCode: 61, keyCodeName: 'KEYCODE_TAB', defaultLabel: 'TAB' },
  259: { keyCode: 67, keyCodeName: 'KEYCODE_DEL', defaultLabel: 'BKSP' },
  260: { keyCode: 124, keyCodeName: 'KEYCODE_INSERT', defaultLabel: 'INS' },
  261: { keyCode: 112, keyCodeName: 'KEYCODE_FORWARD_DEL', defaultLabel: 'DEL' },
  262: { keyCode: 22, keyCodeName: 'KEYCODE_DPAD_RIGHT', defaultLabel: 'RIGHT' },
  263: { keyCode: 21, keyCodeName: 'KEYCODE_DPAD_LEFT', defaultLabel: 'LEFT' },
  264: { keyCode: 20, keyCodeName: 'KEYCODE_DPAD_DOWN', defaultLabel: 'DOWN' },
  265: { keyCode: 19, keyCodeName: 'KEYCODE_DPAD_UP', defaultLabel: 'UP' },
  266: { keyCode: 92, keyCodeName: 'KEYCODE_PAGE_UP', defaultLabel: 'PGUP' },
  267: { keyCode: 93, keyCodeName: 'KEYCODE_PAGE_DOWN', defaultLabel: 'PGDN' },
  268: { keyCode: 122, keyCodeName: 'KEYCODE_MOVE_HOME', defaultLabel: 'HOME' },
  269: { keyCode: 123, keyCodeName: 'KEYCODE_MOVE_END', defaultLabel: 'END' },
  280: { keyCode: 115, keyCodeName: 'KEYCODE_CAPS_LOCK', defaultLabel: 'CAPS' },
  281: { keyCode: 116, keyCodeName: 'KEYCODE_SCROLL_LOCK', defaultLabel: 'SCRLK' },
  282: { keyCode: 143, keyCodeName: 'KEYCODE_NUM_LOCK', defaultLabel: 'NUMLK' },
  283: { keyCode: 120, keyCodeName: 'KEYCODE_SYSRQ', defaultLabel: 'PRTSC' },
  284: { keyCode: 121, keyCodeName: 'KEYCODE_BREAK', defaultLabel: 'PAUSE' },
  330: { keyCode: 158, keyCodeName: 'KEYCODE_NUMPAD_DOT', defaultLabel: 'NUM .' },
  331: { keyCode: 154, keyCodeName: 'KEYCODE_NUMPAD_DIVIDE', defaultLabel: 'NUM /' },
  332: { keyCode: 155, keyCodeName: 'KEYCODE_NUMPAD_MULTIPLY', defaultLabel: 'NUM *' },
  333: { keyCode: 156, keyCodeName: 'KEYCODE_NUMPAD_SUBTRACT', defaultLabel: 'NUM -' },
  334: { keyCode: 157, keyCodeName: 'KEYCODE_NUMPAD_ADD', defaultLabel: 'NUM +' },
  335: { keyCode: 160, keyCodeName: 'KEYCODE_NUMPAD_ENTER', defaultLabel: 'NUMENT' },
  336: { keyCode: 161, keyCodeName: 'KEYCODE_NUMPAD_EQUALS', defaultLabel: 'NUM =' },
  340: { keyCode: 59, keyCodeName: 'KEYCODE_SHIFT_LEFT', defaultLabel: 'SHIFT' },
  341: { keyCode: 113, keyCodeName: 'KEYCODE_CTRL_LEFT', defaultLabel: 'CTRL' },
  342: { keyCode: 57, keyCodeName: 'KEYCODE_ALT_LEFT', defaultLabel: 'ALT' },
  343: { keyCode: 117, keyCodeName: 'KEYCODE_META_LEFT', defaultLabel: 'WIN' },
  344: { keyCode: 60, keyCodeName: 'KEYCODE_SHIFT_RIGHT', defaultLabel: 'RSHIFT' },
  345: { keyCode: 114, keyCodeName: 'KEYCODE_CTRL_RIGHT', defaultLabel: 'RCTRL' },
  346: { keyCode: 58, keyCodeName: 'KEYCODE_ALT_RIGHT', defaultLabel: 'RALT' },
  347: { keyCode: 118, keyCodeName: 'KEYCODE_META_RIGHT', defaultLabel: 'RWIN' },
};

// Digits '0'..'9' (GLFW 48..57 <-> Android KEYCODE_0..KEYCODE_9 = 7..16)
for (let d = 0; d <= 9; d += 1) {
  GLFW_TO_ANDROID[48 + d] = {
    keyCode: 7 + d,
    keyCodeName: `KEYCODE_${d}`,
    defaultLabel: String(d),
  };
}

// Numpad '0'..'9' (GLFW 320..329 <-> Android KEYCODE_NUMPAD_0..9 = 144..153)
for (let d = 0; d <= 9; d += 1) {
  GLFW_TO_ANDROID[320 + d] = {
    keyCode: 144 + d,
    keyCodeName: `KEYCODE_NUMPAD_${d}`,
    defaultLabel: `NUM${d}`,
  };
}

// Letters 'A'..'Z' (GLFW 65..90 <-> Android KEYCODE_A..KEYCODE_Z = 29..54)
for (let i = 0; i < 26; i += 1) {
  const ch = String.fromCharCode(65 + i);
  GLFW_TO_ANDROID[65 + i] = {
    keyCode: 29 + i,
    keyCodeName: `KEYCODE_${ch}`,
    defaultLabel: ch,
  };
}

// Function keys F1..F12 (GLFW 290..301 <-> Android KEYCODE_F1..KEYCODE_F12 = 131..142)
for (let f = 1; f <= 12; f += 1) {
  GLFW_TO_ANDROID[289 + f] = {
    keyCode: 130 + f,
    keyCodeName: `KEYCODE_F${f}`,
    defaultLabel: `F${f}`,
  };
}

const ANDROID_TO_GLFW: Record<number, number> = {};
for (const [glfwStr, mapping] of Object.entries(GLFW_TO_ANDROID)) {
  if (!(mapping.keyCode in ANDROID_TO_GLFW)) {
    ANDROID_TO_GLFW[mapping.keyCode] = Number(glfwStr);
  }
}

export function glfwToAndroidKey(glfwCode: number): {
  actionType: ControlButtonData['actionType'];
  keyCode: number;
  keyCodeName: string;
  mouseButton: number;
  defaultLabel: string;
} {
  switch (glfwCode) {
    case POJAV_SPECIAL.MOUSEPRI:
      return { actionType: 'mouse_button', keyCode: 0, keyCodeName: 'BUTTON_PRIMARY', mouseButton: 1, defaultLabel: 'PRI' };
    case POJAV_SPECIAL.MOUSESEC:
      return { actionType: 'mouse_button', keyCode: 0, keyCodeName: 'BUTTON_SECONDARY', mouseButton: 2, defaultLabel: 'SEC' };
    case POJAV_SPECIAL.MOUSEMID:
      return { actionType: 'mouse_button', keyCode: 0, keyCodeName: 'BUTTON_TERTIARY', mouseButton: 4, defaultLabel: 'MMB' };
    case POJAV_SPECIAL.VIRTUALMOUSE:
      return { actionType: 'special_cursor', keyCode: 0, keyCodeName: 'VIRTUAL_CURSOR', mouseButton: 0, defaultLabel: 'Mouse' };
    case POJAV_SPECIAL.KEYBOARD:
      return { actionType: 'key', keyCode: 133, keyCodeName: 'KEYCODE_F3', mouseButton: 0, defaultLabel: 'Keyboard' };
    case POJAV_SPECIAL.TOGGLECTRL:
      return { actionType: 'key', keyCode: 131, keyCodeName: 'KEYCODE_F1', mouseButton: 0, defaultLabel: 'GUI' };
    case POJAV_SPECIAL.MENU:
      return { actionType: 'key', keyCode: 111, keyCodeName: 'KEYCODE_ESCAPE', mouseButton: 0, defaultLabel: 'ESC' };
    case POJAV_SPECIAL.SCROLLUP:
      return { actionType: 'key', keyCode: 92, keyCodeName: 'KEYCODE_PAGE_UP', mouseButton: 0, defaultLabel: 'SCR+' };
    case POJAV_SPECIAL.SCROLLDOWN:
      return { actionType: 'key', keyCode: 93, keyCodeName: 'KEYCODE_PAGE_DOWN', mouseButton: 0, defaultLabel: 'SCR-' };
    default: {
      const hit = GLFW_TO_ANDROID[glfwCode];
      if (hit) {
        return {
          actionType: 'key',
          keyCode: hit.keyCode,
          keyCodeName: hit.keyCodeName,
          mouseButton: 0,
          defaultLabel: hit.defaultLabel,
        };
      }
      return {
        actionType: 'key',
        keyCode: 62,
        keyCodeName: 'KEYCODE_SPACE',
        mouseButton: 0,
        defaultLabel: `K${glfwCode}`,
      };
    }
  }
}

export function androidToGlfwKey(
  actionType: ControlButtonData['actionType'],
  keyCode: number,
  mouseButton: number
): number {
  if (actionType === 'special_cursor') return POJAV_SPECIAL.VIRTUALMOUSE;
  if (actionType === 'mouse_button') {
    if (mouseButton === 2) return POJAV_SPECIAL.MOUSESEC;
    if (mouseButton === 4) return POJAV_SPECIAL.MOUSEMID;
    return POJAV_SPECIAL.MOUSEPRI;
  }
  return ANDROID_TO_GLFW[keyCode] ?? 32;
}

export function normalizeToArgbHex(
  rawHex: string,
  defaultOpacity = 0.52,
  fallback = '#4D000000'
): string {
  const clean = rawHex.trim().replace('#', '');
  if (/^[0-9a-fA-F]{8}$/.test(clean)) {
    return `#${clean.toUpperCase()}`;
  }
  if (/^[0-9a-fA-F]{6}$/.test(clean)) {
    const a = Math.min(255, Math.max(0, Math.round(defaultOpacity * 255)))
      .toString(16)
      .padStart(2, '0')
      .toUpperCase();
    return `#${a}${clean.toUpperCase()}`;
  }
  return fallback;
}

export function hexArgbToCssRgba(rawHex: string, opacityMultiplier = 1, fallbackRgb = '0, 0, 0'): string {
  const clean = rawHex.trim().replace('#', '');
  if (/^[0-9a-fA-F]{8}$/.test(clean)) {
    const aBase = parseInt(clean.slice(0, 2), 16) / 255;
    const r = parseInt(clean.slice(2, 4), 16);
    const g = parseInt(clean.slice(4, 6), 16);
    const b = parseInt(clean.slice(6, 8), 16);
    const alpha = Math.min(1, Math.max(0, aBase * opacityMultiplier));
    return `rgba(${r}, ${g}, ${b}, ${alpha.toFixed(3)})`;
  }
  if (/^[0-9a-fA-F]{6}$/.test(clean)) {
    const r = parseInt(clean.slice(0, 2), 16);
    const g = parseInt(clean.slice(2, 4), 16);
    const b = parseInt(clean.slice(4, 6), 16);
    const alpha = Math.min(1, Math.max(0, opacityMultiplier));
    return `rgba(${r}, ${g}, ${b}, ${alpha.toFixed(3)})`;
  }
  return `rgba(${fallbackRgb}, ${Math.min(1, Math.max(0, opacityMultiplier)).toFixed(3)})`;
}

export function packArgbInt(hex: string, opacity: number): number {
  const clean = hex.trim().replace('#', '');
  if (clean.length === 8 && /^[0-9a-fA-F]{8}$/.test(clean)) {
    const a = parseInt(clean.slice(0, 2), 16);
    const r = parseInt(clean.slice(2, 4), 16);
    const g = parseInt(clean.slice(4, 6), 16);
    const b = parseInt(clean.slice(6, 8), 16);
    return ((a << 24) | (r << 16) | (g << 8) | b) | 0;
  }
  const r = parseInt(clean.slice(0, 2), 16) || 0;
  const g = parseInt(clean.slice(2, 4), 16) || 0;
  const b = parseInt(clean.slice(4, 6), 16) || 0;
  const a = Math.min(255, Math.max(0, Math.round(opacity * 255)));
  return ((a << 24) | (r << 16) | (g << 8) | b) | 0;
}

export function unpackArgbInt(
  rawColor: unknown,
  fallbackHex = '#4D000000',
  fallbackOpacity = 0.52
): { hex: string; opacity: number } {
  if (typeof rawColor === 'string' && rawColor.startsWith('#')) {
    const clean = rawColor.slice(1).toUpperCase();
    if (/^[0-9A-F]{6}$/.test(clean)) {
      return { hex: normalizeToArgbHex(clean, fallbackOpacity), opacity: fallbackOpacity };
    }
    if (/^[0-9A-F]{8}$/.test(clean)) {
      const a = parseInt(clean.slice(0, 2), 16) / 255;
      return { hex: `#${clean}`, opacity: Number(a.toFixed(2)) };
    }
  }
  if (typeof rawColor === 'number' && Number.isFinite(rawColor)) {
    const u = rawColor >>> 0;
    const aByte = (u >>> 24) & 0xff;
    const a = aByte / 255;
    const aHex = aByte.toString(16).padStart(2, '0');
    const r = ((u >>> 16) & 0xff).toString(16).padStart(2, '0');
    const g = ((u >>> 8) & 0xff).toString(16).padStart(2, '0');
    const b = (u & 0xff).toString(16).padStart(2, '0');
    return {
      hex: `#${aHex}${r}${g}${b}`.toUpperCase(),
      opacity: a > 0 ? Number(a.toFixed(2)) : fallbackOpacity,
    };
  }
  return { hex: fallbackHex, opacity: fallbackOpacity };
}

/**
 * Safe recursive-descent arithmetic evaluator for PojavLauncher dynamicX / dynamicY expressions.
 * Supports +, -, *, /, unary +/-, parentheses, decimals, and ${screen_width}, ${screen_height},
 * ${width}, ${height}, ${margin}, ${preferred_scale}. Never invokes eval().
 */
export function evaluateDynamicExpression(
  expr: string | number | undefined,
  vars: {
    screen_width: number;
    screen_height: number;
    width: number;
    height: number;
    margin?: number;
    preferred_scale?: number;
  }
): number {
  if (typeof expr === 'number' && Number.isFinite(expr)) return expr;
  if (typeof expr !== 'string' || !expr.trim()) return 0;

  const substituted = expr.replace(/\$\{([a-zA-Z0-9_]+)\}/g, (_, key: string) => {
    switch (key) {
      case 'screen_width':
        return String(vars.screen_width);
      case 'screen_height':
        return String(vars.screen_height);
      case 'width':
        return String(vars.width);
      case 'height':
        return String(vars.height);
      case 'margin':
        return String(vars.margin ?? 4);
      case 'preferred_scale':
        return String(vars.preferred_scale ?? 1);
      default:
        return '0';
    }
  });

  let pos = 0;
  const src = substituted.replace(/\s+/g, '');

  function parseExpression(): number {
    let val = parseTerm();
    while (pos < src.length && (src[pos] === '+' || src[pos] === '-')) {
      const op = src[pos++];
      const rhs = parseTerm();
      val = op === '+' ? val + rhs : val - rhs;
    }
    return val;
  }

  function parseTerm(): number {
    let val = parseFactor();
    while (pos < src.length && (src[pos] === '*' || src[pos] === '/')) {
      const op = src[pos++];
      const rhs = parseFactor();
      if (op === '*') {
        val *= rhs;
      } else {
        val = rhs === 0 ? 0 : val / rhs;
      }
    }
    return val;
  }

  function parseFactor(): number {
    if (src[pos] === '+') {
      pos += 1;
      return parseFactor();
    }
    if (src[pos] === '-') {
      pos += 1;
      return -parseFactor();
    }
    if (src[pos] === '(') {
      pos += 1;
      const inner = parseExpression();
      if (src[pos] === ')') pos += 1;
      return inner;
    }
    const start = pos;
    while (pos < src.length && /[0-9.]/.test(src[pos])) {
      pos += 1;
    }
    if (start === pos) return 0;
    const parsed = Number(src.slice(start, pos));
    return Number.isFinite(parsed) ? parsed : 0;
  }

  const result = parseExpression();
  return Number.isFinite(result) ? result : 0;
}

export function isPojavControlJson(obj: Record<string, unknown>): boolean {
  return (
    Array.isArray(obj.mControlDataList) ||
    Array.isArray(obj.mJoystickDataList) ||
    Array.isArray(obj.mDrawerDataList) ||
    Array.isArray(obj.controls)
  );
}

const REF_CANVAS_W = 920;
const REF_CANVAS_H = 518;

function convertPojavControlItem(
  raw: Record<string, unknown>,
  idx: number,
  scaleFactor: number
): ControlButtonData {
  const rawName = typeof raw.name === 'string' && raw.name.trim() ? raw.name.trim() : `Key ${idx + 1}`;
  const rawW = typeof raw.width === 'number' && raw.width > 0 ? raw.width * scaleFactor : 58;
  const rawH = typeof raw.height === 'number' && raw.height > 0 ? raw.height * scaleFactor : 56;
  const widthDp = Math.min(280, Math.max(20, Number(rawW.toFixed(1))));
  const heightDp = Math.min(280, Math.max(20, Number(rawH.toFixed(1))));

  const vars = {
    screen_width: REF_CANVAS_W,
    screen_height: REF_CANVAS_H,
    width: widthDp,
    height: heightDp,
    margin: 4,
    preferred_scale: scaleFactor,
  };

  const xExpr = typeof raw.dynamicX === 'string' ? raw.dynamicX.trim() : '';
  const yExpr = typeof raw.dynamicY === 'string' ? raw.dynamicY.trim() : '';

  let xPx = 0;
  if (xExpr) {
    xPx = evaluateDynamicExpression(xExpr, vars);
  } else if (typeof raw.x === 'number') {
    xPx = raw.x <= 1 ? raw.x * REF_CANVAS_W : raw.x;
  }

  let yPx = 0;
  if (yExpr) {
    yPx = evaluateDynamicExpression(yExpr, vars);
  } else if (typeof raw.y === 'number') {
    yPx = raw.y <= 1 ? raw.y * REF_CANVAS_H : raw.y;
  }

  const xFraction = Number(
    Math.min(1 - widthDp / REF_CANVAS_W, Math.max(0, xPx / REF_CANVAS_W)).toFixed(4)
  );
  const yFraction = Number(
    Math.min(1 - heightDp / REF_CANVAS_H, Math.max(0, yPx / REF_CANVAS_H)).toFixed(4)
  );

  const rawKeycodes = Array.isArray(raw.keycodes)
    ? raw.keycodes.filter((k): k is number => typeof k === 'number' && k !== 0)
    : typeof raw.key === 'number' && raw.key !== 0
    ? [raw.key]
    : [];

  const unpackedBg = unpackArgbInt(raw.bgColor, '#4D000000', 0.52);
  const unpackedStroke = unpackArgbInt(raw.strokeColor, '#FFFFFFFF', 1);
  const opacity =
    typeof raw.opacity === 'number' && Number.isFinite(raw.opacity)
      ? Math.min(1, Math.max(0, raw.opacity))
      : unpackedBg.opacity;

  const cornerRadiusDp =
    typeof raw.cornerRadius === 'number' && Number.isFinite(raw.cornerRadius)
      ? Math.min(999, Math.max(0, Number(raw.cornerRadius)))
      : 2;
  const strokeWidthDp =
    typeof raw.strokeWidth === 'number' && Number.isFinite(raw.strokeWidth)
      ? Math.min(8, Math.max(0, Number(raw.strokeWidth)))
      : 1;

  let actionType: ControlButtonData['actionType'] = 'key';
  let keyCode = 62;
  let keyCodeName = 'KEYCODE_SPACE';
  let mouseButton = 0;
  let macroSteps: MacroStep[] | undefined;

  if (raw.bedrockpadActionType === 'touch_point') {
    actionType = 'touch_point';
    keyCode = 0;
    keyCodeName = 'TOUCH_POINT';
  } else if (Array.isArray(raw.bedrockpadMacroSteps) && raw.bedrockpadMacroSteps.length > 0) {
    actionType = 'macro';
    keyCode = 0;
    keyCodeName = 'MACRO_SEQUENCE';
    macroSteps = raw.bedrockpadMacroSteps as MacroStep[];
  } else if (rawKeycodes.length > 1) {
    actionType = 'macro';
    keyCode = 0;
    keyCodeName = 'MACRO_SEQUENCE';
    macroSteps = rawKeycodes.map((glfwCode, stepIdx) => {
      const mapped = glfwToAndroidKey(glfwCode);
      return {
        id: `pojav_ms_${idx}_${stepIdx}`,
        action: 'tap',
        targetType: mapped.actionType === 'mouse_button' ? 'mouse_button' : 'key',
        keyCode: mapped.keyCode,
        keyCodeName: mapped.keyCodeName,
        mouseButton: mapped.mouseButton,
        label: mapped.defaultLabel,
        delayMs: stepIdx === 0 ? 90 : 40,
      };
    });
  } else {
    const primaryCode = rawKeycodes[0] ?? 32;
    const mapped = glfwToAndroidKey(primaryCode);
    actionType =
      raw.bedrockpadActionType === 'special_cursor' ? 'special_cursor' : mapped.actionType;
    keyCode = mapped.keyCode;
    keyCodeName = mapped.keyCodeName;
    mouseButton = mapped.mouseButton;
  }

  return {
    id:
      typeof raw.bedrockpadId === 'string' && raw.bedrockpadId
        ? raw.bedrockpadId
        : `pojav_btn_${idx}_${Date.now().toString(36)}`,
    name:
      typeof raw.bedrockpadName === 'string' && raw.bedrockpadName
        ? raw.bedrockpadName
        : rawName,
    label: rawName,
    actionType,
    keyCode,
    keyCodeName,
    mouseButton,
    xFraction,
    yFraction,
    xExpression: xExpr || `${xFraction.toFixed(4)} * \${screen_width}`,
    yExpression: yExpr || `${yFraction.toFixed(4)} * \${screen_height}`,
    widthDp,
    heightDp,
    cornerRadiusDp,
    bgOpacity: Number(opacity.toFixed(2)),
    bgColorHex: unpackedBg.hex,
    strokeWidthDp,
    strokeColorHex: unpackedStroke.hex,
    textColorHex: '#FFFFFFFF',
    triggerMode: raw.isToggle ? 'toggle' : 'momentary',
    swipeable: Boolean(raw.isSwipeable),
    swipeGroup: typeof raw.bedrockpadSwipeGroup === 'string' ? raw.bedrockpadSwipeGroup : null,
    macroSteps,
    macroLoopWhileHeld: Boolean(raw.bedrockpadMacroLoopWhileHeld),
    tapXFraction: typeof raw.bedrockpadTapX === 'number' ? Math.min(1, Math.max(0, raw.bedrockpadTapX)) : 0.5,
    tapYFraction: typeof raw.bedrockpadTapY === 'number' ? Math.min(1, Math.max(0, raw.bedrockpadTapY)) : 0.5,
  };
}

function convertPojavJoystickItem(
  raw: Record<string, unknown>,
  idx: number,
  scaleFactor: number
): ControlButtonData {
  const rawW = typeof raw.width === 'number' && raw.width > 0 ? raw.width * scaleFactor : 128;
  const rawH = typeof raw.height === 'number' && raw.height > 0 ? raw.height * scaleFactor : 128;
  const widthDp = Math.min(280, Math.max(64, Number(rawW.toFixed(1))));
  const heightDp = Math.min(280, Math.max(64, Number(rawH.toFixed(1))));

  const vars = {
    screen_width: REF_CANVAS_W,
    screen_height: REF_CANVAS_H,
    width: widthDp,
    height: heightDp,
    margin: 4,
    preferred_scale: scaleFactor,
  };

  const xExpr = typeof raw.dynamicX === 'string' ? raw.dynamicX.trim() : '0.08 * ${screen_width}';
  const yExpr = typeof raw.dynamicY === 'string' ? raw.dynamicY.trim() : '0.48 * ${screen_height}';
  const xPx = evaluateDynamicExpression(xExpr, vars);
  const yPx = evaluateDynamicExpression(yExpr, vars);

  const xFraction = Number(
    Math.min(1 - widthDp / REF_CANVAS_W, Math.max(0, xPx / REF_CANVAS_W)).toFixed(4)
  );
  const yFraction = Number(
    Math.min(1 - heightDp / REF_CANVAS_H, Math.max(0, yPx / REF_CANVAS_H)).toFixed(4)
  );

  const unpackedBg = unpackArgbInt(raw.bgColor, '#4D000000', 0.46);
  const unpackedStroke = unpackArgbInt(raw.strokeColor, '#88FFFFFF', 1);
  const opacity =
    typeof raw.opacity === 'number' && Number.isFinite(raw.opacity)
      ? Math.min(1, Math.max(0, raw.opacity))
      : unpackedBg.opacity;

  return {
    id:
      typeof raw.bedrockpadId === 'string' && raw.bedrockpadId
        ? raw.bedrockpadId
        : `pojav_stick_${idx}`,
    name:
      typeof raw.bedrockpadName === 'string' && raw.bedrockpadName
        ? raw.bedrockpadName
        : 'Joystick',
    label:
      typeof raw.bedrockpadLabel === 'string' && raw.bedrockpadLabel
        ? raw.bedrockpadLabel
        : 'STICK',
    actionType: 'joystick',
    keyCode: 0,
    keyCodeName: 'JOYSTICK_WASD',
    mouseButton: 0,
    xFraction,
    yFraction,
    xExpression: xExpr,
    yExpression: yExpr,
    widthDp,
    heightDp,
    cornerRadiusDp: 999,
    bgOpacity: Number(opacity.toFixed(2)),
    bgColorHex: unpackedBg.hex,
    strokeWidthDp: typeof raw.strokeWidth === 'number' ? Math.min(8, Math.max(0, raw.strokeWidth)) : 1,
    strokeColorHex: unpackedStroke.hex,
    textColorHex: '#FFFFFFFF',
    triggerMode: 'momentary',
    swipeable: false,
    swipeGroup: null,
  };
}

export function parsePojavControlJson(
  obj: Record<string, unknown>,
  generateId: () => string
): { profile: ControlProfile; settings?: Partial<GlobalSettings> } {
  const scaledAt = typeof obj.scaledAt === 'number' && obj.scaledAt > 0 ? obj.scaledAt : 100;
  const scaleFactor = scaledAt > 10 ? scaledAt / 100 : scaledAt;

  const rawControls = Array.isArray(obj.mControlDataList)
    ? obj.mControlDataList
    : Array.isArray(obj.controls)
    ? obj.controls
    : [];

  const buttons: ControlButtonData[] = [];

  rawControls.forEach((item, idx) => {
    if (item && typeof item === 'object') {
      buttons.push(convertPojavControlItem(item as Record<string, unknown>, idx, scaleFactor));
    }
  });

  // Preserve Pojav drawers (mDrawerDataList) with nested child controls & orientation
  if (Array.isArray(obj.mDrawerDataList)) {
    obj.mDrawerDataList.forEach((drawer, dIdx) => {
      if (!drawer || typeof drawer !== 'object') return;
      const d = drawer as Record<string, unknown>;
      const propsRaw = (d.properties && typeof d.properties === 'object' ? d.properties : {}) as Record<string, unknown>;
      const childrenRaw = Array.isArray(d.buttonProperties) ? d.buttonProperties : [];
      const orientationRaw = typeof d.orientation === 'string' ? d.orientation.toUpperCase() : 'VERTICAL';
      const drawerOrientation: DrawerOrientation =
        orientationRaw === 'HORIZONTAL' ||
        orientationRaw === 'UP' ||
        orientationRaw === 'DOWN' ||
        orientationRaw === 'LEFT' ||
        orientationRaw === 'RIGHT'
          ? orientationRaw
          : 'VERTICAL';

      const drawerButtons: ControlButtonData[] = [];
      childrenRaw.forEach((child, cIdx) => {
        if (child && typeof child === 'object') {
          drawerButtons.push(
            convertPojavControlItem(child as Record<string, unknown>, 500 + dIdx * 20 + cIdx, scaleFactor)
          );
        }
      });

      const header = convertPojavControlItem(propsRaw, 400 + dIdx, scaleFactor);
      buttons.push({
        ...header,
        actionType: 'drawer',
        keyCode: 0,
        keyCodeName: 'DRAWER_STACK',
        mouseButton: 0,
        label: header.label || `Drawer ${dIdx + 1}`,
        drawerOrientation,
        drawerButtons,
      });
    });
  }

  // Convert Pojav analog joysticks (mJoystickDataList)
  if (Array.isArray(obj.mJoystickDataList)) {
    obj.mJoystickDataList.forEach((stick, sIdx) => {
      if (stick && typeof stick === 'object') {
        buttons.push(convertPojavJoystickItem(stick as Record<string, unknown>, sIdx, scaleFactor));
      }
    });
  }

  if (buttons.length === 0) {
    throw new Error('PojavLauncher JSON contains no buttons, drawers, or joysticks.');
  }

  const versionNum =
    typeof obj.version === 'number'
      ? obj.version
      : typeof obj.mLayoutVersion === 'number'
      ? obj.mLayoutVersion
      : 8;

  const profile: ControlProfile = {
    id: generateId(),
    name:
      typeof obj.name === 'string' && obj.name.trim()
        ? obj.name.trim()
        : `Pojav Layout v${versionNum}`,
    description:
      typeof obj.description === 'string' && obj.description.trim()
        ? obj.description.trim()
        : `Imported original PojavLauncher JSON (${buttons.length} controls)`,
    version: versionNum,
    buttons,
    updatedAtEpochMs: Date.now(),
  };

  const settings =
    obj.settings && typeof obj.settings === 'object' ? (obj.settings as Partial<GlobalSettings>) : undefined;

  return { profile, settings };
}

function toPojavControlData(btn: ControlButtonData): PojavControlData {
  let keycodes: [number, number, number, number] = [0, 0, 0, 0];
  if (btn.actionType === 'macro' && btn.macroSteps && btn.macroSteps.length > 0) {
    const codes = btn.macroSteps
      .filter((s) => s.action !== 'delay')
      .slice(0, 4)
      .map((s) => androidToGlfwKey(s.targetType, s.keyCode, s.mouseButton));
    keycodes = [codes[0] ?? 0, codes[1] ?? 0, codes[2] ?? 0, codes[3] ?? 0];
  } else {
    keycodes = [androidToGlfwKey(btn.actionType, btn.keyCode, btn.mouseButton), 0, 0, 0];
  }

  const dynX = btn.xExpression?.trim() || `${btn.xFraction.toFixed(4)} * \${screen_width}`;
  const dynY = btn.yExpression?.trim() || `${btn.yFraction.toFixed(4)} * \${screen_height}`;

  return {
    name: btn.label,
    keycodes,
    dynamicX: dynX,
    dynamicY: dynY,
    width: btn.widthDp,
    height: btn.heightDp,
    bgColor: packArgbInt(btn.bgColorHex, btn.bgOpacity),
    strokeColor: packArgbInt(btn.strokeColorHex, 1),
    strokeWidth: btn.strokeWidthDp,
    cornerRadius: btn.cornerRadiusDp,
    opacity: btn.bgOpacity,
    isToggle: btn.triggerMode === 'toggle',
    isSwipeable: btn.swipeable,
    passThruEnabled: false,
    displayInGame: true,
    displayInMenu: true,
    isDynamicBtn: false,
    bedrockpadId: btn.id,
    bedrockpadName: btn.name,
    bedrockpadActionType: btn.actionType,
    bedrockpadMacroSteps: btn.macroSteps,
    bedrockpadMacroLoopWhileHeld: btn.macroLoopWhileHeld,
    bedrockpadSwipeGroup: btn.swipeGroup,
    bedrockpadTapX: btn.tapXFraction,
    bedrockpadTapY: btn.tapYFraction,
  };
}

export function serializeProfileToPojavJson(
  profile: ControlProfile,
  settings: GlobalSettings
): PojavLayoutJson {
  const mControlDataList: PojavControlData[] = [];
  const mDrawerDataList: PojavDrawerData[] = [];
  const mJoystickDataList: PojavJoystickData[] = [];

  for (const btn of profile.buttons) {
    if (btn.actionType === 'joystick') {
      mJoystickDataList.push({
        dynamicX: btn.xExpression?.trim() || `${btn.xFraction.toFixed(4)} * \${screen_width}`,
        dynamicY: btn.yExpression?.trim() || `${btn.yFraction.toFixed(4)} * \${screen_height}`,
        width: btn.widthDp,
        height: btn.heightDp,
        bgColor: packArgbInt(btn.bgColorHex, btn.bgOpacity),
        strokeColor: packArgbInt(btn.strokeColorHex, 1),
        strokeWidth: btn.strokeWidthDp,
        opacity: btn.bgOpacity,
        forwardLock: false,
        absolute: false,
        displayInGame: true,
        displayInMenu: false,
        bedrockpadId: btn.id,
        bedrockpadName: btn.name,
        bedrockpadLabel: btn.label,
      });
      continue;
    }

    if (btn.actionType === 'drawer') {
      mDrawerDataList.push({
        properties: toPojavControlData(btn),
        orientation: btn.drawerOrientation ?? 'VERTICAL',
        isOpen: false,
        buttonProperties: (btn.drawerButtons ?? []).map((child) => toPojavControlData(child)),
      });
      continue;
    }

    mControlDataList.push(toPojavControlData(btn));
  }

  return {
    version: 8,
    scaledAt: 100,
    mControlDataList,
    mDrawerDataList,
    mJoystickDataList,
    name: profile.name,
    description: profile.description,
    settings,
  };
}
