import test from 'node:test';
import assert from 'node:assert/strict';
import {
  buildMacroExecutionTimeline,
  clampButtonPosition,
  cloneButtonInList,
  computeTouchClusters,
  computeVirtualCursorDelta,
  exportProfileToJson,
  hitTestButton,
  importProfileFromJson,
  resolveDrawerChildrenRects,
  resolveJoystickWasd,
  resolveSwipeTransition,
  snapToGrid,
} from './layoutEngine';
import {
  androidToGlfwKey,
  evaluateDynamicExpression,
  glfwToAndroidKey,
  hexArgbToCssRgba,
  packArgbInt,
  POJAV_SPECIAL,
  unpackArgbInt,
} from './pojavJsonCodec';
import { DEFAULT_SETTINGS, MACRO_TEMPLATES, PRESET_PROFILES } from '../data/presets';
import {
  filterKeyCatalog,
  KEY_CODE_CATALOG,
  mapKeyboardEventToKeyOption,
  shouldAutoFillControlLabel,
} from '../data/keyCatalog';

test('snapToGrid rounds coordinates when enabled and leaves raw when disabled', () => {
  assert.equal(snapToGrid(25, 16, true), 32);
  assert.equal(snapToGrid(23, 16, true), 16);
  assert.equal(snapToGrid(23, 16, false), 23);
});

test('clampButtonPosition keeps buttons inside landscape canvas and snaps to grid', () => {
  const result = clampButtonPosition(900, 500, 60, 60, 800, 450, true, 16);
  assert.ok(result.xFraction * 800 <= 740);
  assert.ok(result.yFraction * 450 <= 390);
});

test('hitTestButton detects topmost matching virtual button and open drawer children', () => {
  const def = PRESET_PROFILES[0];
  const slot1 = def.buttons.find((b) => b.id === 'hotbar_1')!;
  const canvasW = 920;
  const canvasH = 518;
  const hit = hitTestButton(
    def.buttons,
    slot1.xFraction * canvasW + 10,
    slot1.yFraction * canvasH + 10,
    canvasW,
    canvasH
  );
  assert.equal(hit?.id, 'hotbar_1');

  const drawer = def.buttons.find((b) => b.id === 'pv_combat_drawer')!;
  const childRects = resolveDrawerChildrenRects(drawer, canvasW, canvasH);
  assert.equal(childRects.length, 3);

  // Collapsed drawer: tapping child position returns null
  const missCollapsed = hitTestButton(
    def.buttons,
    childRects[0].leftPx + 10,
    childRects[0].topPx + 10,
    canvasW,
    canvasH,
    {}
  );
  assert.equal(missCollapsed, null);

  // Expanded drawer: tapping child position returns drawer sub-button
  const hitExpanded = hitTestButton(
    def.buttons,
    childRects[0].leftPx + 10,
    childRects[0].topPx + 10,
    canvasW,
    canvasH,
    { [drawer.id]: true }
  );
  assert.equal(hitExpanded?.id, childRects[0].child.id);
});

test('resolveSwipeTransition switches hotbar keys seamlessly across gaps once swipe threshold is crossed', () => {
  const def = PRESET_PROFILES[0];
  const slot1 = def.buttons.find((b) => b.id === 'hotbar_1')!;
  const slot2 = def.buttons.find((b) => b.id === 'hotbar_2')!;
  const canvasW = 920;
  const canvasH = 518;

  const below = resolveSwipeTransition(
    def.buttons,
    'hotbar_1',
    slot2.xFraction * canvasW + 12,
    slot2.yFraction * canvasH + 12,
    canvasW,
    canvasH,
    6,
    12,
    true
  );
  assert.equal(below.pressedButton, null);
  assert.equal(below.nextActiveButtonId, 'hotbar_1');

  const inGap = resolveSwipeTransition(
    def.buttons,
    'hotbar_1',
    slot1.xFraction * canvasW + slot1.widthDp + 2,
    slot1.yFraction * canvasH + 12,
    canvasW,
    canvasH,
    18,
    12,
    true
  );
  assert.equal(inGap.releasedButton?.id, 'hotbar_1');
  assert.equal(inGap.pressedButton, null);
  assert.equal(inGap.nextActiveButtonId, null);

  const crossed = resolveSwipeTransition(
    def.buttons,
    inGap.nextActiveButtonId,
    slot2.xFraction * canvasW + 12,
    slot2.yFraction * canvasH + 12,
    canvasW,
    canvasH,
    24,
    12,
    true
  );
  assert.equal(crossed.releasedButton, null);
  assert.equal(crossed.pressedButton?.id, 'hotbar_2');
  assert.equal(crossed.nextActiveButtonId, 'hotbar_2');
});

test('computeVirtualCursorDelta applies camera sensitivity and X/Y multipliers within bounds', () => {
  const next = computeVirtualCursorDelta(
    10,
    -5,
    { x: 400, y: 200 },
    800,
    450,
    {
      ...DEFAULT_SETTINGS,
      cameraSensitivity: 2.0,
      virtualCursorSpeed: 1.5,
      axisMultiplierX: 1.2,
      axisMultiplierY: 0.8,
    }
  );
  assert.equal(next.x, 436);
  assert.equal(next.y, 188);
});

test('cloneButtonInList duplicates button properties, macro steps, and offsets inside viewport', () => {
  const def = PRESET_PROFILES[0];
  const { buttons, cloned } = cloneButtonInList(def.buttons, 'pvp_crit_macro', 920, 518, () => 'cloned_crit');
  assert.ok(cloned);
  assert.equal(cloned.id, 'cloned_crit');
  assert.equal(cloned.actionType, 'macro');
  assert.equal(cloned.macroSteps?.length, 2);
  assert.equal(buttons.length, def.buttons.length + 1);
  assert.ok(cloned.xFraction !== def.buttons.find((b) => b.id === 'pvp_crit_macro')?.xFraction);
});

test('buildMacroExecutionTimeline schedules key and mouse down/up events with delays', () => {
  const timeline = buildMacroExecutionTimeline(MACRO_TEMPLATES[0].steps);
  assert.equal(timeline.length, 4);
  assert.equal(timeline[0].eventType, 'KEY_DOWN');
  assert.equal(timeline[0].atMs, 0);
  assert.equal(timeline[1].eventType, 'KEY_UP');
  assert.equal(timeline[1].atMs, 140);
  assert.equal(timeline[2].eventType, 'MOUSE_DOWN');
  assert.equal(timeline[2].atMs, 155);
  assert.equal(timeline[3].eventType, 'MOUSE_UP');
  assert.equal(timeline[3].atMs, 200);
});

test('resolveJoystickWasd clamps knob radius and maps analog diagonals to WASD keys', () => {
  const center = resolveJoystickWasd(4, -3, 40, 0.25);
  assert.equal(center.w, false);
  assert.equal(center.a, false);
  assert.equal(center.s, false);
  assert.equal(center.d, false);

  const northEast = resolveJoystickWasd(100, -100, 40, 0.25);
  assert.equal(northEast.w, true);
  assert.equal(northEast.d, true);
  assert.equal(northEast.a, false);
  assert.equal(northEast.s, false);
  assert.ok(Math.hypot(northEast.knobX, northEast.knobY) <= 40.001);
});

test('exportProfileToJson outputs original PojavLauncher v8 schema with drawers and round-trips cleanly', () => {
  const source = PRESET_PROFILES[0];
  const json = exportProfileToJson(source, { ...DEFAULT_SETTINGS, cameraSensitivity: 2.5 });
  const raw = JSON.parse(json);

  assert.equal(raw.version, 8);
  assert.equal(raw.scaledAt, 100);
  assert.ok(Array.isArray(raw.mControlDataList));
  assert.ok(Array.isArray(raw.mDrawerDataList));
  assert.equal(raw.mDrawerDataList.length, 1);
  assert.equal(raw.mDrawerDataList[0].buttonProperties.length, 3);
  assert.ok(Array.isArray(raw.mJoystickDataList));
  assert.equal(raw.mJoystickDataList.length, 1);

  const priCtrl = raw.mControlDataList.find((c: { name: string }) => c.name === 'PRI');
  assert.equal(priCtrl.keycodes[0], POJAV_SPECIAL.MOUSEPRI);
  const jumpCtrl = raw.mControlDataList.find((c: { name: string }) => c.name === 'Jump');
  assert.equal(jumpCtrl.keycodes[0], 32);

  const imported = importProfileFromJson(json, () => 'imported_id');
  assert.equal(imported.profile.id, 'imported_id');
  assert.equal(imported.profile.name, source.name);
  assert.equal(imported.profile.buttons.length, source.buttons.length);
  const drawerBtn = imported.profile.buttons.find((b) => b.actionType === 'drawer');
  assert.ok(drawerBtn);
  assert.equal(drawerBtn.drawerButtons?.length, 3);
  const macroBtn = imported.profile.buttons.find((b) => b.id === 'pvp_crit_macro');
  assert.equal(macroBtn?.actionType, 'macro');
  assert.equal(macroBtn?.macroSteps?.length, 2);
  const joystickBtn = imported.profile.buttons.find((b) => b.actionType === 'joystick');
  assert.ok(joystickBtn);
  assert.equal(imported.settings?.cameraSensitivity, 2.5);
});

test('importProfileFromJson parses external original PojavLauncher JSON with dynamicX/Y, ARGB ints, drawers, and joystick', () => {
  const originalPojavJson = JSON.stringify({
    version: 8,
    scaledAt: 100,
    mControlDataList: [
      {
        name: 'PRI',
        keycodes: [-3, 0, 0, 0],
        dynamicX: '${screen_width} - ${width} - ${margin}',
        dynamicY: '0.25 * ${screen_height}',
        width: 60,
        height: 60,
        bgColor: 1291845632,
        strokeColor: -1,
        strokeWidth: 1,
        cornerRadius: 0,
        opacity: 0.5,
        isToggle: false,
        isSwipeable: false,
      },
      {
        name: 'Mouse',
        keycodes: [-5, 0, 0, 0],
        dynamicX: '${margin} * 2',
        dynamicY: '${margin}',
        width: 72,
        height: 34,
        bgColor: 1291845632,
        strokeColor: -1,
        strokeWidth: 1,
        cornerRadius: 0,
        opacity: 0.5,
        isToggle: false,
        isSwipeable: false,
      },
      {
        name: 'CritCombo',
        keycodes: [32, -3, 0, 0],
        dynamicX: '0.7 * ${screen_width}',
        dynamicY: '0.4 * ${screen_height}',
        width: 58,
        height: 50,
        bgColor: 1291845632,
        strokeColor: -1,
        strokeWidth: 1,
        cornerRadius: 2,
        opacity: 0.52,
        isToggle: false,
        isSwipeable: false,
      },
    ],
    mDrawerDataList: [
      {
        orientation: 'VERTICAL',
        properties: {
          name: 'Utility',
          dynamicX: '0.5 * ${screen_width}',
          dynamicY: '0.1 * ${screen_height}',
          width: 60,
          height: 38,
        },
        buttonProperties: [
          {
            name: 'F5',
            keycodes: [294, 0, 0, 0],
            width: 48,
            height: 40,
            bgColor: 1291845632,
            strokeColor: -1,
            strokeWidth: 1,
            cornerRadius: 0,
            opacity: 0.5,
            isToggle: false,
            isSwipeable: false,
          },
        ],
      },
    ],
    mJoystickDataList: [
      {
        dynamicX: '0.1 * ${screen_width}',
        dynamicY: '0.5 * ${screen_height}',
        width: 120,
        height: 120,
        bgColor: 1291845632,
        strokeColor: -10197916,
        strokeWidth: 1,
        opacity: 0.45,
      },
    ],
  });

  const imported = importProfileFromJson(originalPojavJson, () => 'ext_pojav');
  assert.equal(imported.profile.buttons.length, 5);

  const pri = imported.profile.buttons.find((b) => b.label === 'PRI')!;
  assert.equal(pri.actionType, 'mouse_button');
  assert.equal(pri.mouseButton, 1);
  assert.ok(pri.xFraction > 0.9);
  assert.equal(pri.bgColorHex, '#4D000000');

  const mouse = imported.profile.buttons.find((b) => b.label === 'Mouse')!;
  assert.equal(mouse.actionType, 'special_cursor');

  const combo = imported.profile.buttons.find((b) => b.label === 'CritCombo')!;
  assert.equal(combo.actionType, 'macro');
  assert.equal(combo.macroSteps?.length, 2);
  assert.equal(combo.macroSteps?.[0].keyCodeName, 'KEYCODE_SPACE');
  assert.equal(combo.macroSteps?.[1].keyCodeName, 'BUTTON_PRIMARY');

  const drawer = imported.profile.buttons.find((b) => b.actionType === 'drawer')!;
  assert.ok(drawer);
  assert.equal(drawer.drawerButtons?.[0].keyCodeName, 'KEYCODE_F5');

  const stick = imported.profile.buttons.find((b) => b.actionType === 'joystick')!;
  assert.ok(stick);
});

test('evaluateDynamicExpression and 8-digit ARGB color helpers work safely without eval', () => {
  const x = evaluateDynamicExpression('(${screen_width} - ${width}) / 2 + ${margin}', {
    screen_width: 920,
    screen_height: 518,
    width: 60,
    height: 60,
    margin: 4,
  });
  assert.equal(x, 434);

  const packed = packArgbInt('#4D000000', 0.30);
  const unpacked = unpackArgbInt(packed);
  assert.equal(unpacked.hex, '#4D000000');
  assert.equal(hexArgbToCssRgba('#4D000000', 1), 'rgba(0, 0, 0, 0.302)');
});

test('importProfileFromJson rejects malformed or incomplete JSON payloads', () => {
  assert.throws(() => importProfileFromJson('{bad json'), /Invalid JSON syntax/);
  assert.throws(() => importProfileFromJson('{"hello": "world"}'), /Unrecognized JSON format/);
});

test('computeTouchClusters merges hotbar swipeable keys while keeping joystick, drawer, and standalone tiles isolated', () => {
  const def = PRESET_PROFILES[0];
  const clusters = computeTouchClusters(def.buttons, 920, 518, 1, 28, true, {});
  const hotbarCluster = clusters.find((c) => c.buttons.some((b) => b.id === 'hotbar_1'));
  assert.ok(hotbarCluster);
  assert.equal(hotbarCluster.buttons.filter((b) => b.id.startsWith('hotbar_')).length, 9);

  const stickCluster = clusters.find((c) => c.buttons.some((b) => b.actionType === 'joystick'));
  assert.ok(stickCluster);
  assert.equal(stickCluster.buttons.length, 1);

  const drawerClosed = clusters.find((c) => c.buttons.some((b) => b.actionType === 'drawer'))!;
  const drawerOpen = computeTouchClusters(def.buttons, 920, 518, 1, 28, true, { [drawerClosed.buttons[0].id]: true })
    .find((c) => c.buttons.some((b) => b.actionType === 'drawer'))!;
  assert.ok(drawerOpen.bottomPx > drawerClosed.bottomPx);

  const escCluster = clusters.find((c) => c.buttons.some((b) => b.id === 'pv_esc'));
  assert.ok(escCluster);
  assert.equal(escCluster.buttons.length, 1);

  const isolatedClusters = computeTouchClusters(def.buttons, 920, 518, 1, 28, false);
  assert.equal(isolatedClusters.length, def.buttons.length);
});

test('resolveSwipeTransition keeps button latched when globalSwipeableEnabled is false', () => {
  const def = PRESET_PROFILES[0];
  const slot2 = def.buttons.find((b) => b.id === 'hotbar_2')!;
  const canvasW = 920;
  const canvasH = 518;

  const locked = resolveSwipeTransition(
    def.buttons,
    'hotbar_1',
    slot2.xFraction * canvasW + 12,
    slot2.yFraction * canvasH + 12,
    canvasW,
    canvasH,
    36,
    12,
    true,
    false
  );
  assert.equal(locked.releasedButton, null);
  assert.equal(locked.pressedButton, null);
  assert.equal(locked.nextActiveButtonId, 'hotbar_1');
});

test('KEY_CODE_CATALOG includes full PC keyboard keys and mouse actions with clean scoping', () => {
  const names = new Set(KEY_CODE_CATALOG.map((k) => k.keyCodeName));

  // Letters A-Z
  for (let i = 0; i < 26; i += 1) {
    assert.ok(names.has(`KEYCODE_${String.fromCharCode(65 + i)}`));
  }
  // Numbers 0-9
  for (let d = 0; d <= 9; d += 1) {
    assert.ok(names.has(`KEYCODE_${d}`));
    assert.ok(names.has(`KEYCODE_NUMPAD_${d}`));
  }
  // Functions F1-F12
  for (let f = 1; f <= 12; f += 1) {
    assert.ok(names.has(`KEYCODE_F${f}`));
  }

  const requiredKeys = [
    'KEYCODE_SHIFT_LEFT',
    'KEYCODE_SHIFT_RIGHT',
    'KEYCODE_CTRL_LEFT',
    'KEYCODE_CTRL_RIGHT',
    'KEYCODE_ALT_LEFT',
    'KEYCODE_ALT_RIGHT',
    'KEYCODE_TAB',
    'KEYCODE_CAPS_LOCK',
    'KEYCODE_META_LEFT',
    'KEYCODE_META_RIGHT',
    'KEYCODE_SPACE',
    'KEYCODE_ENTER',
    'KEYCODE_ESCAPE',
    'KEYCODE_DEL',
    'KEYCODE_FORWARD_DEL',
    'KEYCODE_INSERT',
    'KEYCODE_MOVE_HOME',
    'KEYCODE_MOVE_END',
    'KEYCODE_PAGE_UP',
    'KEYCODE_PAGE_DOWN',
    'KEYCODE_DPAD_UP',
    'KEYCODE_DPAD_DOWN',
    'KEYCODE_DPAD_LEFT',
    'KEYCODE_DPAD_RIGHT',
    'KEYCODE_SYSRQ',
    'KEYCODE_SCROLL_LOCK',
    'KEYCODE_BREAK',
    'KEYCODE_MINUS',
    'KEYCODE_EQUALS',
    'KEYCODE_LEFT_BRACKET',
    'KEYCODE_RIGHT_BRACKET',
    'KEYCODE_BACKSLASH',
    'KEYCODE_SEMICOLON',
    'KEYCODE_APOSTROPHE',
    'KEYCODE_GRAVE',
    'KEYCODE_COMMA',
    'KEYCODE_PERIOD',
    'KEYCODE_SLASH',
    'KEYCODE_NUM_LOCK',
    'KEYCODE_NUMPAD_DIVIDE',
    'KEYCODE_NUMPAD_MULTIPLY',
    'KEYCODE_NUMPAD_SUBTRACT',
    'KEYCODE_NUMPAD_ADD',
    'KEYCODE_NUMPAD_DOT',
    'KEYCODE_NUMPAD_ENTER',
    'BUTTON_PRIMARY',
    'BUTTON_SECONDARY',
    'BUTTON_TERTIARY',
  ];
  for (const k of requiredKeys) {
    assert.ok(names.has(k), `Missing ${k} in KEY_CODE_CATALOG`);
  }

  assert.ok(filterKeyCatalog('numpad 7', 'numpad', 'all').some((k) => k.keyCodeName === 'KEYCODE_NUMPAD_7'));
  assert.ok(filterKeyCatalog('[', 'symbols', 'all').some((k) => k.keyCodeName === 'KEYCODE_LEFT_BRACKET'));
  assert.equal(filterKeyCatalog('', 'all', 'key_or_mouse').some((k) => k.actionType === 'drawer'), false);
  assert.equal(filterKeyCatalog('', 'all', 'drawer_child').some((k) => k.actionType === 'joystick'), false);
});

test('GLFW keycode round-trips extended navigation, numpad, modifiers, and symbols', () => {
  const sampleKeyCodes = [
    124, // KEYCODE_INSERT
    112, // KEYCODE_FORWARD_DEL
    122, // KEYCODE_MOVE_HOME
    123, // KEYCODE_MOVE_END
    92, // KEYCODE_PAGE_UP
    93, // KEYCODE_PAGE_DOWN
    143, // KEYCODE_NUM_LOCK
    151, // KEYCODE_NUMPAD_7
    157, // KEYCODE_NUMPAD_ADD
    160, // KEYCODE_NUMPAD_ENTER
    114, // KEYCODE_CTRL_RIGHT
    58, // KEYCODE_ALT_RIGHT
    71, // KEYCODE_LEFT_BRACKET
  ];
  for (const androidCode of sampleKeyCodes) {
    const glfw = androidToGlfwKey('key', androidCode, 0);
    assert.notEqual(glfw, 32, `KeyCode ${androidCode} should not fall back to SPACE`);
    const back = glfwToAndroidKey(glfw);
    assert.equal(back.keyCode, androidCode);
  }
});

test('mapKeyboardEventToKeyOption distinguishes right modifiers, numpad, and symbols, and auto-fill respects custom labels', () => {
  assert.equal(mapKeyboardEventToKeyOption({ code: 'ShiftRight', key: 'Shift' })?.keyCodeName, 'KEYCODE_SHIFT_RIGHT');
  assert.equal(mapKeyboardEventToKeyOption({ code: 'ControlRight', key: 'Control' })?.keyCodeName, 'KEYCODE_CTRL_RIGHT');
  assert.equal(mapKeyboardEventToKeyOption({ code: 'Numpad7', key: '7' })?.keyCodeName, 'KEYCODE_NUMPAD_7');
  assert.equal(mapKeyboardEventToKeyOption({ code: 'NumpadAdd', key: '+' })?.keyCodeName, 'KEYCODE_NUMPAD_ADD');
  assert.equal(mapKeyboardEventToKeyOption({ code: 'Delete', key: 'Delete' })?.keyCodeName, 'KEYCODE_FORWARD_DEL');
  assert.equal(mapKeyboardEventToKeyOption({ code: 'BracketLeft', key: '[' })?.keyCodeName, 'KEYCODE_LEFT_BRACKET');

  assert.equal(shouldAutoFillControlLabel(''), true);
  assert.equal(shouldAutoFillControlLabel('Button 1'), true);
  assert.equal(shouldAutoFillControlLabel('K3'), true);
  assert.equal(shouldAutoFillControlLabel('Sub 2'), true);
  assert.equal(shouldAutoFillControlLabel('Jump'), false);
  assert.equal(shouldAutoFillControlLabel('Slot 1'), false);
});

