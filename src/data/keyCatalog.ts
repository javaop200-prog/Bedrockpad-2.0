import { ActionType, KeyCategory, KeyOption } from '../types/controls';

export interface KeyCategoryTab {
  id: 'all' | KeyCategory;
  label: string;
}

export const KEY_CATEGORY_TABS: KeyCategoryTab[] = [
  { id: 'all', label: 'All' },
  { id: 'letters', label: 'Letters' },
  { id: 'numbers', label: 'Numbers' },
  { id: 'functions', label: 'Functions' },
  { id: 'modifiers', label: 'Modifiers' },
  { id: 'navigation', label: 'Navigation' },
  { id: 'symbols', label: 'Symbols' },
  { id: 'numpad', label: 'Numpad' },
  { id: 'mouse_special', label: 'Mouse & Special' },
];

export type KeyPickerScope = 'all' | 'drawer_child' | 'key_or_mouse';

const LETTERS_ORDER = 'WASDQEFTBCGHIJKLMNOPRUVXYZ'.split('');
const LETTER_HINTS: Record<string, string> = {
  W: 'Forward',
  A: 'Left',
  S: 'Back',
  D: 'Right',
  Q: 'Drop',
  E: 'Inventory',
  F: 'Offhand',
  T: 'Chat',
};

const FUNCTION_HINTS: Record<number, string> = {
  1: 'Hide GUI',
  3: 'Debug',
  5: 'View',
  11: 'Fullscreen',
};

export const KEY_CODE_CATALOG: KeyOption[] = [
  // Modifiers & Lock Keys
  {
    label: 'Left Shift (Sneak)',
    shortLabel: 'SHIFT',
    keyCode: 59,
    keyCodeName: 'KEYCODE_SHIFT_LEFT',
    actionType: 'key',
    mouseButton: 0,
    category: 'modifiers',
    aliases: ['shift', 'lshift', 'sneak', 'left shift'],
  },
  {
    label: 'Right Shift',
    shortLabel: 'RSHIFT',
    keyCode: 60,
    keyCodeName: 'KEYCODE_SHIFT_RIGHT',
    actionType: 'key',
    mouseButton: 0,
    category: 'modifiers',
    aliases: ['rshift', 'right shift', 'shift'],
  },
  {
    label: 'Left Ctrl (Sprint)',
    shortLabel: 'CTRL',
    keyCode: 113,
    keyCodeName: 'KEYCODE_CTRL_LEFT',
    actionType: 'key',
    mouseButton: 0,
    category: 'modifiers',
    aliases: ['ctrl', 'control', 'lctrl', 'sprint', 'left ctrl'],
  },
  {
    label: 'Right Ctrl',
    shortLabel: 'RCTRL',
    keyCode: 114,
    keyCodeName: 'KEYCODE_CTRL_RIGHT',
    actionType: 'key',
    mouseButton: 0,
    category: 'modifiers',
    aliases: ['rctrl', 'right ctrl', 'control'],
  },
  {
    label: 'Left Alt',
    shortLabel: 'ALT',
    keyCode: 57,
    keyCodeName: 'KEYCODE_ALT_LEFT',
    actionType: 'key',
    mouseButton: 0,
    category: 'modifiers',
    aliases: ['alt', 'lalt', 'left alt', 'option'],
  },
  {
    label: 'Right Alt (AltGr)',
    shortLabel: 'RALT',
    keyCode: 58,
    keyCodeName: 'KEYCODE_ALT_RIGHT',
    actionType: 'key',
    mouseButton: 0,
    category: 'modifiers',
    aliases: ['ralt', 'altgr', 'right alt'],
  },
  {
    label: 'Tab (Players)',
    shortLabel: 'TAB',
    keyCode: 61,
    keyCodeName: 'KEYCODE_TAB',
    actionType: 'key',
    mouseButton: 0,
    category: 'modifiers',
    aliases: ['tab', 'players'],
  },
  {
    label: 'Caps Lock',
    shortLabel: 'CAPS',
    keyCode: 115,
    keyCodeName: 'KEYCODE_CAPS_LOCK',
    actionType: 'key',
    mouseButton: 0,
    category: 'modifiers',
    aliases: ['caps', 'caps lock', 'capslock'],
  },
  {
    label: 'Left Meta (Win / Super)',
    shortLabel: 'WIN',
    keyCode: 117,
    keyCodeName: 'KEYCODE_META_LEFT',
    actionType: 'key',
    mouseButton: 0,
    category: 'modifiers',
    aliases: ['meta', 'win', 'super', 'cmd', 'left meta'],
  },
  {
    label: 'Right Meta (Win / Super)',
    shortLabel: 'RWIN',
    keyCode: 118,
    keyCodeName: 'KEYCODE_META_RIGHT',
    actionType: 'key',
    mouseButton: 0,
    category: 'modifiers',
    aliases: ['rmeta', 'rwin', 'right meta', 'super'],
  },

  // Navigation & Editing
  {
    label: 'Space (Jump)',
    shortLabel: 'SPACE',
    keyCode: 62,
    keyCodeName: 'KEYCODE_SPACE',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['space', 'jump', 'spacebar'],
  },
  {
    label: 'Enter (Return)',
    shortLabel: 'ENTER',
    keyCode: 66,
    keyCodeName: 'KEYCODE_ENTER',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['enter', 'return'],
  },
  {
    label: 'Esc (Pause / Back)',
    shortLabel: 'ESC',
    keyCode: 111,
    keyCodeName: 'KEYCODE_ESCAPE',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['esc', 'escape', 'pause', 'back'],
  },
  {
    label: 'Backspace',
    shortLabel: 'BKSP',
    keyCode: 67,
    keyCodeName: 'KEYCODE_DEL',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['backspace', 'bksp', 'del'],
  },
  {
    label: 'Delete (Forward Del)',
    shortLabel: 'DEL',
    keyCode: 112,
    keyCodeName: 'KEYCODE_FORWARD_DEL',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['delete', 'del', 'forward del', 'forward_del'],
  },
  {
    label: 'Insert',
    shortLabel: 'INS',
    keyCode: 124,
    keyCodeName: 'KEYCODE_INSERT',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['insert', 'ins'],
  },
  {
    label: 'Home',
    shortLabel: 'HOME',
    keyCode: 122,
    keyCodeName: 'KEYCODE_MOVE_HOME',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['home', 'move_home'],
  },
  {
    label: 'End',
    shortLabel: 'END',
    keyCode: 123,
    keyCodeName: 'KEYCODE_MOVE_END',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['end', 'move_end'],
  },
  {
    label: 'Page Up',
    shortLabel: 'PGUP',
    keyCode: 92,
    keyCodeName: 'KEYCODE_PAGE_UP',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['page up', 'pgup', 'pageup'],
  },
  {
    label: 'Page Down',
    shortLabel: 'PGDN',
    keyCode: 93,
    keyCodeName: 'KEYCODE_PAGE_DOWN',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['page down', 'pgdn', 'pagedown'],
  },
  {
    label: 'Up Arrow',
    shortLabel: 'UP',
    keyCode: 19,
    keyCodeName: 'KEYCODE_DPAD_UP',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['up', 'arrow up', 'dpad up'],
  },
  {
    label: 'Down Arrow',
    shortLabel: 'DOWN',
    keyCode: 20,
    keyCodeName: 'KEYCODE_DPAD_DOWN',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['down', 'arrow down', 'dpad down'],
  },
  {
    label: 'Left Arrow',
    shortLabel: 'LEFT',
    keyCode: 21,
    keyCodeName: 'KEYCODE_DPAD_LEFT',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['left', 'arrow left', 'dpad left'],
  },
  {
    label: 'Right Arrow',
    shortLabel: 'RIGHT',
    keyCode: 22,
    keyCodeName: 'KEYCODE_DPAD_RIGHT',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['right', 'arrow right', 'dpad right'],
  },
  {
    label: 'Print Screen (SysRq)',
    shortLabel: 'PRTSC',
    keyCode: 120,
    keyCodeName: 'KEYCODE_SYSRQ',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['print screen', 'prtsc', 'sysrq', 'screenshot'],
  },
  {
    label: 'Scroll Lock',
    shortLabel: 'SCRLK',
    keyCode: 116,
    keyCodeName: 'KEYCODE_SCROLL_LOCK',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['scroll lock', 'scrlk'],
  },
  {
    label: 'Pause / Break',
    shortLabel: 'PAUSE',
    keyCode: 121,
    keyCodeName: 'KEYCODE_BREAK',
    actionType: 'key',
    mouseButton: 0,
    category: 'navigation',
    aliases: ['pause', 'break'],
  },

  // Letters A-Z (Minecraft movement/actions first, then alphabetical)
  ...LETTERS_ORDER.map((ch) => {
    const code = 29 + (ch.charCodeAt(0) - 65);
    const hint = LETTER_HINTS[ch];
    return {
      label: hint ? `${ch} (${hint})` : ch,
      shortLabel: ch,
      keyCode: code,
      keyCodeName: `KEYCODE_${ch}`,
      actionType: 'key' as const,
      mouseButton: 0,
      category: 'letters' as const,
      aliases: hint ? [ch.toLowerCase(), hint.toLowerCase()] : [ch.toLowerCase()],
    };
  }),

  // Top-row Numbers 1-9, 0
  ...[1, 2, 3, 4, 5, 6, 7, 8, 9, 0].map((digit) => ({
    label: digit === 0 ? '0' : `${digit} (Hotbar ${digit})`,
    shortLabel: String(digit),
    keyCode: 7 + digit,
    keyCodeName: `KEYCODE_${digit}`,
    actionType: 'key' as const,
    mouseButton: 0,
    category: 'numbers' as const,
    aliases: [String(digit), digit === 0 ? 'zero' : `hotbar ${digit}`],
  })),

  // Function keys F1-F12
  ...Array.from({ length: 12 }, (_, i) => {
    const f = i + 1;
    const hint = FUNCTION_HINTS[f];
    return {
      label: hint ? `F${f} (${hint})` : `F${f}`,
      shortLabel: `F${f}`,
      keyCode: 130 + f,
      keyCodeName: `KEYCODE_F${f}`,
      actionType: 'key' as const,
      mouseButton: 0,
      category: 'functions' as const,
      aliases: hint ? [`f${f}`, hint.toLowerCase()] : [`f${f}`],
    };
  }),

  // Punctuation & Symbols
  {
    label: '- (Minus / Hyphen)',
    shortLabel: '-',
    keyCode: 69,
    keyCodeName: 'KEYCODE_MINUS',
    actionType: 'key',
    mouseButton: 0,
    category: 'symbols',
    aliases: ['-', 'minus', 'hyphen', 'dash', 'underscore'],
  },
  {
    label: '= (Equals / Plus)',
    shortLabel: '=',
    keyCode: 70,
    keyCodeName: 'KEYCODE_EQUALS',
    actionType: 'key',
    mouseButton: 0,
    category: 'symbols',
    aliases: ['=', 'equals', 'plus', 'equal'],
  },
  {
    label: '[ (Left Bracket)',
    shortLabel: '[',
    keyCode: 71,
    keyCodeName: 'KEYCODE_LEFT_BRACKET',
    actionType: 'key',
    mouseButton: 0,
    category: 'symbols',
    aliases: ['[', 'left bracket', 'lbracket', 'open bracket'],
  },
  {
    label: '] (Right Bracket)',
    shortLabel: ']',
    keyCode: 72,
    keyCodeName: 'KEYCODE_RIGHT_BRACKET',
    actionType: 'key',
    mouseButton: 0,
    category: 'symbols',
    aliases: [']', 'right bracket', 'rbracket', 'close bracket'],
  },
  {
    label: '\\ (Backslash)',
    shortLabel: '\\',
    keyCode: 73,
    keyCodeName: 'KEYCODE_BACKSLASH',
    actionType: 'key',
    mouseButton: 0,
    category: 'symbols',
    aliases: ['\\', 'backslash', 'pipe'],
  },
  {
    label: '; (Semicolon)',
    shortLabel: ';',
    keyCode: 74,
    keyCodeName: 'KEYCODE_SEMICOLON',
    actionType: 'key',
    mouseButton: 0,
    category: 'symbols',
    aliases: [';', 'semicolon', 'colon'],
  },
  {
    label: "' (Apostrophe / Quote)",
    shortLabel: "'",
    keyCode: 75,
    keyCodeName: 'KEYCODE_APOSTROPHE',
    actionType: 'key',
    mouseButton: 0,
    category: 'symbols',
    aliases: ["'", 'apostrophe', 'quote', 'single quote'],
  },
  {
    label: '` (Grave / Tilde)',
    shortLabel: '`',
    keyCode: 68,
    keyCodeName: 'KEYCODE_GRAVE',
    actionType: 'key',
    mouseButton: 0,
    category: 'symbols',
    aliases: ['`', '~', 'grave', 'tilde', 'backtick', 'backquote'],
  },
  {
    label: ', (Comma)',
    shortLabel: ',',
    keyCode: 55,
    keyCodeName: 'KEYCODE_COMMA',
    actionType: 'key',
    mouseButton: 0,
    category: 'symbols',
    aliases: [',', 'comma', 'less than'],
  },
  {
    label: '. (Period / Dot)',
    shortLabel: '.',
    keyCode: 56,
    keyCodeName: 'KEYCODE_PERIOD',
    actionType: 'key',
    mouseButton: 0,
    category: 'symbols',
    aliases: ['.', 'period', 'dot', 'greater than'],
  },
  {
    label: '/ (Slash / Command)',
    shortLabel: '/',
    keyCode: 76,
    keyCodeName: 'KEYCODE_SLASH',
    actionType: 'key',
    mouseButton: 0,
    category: 'symbols',
    aliases: ['/', 'slash', 'forward slash', 'command', 'question'],
  },

  // Numpad
  {
    label: 'Num Lock',
    shortLabel: 'NUMLK',
    keyCode: 143,
    keyCodeName: 'KEYCODE_NUM_LOCK',
    actionType: 'key',
    mouseButton: 0,
    category: 'numpad',
    aliases: ['numlock', 'num lock'],
  },
  ...Array.from({ length: 10 }, (_, d) => ({
    label: `Numpad ${d}`,
    shortLabel: `NUM${d}`,
    keyCode: 144 + d,
    keyCodeName: `KEYCODE_NUMPAD_${d}`,
    actionType: 'key' as const,
    mouseButton: 0,
    category: 'numpad' as const,
    aliases: [`numpad ${d}`, `num ${d}`, `kp${d}`],
  })),
  {
    label: 'Numpad / (Divide)',
    shortLabel: 'NUM /',
    keyCode: 154,
    keyCodeName: 'KEYCODE_NUMPAD_DIVIDE',
    actionType: 'key',
    mouseButton: 0,
    category: 'numpad',
    aliases: ['numpad /', 'numpad divide', 'num divide'],
  },
  {
    label: 'Numpad * (Multiply)',
    shortLabel: 'NUM *',
    keyCode: 155,
    keyCodeName: 'KEYCODE_NUMPAD_MULTIPLY',
    actionType: 'key',
    mouseButton: 0,
    category: 'numpad',
    aliases: ['numpad *', 'numpad multiply', 'num multiply'],
  },
  {
    label: 'Numpad - (Subtract)',
    shortLabel: 'NUM -',
    keyCode: 156,
    keyCodeName: 'KEYCODE_NUMPAD_SUBTRACT',
    actionType: 'key',
    mouseButton: 0,
    category: 'numpad',
    aliases: ['numpad -', 'numpad subtract', 'num minus'],
  },
  {
    label: 'Numpad + (Add)',
    shortLabel: 'NUM +',
    keyCode: 157,
    keyCodeName: 'KEYCODE_NUMPAD_ADD',
    actionType: 'key',
    mouseButton: 0,
    category: 'numpad',
    aliases: ['numpad +', 'numpad add', 'num plus'],
  },
  {
    label: 'Numpad . (Decimal)',
    shortLabel: 'NUM .',
    keyCode: 158,
    keyCodeName: 'KEYCODE_NUMPAD_DOT',
    actionType: 'key',
    mouseButton: 0,
    category: 'numpad',
    aliases: ['numpad .', 'numpad dot', 'numpad decimal'],
  },
  {
    label: 'Numpad Enter',
    shortLabel: 'NUMENT',
    keyCode: 160,
    keyCodeName: 'KEYCODE_NUMPAD_ENTER',
    actionType: 'key',
    mouseButton: 0,
    category: 'numpad',
    aliases: ['numpad enter', 'num enter'],
  },
  {
    label: 'Numpad = (Equals)',
    shortLabel: 'NUM =',
    keyCode: 161,
    keyCodeName: 'KEYCODE_NUMPAD_EQUALS',
    actionType: 'key',
    mouseButton: 0,
    category: 'numpad',
    aliases: ['numpad =', 'numpad equals'],
  },

  // Mouse & Special Overlay Controls
  {
    label: 'Left Mouse (PRI / LMB)',
    shortLabel: 'PRI',
    keyCode: 0,
    keyCodeName: 'BUTTON_PRIMARY',
    actionType: 'mouse_button',
    mouseButton: 1,
    category: 'mouse_special',
    aliases: ['left mouse', 'lmb', 'pri', 'attack', 'primary', 'click'],
  },
  {
    label: 'Right Mouse (SEC / RMB)',
    shortLabel: 'SEC',
    keyCode: 0,
    keyCodeName: 'BUTTON_SECONDARY',
    actionType: 'mouse_button',
    mouseButton: 2,
    category: 'mouse_special',
    aliases: ['right mouse', 'rmb', 'sec', 'use', 'place', 'secondary'],
  },
  {
    label: 'Middle Mouse (MMB)',
    shortLabel: 'MMB',
    keyCode: 0,
    keyCodeName: 'BUTTON_TERTIARY',
    actionType: 'mouse_button',
    mouseButton: 4,
    category: 'mouse_special',
    aliases: ['middle mouse', 'mmb', 'pick block', 'tertiary'],
  },
  {
    label: 'Virtual Cursor Toggle (Mouse)',
    shortLabel: 'Mouse',
    keyCode: 0,
    keyCodeName: 'VIRTUAL_CURSOR',
    actionType: 'special_cursor',
    mouseButton: 0,
    category: 'mouse_special',
    aliases: ['virtual cursor', 'mouse cursor', 'cursor'],
  },
  {
    label: 'Touch Point (Screen Tap/Hold)',
    shortLabel: 'TOUCH',
    keyCode: 0,
    keyCodeName: 'TOUCH_POINT',
    actionType: 'touch_point',
    mouseButton: 0,
    category: 'mouse_special',
    aliases: ['touch point', 'screen tap', 'touch'],
  },
  {
    label: 'Virtual Joystick (Analog WASD)',
    shortLabel: 'STICK',
    keyCode: 0,
    keyCodeName: 'JOYSTICK_WASD',
    actionType: 'joystick',
    mouseButton: 0,
    category: 'mouse_special',
    aliases: ['joystick', 'analog', 'wasd stick'],
  },
  {
    label: 'Drawer (Collapsible Stack)',
    shortLabel: 'DRAWER',
    keyCode: 0,
    keyCodeName: 'DRAWER_STACK',
    actionType: 'drawer',
    mouseButton: 0,
    category: 'mouse_special',
    aliases: ['drawer', 'stack', 'folder'],
  },
  {
    label: 'Macro (Multi-Step Sequence)',
    shortLabel: 'MACRO',
    keyCode: 0,
    keyCodeName: 'MACRO_SEQUENCE',
    actionType: 'macro',
    mouseButton: 0,
    category: 'mouse_special',
    aliases: ['macro', 'combo', 'sequence'],
  },
];

export function getScopedKeyCatalog(scope: KeyPickerScope): KeyOption[] {
  if (scope === 'key_or_mouse') {
    return KEY_CODE_CATALOG.filter(
      (k) => k.actionType === 'key' || k.actionType === 'mouse_button'
    );
  }
  if (scope === 'drawer_child') {
    return KEY_CODE_CATALOG.filter(
      (k) =>
        k.actionType === 'key' ||
        k.actionType === 'mouse_button' ||
        k.actionType === 'touch_point' ||
        k.actionType === 'special_cursor'
    );
  }
  return KEY_CODE_CATALOG;
}

export function filterKeyCatalog(
  query: string,
  category: 'all' | KeyCategory,
  scope: KeyPickerScope = 'all'
): KeyOption[] {
  const scoped = getScopedKeyCatalog(scope);
  const byCat = category === 'all' ? scoped : scoped.filter((k) => k.category === category);
  const q = query.trim().toLowerCase();
  if (!q) return byCat;
  return byCat.filter(
    (k) =>
      k.label.toLowerCase().includes(q) ||
      k.shortLabel.toLowerCase().includes(q) ||
      k.keyCodeName.toLowerCase().includes(q) ||
      (k.aliases?.some((a) => a.toLowerCase().includes(q)) ?? false)
  );
}

export function findCatalogOption(
  actionType: ActionType,
  keyCode: number,
  mouseButton = 0,
  keyCodeName?: string
): KeyOption | undefined {
  if (actionType === 'mouse_button') {
    return KEY_CODE_CATALOG.find(
      (k) => k.actionType === 'mouse_button' && k.mouseButton === mouseButton
    );
  }
  if (actionType !== 'key') {
    return KEY_CODE_CATALOG.find((k) => k.actionType === actionType);
  }
  return (
    KEY_CODE_CATALOG.find((k) => k.actionType === 'key' && k.keyCode === keyCode) ??
    (keyCodeName ? KEY_CODE_CATALOG.find((k) => k.keyCodeName === keyCodeName) : undefined)
  );
}

export function shouldAutoFillControlLabel(currentLabel: string): boolean {
  const trimmed = currentLabel.trim();
  if (!trimmed) return true;
  return /^((Button|Key|Sub|Macro)\s*\d*|K\d+|New Key|New Button)$/i.test(trimmed);
}

const CODE_TO_KEYCODE_NAME: Record<string, string> = {
  Space: 'KEYCODE_SPACE',
  Enter: 'KEYCODE_ENTER',
  Escape: 'KEYCODE_ESCAPE',
  Tab: 'KEYCODE_TAB',
  Backspace: 'KEYCODE_DEL',
  Delete: 'KEYCODE_FORWARD_DEL',
  Insert: 'KEYCODE_INSERT',
  Home: 'KEYCODE_MOVE_HOME',
  End: 'KEYCODE_MOVE_END',
  PageUp: 'KEYCODE_PAGE_UP',
  PageDown: 'KEYCODE_PAGE_DOWN',
  ArrowUp: 'KEYCODE_DPAD_UP',
  ArrowDown: 'KEYCODE_DPAD_DOWN',
  ArrowLeft: 'KEYCODE_DPAD_LEFT',
  ArrowRight: 'KEYCODE_DPAD_RIGHT',
  PrintScreen: 'KEYCODE_SYSRQ',
  ScrollLock: 'KEYCODE_SCROLL_LOCK',
  Pause: 'KEYCODE_BREAK',
  CapsLock: 'KEYCODE_CAPS_LOCK',
  NumLock: 'KEYCODE_NUM_LOCK',
  ShiftLeft: 'KEYCODE_SHIFT_LEFT',
  ShiftRight: 'KEYCODE_SHIFT_RIGHT',
  ControlLeft: 'KEYCODE_CTRL_LEFT',
  ControlRight: 'KEYCODE_CTRL_RIGHT',
  AltLeft: 'KEYCODE_ALT_LEFT',
  AltRight: 'KEYCODE_ALT_RIGHT',
  MetaLeft: 'KEYCODE_META_LEFT',
  MetaRight: 'KEYCODE_META_RIGHT',
  Minus: 'KEYCODE_MINUS',
  Equal: 'KEYCODE_EQUALS',
  BracketLeft: 'KEYCODE_LEFT_BRACKET',
  BracketRight: 'KEYCODE_RIGHT_BRACKET',
  Backslash: 'KEYCODE_BACKSLASH',
  Semicolon: 'KEYCODE_SEMICOLON',
  Quote: 'KEYCODE_APOSTROPHE',
  Backquote: 'KEYCODE_GRAVE',
  Comma: 'KEYCODE_COMMA',
  Period: 'KEYCODE_PERIOD',
  Slash: 'KEYCODE_SLASH',
  NumpadDivide: 'KEYCODE_NUMPAD_DIVIDE',
  NumpadMultiply: 'KEYCODE_NUMPAD_MULTIPLY',
  NumpadSubtract: 'KEYCODE_NUMPAD_SUBTRACT',
  NumpadAdd: 'KEYCODE_NUMPAD_ADD',
  NumpadDecimal: 'KEYCODE_NUMPAD_DOT',
  NumpadEnter: 'KEYCODE_NUMPAD_ENTER',
  NumpadEqual: 'KEYCODE_NUMPAD_EQUALS',
};

export function mapKeyboardEventToKeyOption(event: {
  code?: string;
  key: string;
}): KeyOption | null {
  const code = event.code ?? '';
  if (code) {
    const mappedName = CODE_TO_KEYCODE_NAME[code];
    if (mappedName) {
      return KEY_CODE_CATALOG.find((k) => k.keyCodeName === mappedName) ?? null;
    }
    if (/^Key[A-Z]$/.test(code)) {
      const ch = code.slice(3);
      return KEY_CODE_CATALOG.find((k) => k.keyCodeName === `KEYCODE_${ch}`) ?? null;
    }
    if (/^Digit[0-9]$/.test(code)) {
      const d = code.slice(5);
      return KEY_CODE_CATALOG.find((k) => k.keyCodeName === `KEYCODE_${d}`) ?? null;
    }
    if (/^Numpad[0-9]$/.test(code)) {
      const d = code.slice(6);
      return KEY_CODE_CATALOG.find((k) => k.keyCodeName === `KEYCODE_NUMPAD_${d}`) ?? null;
    }
    if (/^F([1-9]|1[0-2])$/.test(code)) {
      return KEY_CODE_CATALOG.find((k) => k.keyCodeName === `KEYCODE_${code}`) ?? null;
    }
  }

  // Fallback by event.key when code is omitted
  const k = event.key;
  if (k.length === 1) {
    const upper = k.toUpperCase();
    if (/^[A-Z0-9]$/.test(upper)) {
      return KEY_CODE_CATALOG.find((o) => o.keyCodeName === `KEYCODE_${upper}`) ?? null;
    }
    const symMap: Record<string, string> = {
      ' ': 'KEYCODE_SPACE',
      '-': 'KEYCODE_MINUS',
      '=': 'KEYCODE_EQUALS',
      '[': 'KEYCODE_LEFT_BRACKET',
      ']': 'KEYCODE_RIGHT_BRACKET',
      '\\': 'KEYCODE_BACKSLASH',
      ';': 'KEYCODE_SEMICOLON',
      "'": 'KEYCODE_APOSTROPHE',
      '`': 'KEYCODE_GRAVE',
      ',': 'KEYCODE_COMMA',
      '.': 'KEYCODE_PERIOD',
      '/': 'KEYCODE_SLASH',
    };
    if (symMap[k]) {
      return KEY_CODE_CATALOG.find((o) => o.keyCodeName === symMap[k]) ?? null;
    }
  }

  const keyFallback: Record<string, string> = {
    ' ': 'KEYCODE_SPACE',
    Escape: 'KEYCODE_ESCAPE',
    Tab: 'KEYCODE_TAB',
    Enter: 'KEYCODE_ENTER',
    Backspace: 'KEYCODE_DEL',
    Delete: 'KEYCODE_FORWARD_DEL',
    Insert: 'KEYCODE_INSERT',
    Home: 'KEYCODE_MOVE_HOME',
    End: 'KEYCODE_MOVE_END',
    PageUp: 'KEYCODE_PAGE_UP',
    PageDown: 'KEYCODE_PAGE_DOWN',
    ArrowUp: 'KEYCODE_DPAD_UP',
    ArrowDown: 'KEYCODE_DPAD_DOWN',
    ArrowLeft: 'KEYCODE_DPAD_LEFT',
    ArrowRight: 'KEYCODE_DPAD_RIGHT',
    CapsLock: 'KEYCODE_CAPS_LOCK',
    NumLock: 'KEYCODE_NUM_LOCK',
    ScrollLock: 'KEYCODE_SCROLL_LOCK',
    PrintScreen: 'KEYCODE_SYSRQ',
    Pause: 'KEYCODE_BREAK',
    Shift: 'KEYCODE_SHIFT_LEFT',
    Control: 'KEYCODE_CTRL_LEFT',
    Alt: 'KEYCODE_ALT_LEFT',
    Meta: 'KEYCODE_META_LEFT',
  };
  if (keyFallback[k]) {
    return KEY_CODE_CATALOG.find((o) => o.keyCodeName === keyFallback[k]) ?? null;
  }
  if (/^F([1-9]|1[0-2])$/i.test(k)) {
    return KEY_CODE_CATALOG.find((o) => o.keyCodeName === `KEYCODE_${k.toUpperCase()}`) ?? null;
  }
  return null;
}
