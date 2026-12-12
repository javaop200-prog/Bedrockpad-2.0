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
  resolveJoystickWasd,
  resolveSwipeTransition,
  snapToGrid,
} from './layoutEngine';
import {
  evaluateDynamicExpression,
  packArgbInt,
  POJAV_SPECIAL,
  unpackArgbInt,
} from './pojavJsonCodec';
import { DEFAULT_SETTINGS, MACRO_TEMPLATES, PRESET_PROFILES } from '../data/presets';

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

test('hitTestButton detects topmost matching virtual button', () => {
  const pvp = PRESET_PROFILES[0];
  const slot1 = pvp.buttons.find((b) => b.id === 'hotbar_1')!;
  const canvasW = 900;
  const canvasH = 480;
  const hit = hitTestButton(
    pvp.buttons,
    slot1.xFraction * canvasW + 10,
    slot1.yFraction * canvasH + 10,
    canvasW,
    canvasH
  );
  assert.equal(hit?.id, 'hotbar_1');
});

test('resolveSwipeTransition switches hotbar keys seamlessly across gaps once swipe threshold is crossed', () => {
  const pvp = PRESET_PROFILES[0];
  const slot1 = pvp.buttons.find((b) => b.id === 'hotbar_1')!;
  const slot2 = pvp.buttons.find((b) => b.id === 'hotbar_2')!;
  const canvasW = 920;
  const canvasH = 518;

  const below = resolveSwipeTransition(
    pvp.buttons,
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

  // Slide into the 4px gap between hotbar_1 and hotbar_2: releases hotbar_1 cleanly
  const inGap = resolveSwipeTransition(
    pvp.buttons,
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

  // Slide out of the gap onto hotbar_2: presses hotbar_2 seamlessly
  const crossed = resolveSwipeTransition(
    pvp.buttons,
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
  const pvp = PRESET_PROFILES[0];
  const { buttons, cloned } = cloneButtonInList(pvp.buttons, 'pvp_crit_macro', 920, 518, () => 'cloned_crit');
  assert.ok(cloned);
  assert.equal(cloned.id, 'cloned_crit');
  assert.equal(cloned.actionType, 'macro');
  assert.equal(cloned.macroSteps?.length, 2);
  assert.equal(buttons.length, pvp.buttons.length + 1);
  assert.ok(cloned.xFraction !== pvp.buttons.find((b) => b.id === 'pvp_crit_macro')?.xFraction);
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

test('exportProfileToJson outputs original PojavLauncher v8 schema and round-trips cleanly', () => {
  const source = PRESET_PROFILES[0];
  const json = exportProfileToJson(source, { ...DEFAULT_SETTINGS, cameraSensitivity: 2.5 });
  const raw = JSON.parse(json);

  assert.equal(raw.version, 8);
  assert.equal(raw.scaledAt, 100);
  assert.ok(Array.isArray(raw.mControlDataList));
  assert.ok(Array.isArray(raw.mDrawerDataList));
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
        properties: { name: 'Drawer' },
        buttonProperties: [
          {
            name: 'F5',
            keycodes: [294, 0, 0, 0],
            dynamicX: '0.5 * ${screen_width}',
            dynamicY: '0.1 * ${screen_height}',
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
  assert.equal(pri.bgColorHex, '#000000');

  const mouse = imported.profile.buttons.find((b) => b.label === 'Mouse')!;
  assert.equal(mouse.actionType, 'special_cursor');

  const combo = imported.profile.buttons.find((b) => b.label === 'CritCombo')!;
  assert.equal(combo.actionType, 'macro');
  assert.equal(combo.macroSteps?.length, 2);
  assert.equal(combo.macroSteps?.[0].keyCodeName, 'KEYCODE_SPACE');
  assert.equal(combo.macroSteps?.[1].keyCodeName, 'BUTTON_PRIMARY');

  const f5 = imported.profile.buttons.find((b) => b.label === 'F5')!;
  assert.equal(f5.keyCodeName, 'KEYCODE_F5');

  const stick = imported.profile.buttons.find((b) => b.actionType === 'joystick')!;
  assert.ok(stick);
});

test('evaluateDynamicExpression and ARGB color helpers work safely without eval', () => {
  const x = evaluateDynamicExpression('(${screen_width} - ${width}) / 2 + ${margin}', {
    screen_width: 920,
    screen_height: 518,
    width: 60,
    height: 60,
    margin: 4,
  });
  assert.equal(x, 434);

  const packed = packArgbInt('#22252A', 0.52);
  const unpacked = unpackArgbInt(packed);
  assert.equal(unpacked.hex, '#22252A');
  assert.ok(Math.abs(unpacked.opacity - 0.52) <= 0.02);
});

test('importProfileFromJson rejects malformed or incomplete JSON payloads', () => {
  assert.throws(() => importProfileFromJson('{bad json'), /Invalid JSON syntax/);
  assert.throws(() => importProfileFromJson('{"hello": "world"}'), /Unrecognized JSON format/);
});

test('computeTouchClusters merges hotbar swipeable keys while keeping joystick and standalone tiles isolated', () => {
  const pvp = PRESET_PROFILES[0];
  const clusters = computeTouchClusters(pvp.buttons, 920, 518, 1, 28);
  const hotbarCluster = clusters.find((c) => c.buttons.some((b) => b.id === 'hotbar_1'));
  assert.ok(hotbarCluster);
  assert.equal(hotbarCluster.buttons.filter((b) => b.id.startsWith('hotbar_')).length, 9);

  const stickCluster = clusters.find((c) => c.buttons.some((b) => b.actionType === 'joystick'));
  assert.ok(stickCluster);
  assert.equal(stickCluster.buttons.length, 1);

  const kbCluster = clusters.find((c) => c.buttons.some((b) => b.id === 'pv_kb'));
  assert.ok(kbCluster);
  assert.equal(kbCluster.buttons.length, 1);

  const isolatedClusters = computeTouchClusters(pvp.buttons, 920, 518, 1, 28, false);
  assert.equal(isolatedClusters.length, pvp.buttons.length);
});

test('resolveSwipeTransition keeps button latched when globalSwipeableEnabled is false', () => {
  const pvp = PRESET_PROFILES[0];
  const slot2 = pvp.buttons.find((b) => b.id === 'hotbar_2')!;
  const canvasW = 920;
  const canvasH = 518;

  const locked = resolveSwipeTransition(
    pvp.buttons,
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


