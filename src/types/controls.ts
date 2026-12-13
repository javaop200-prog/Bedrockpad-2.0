export type TriggerMode = 'momentary' | 'toggle';

export type ActionType =
  | 'key'
  | 'mouse_button'
  | 'macro'
  | 'joystick'
  | 'drawer'
  | 'touch_point'
  | 'special_cursor';

export type DrawerOrientation = 'VERTICAL' | 'HORIZONTAL' | 'UP' | 'DOWN' | 'LEFT' | 'RIGHT';

export type MacroStepAction = 'tap' | 'down' | 'up' | 'delay';

export interface MacroStep {
  id: string;
  action: MacroStepAction;
  targetType: 'key' | 'mouse_button';
  keyCode: number;
  keyCodeName: string;
  mouseButton: number;
  label: string;
  delayMs: number;
}

export type InputBackendMode = 'shizuku' | 'accessibility';

export interface ControlButtonData {
  id: string;
  name: string;
  label: string;
  actionType: ActionType;
  keyCode: number;
  keyCodeName: string;
  mouseButton: number;
  xFraction: number;
  yFraction: number;
  xExpression?: string;
  yExpression?: string;
  widthDp: number;
  heightDp: number;
  cornerRadiusDp: number;
  bgOpacity: number;
  bgColorHex: string;
  strokeWidthDp: number;
  strokeColorHex: string;
  textColorHex: string;
  triggerMode: TriggerMode;
  swipeable: boolean;
  swipeGroup: string | null;
  macroSteps?: MacroStep[];
  macroLoopWhileHeld?: boolean;
  drawerOrientation?: DrawerOrientation;
  drawerButtons?: ControlButtonData[];
  tapXFraction?: number;
  tapYFraction?: number;
}

export interface LaunchAppTarget {
  packageName: string;
  label: string;
}

export interface GlobalSettings {
  cameraSensitivity: number;
  axisMultiplierX: number;
  axisMultiplierY: number;
  swipeThresholdDp: number;
  swipeableEnabled: boolean;
  gridSnapEnabled: boolean;
  gridSizeDp: number;
  virtualCursorSpeed: number;
  virtualCursorSizeDp: number;
  preferShizuku: boolean;
  selectedApps: LaunchAppTarget[];
  activeAppPackage: string;
}

export interface ControlProfile {
  id: string;
  name: string;
  description: string;
  version: number;
  buttons: ControlButtonData[];
  updatedAtEpochMs: number;
}

export interface PojavExportBundle {
  format: string;
  profile: ControlProfile;
  settings: GlobalSettings;
}

export interface PermissionChecklistState {
  overlayGranted: boolean;
  shizukuRunning: boolean;
  shizukuGranted: boolean;
  accessibilityEnabled: boolean;
  batteryUnrestricted: boolean;
}

export type KeyCategory =
  | 'letters'
  | 'numbers'
  | 'functions'
  | 'modifiers'
  | 'navigation'
  | 'symbols'
  | 'numpad'
  | 'mouse_special';

export interface KeyOption {
  label: string;
  shortLabel: string;
  keyCode: number;
  keyCodeName: string;
  actionType: ActionType;
  mouseButton: number;
  category: KeyCategory;
  aliases?: string[];
}

export interface InjectedEventLog {
  id: string;
  timestamp: string;
  backend: InputBackendMode;
  eventType: 'KEY_DOWN' | 'KEY_UP' | 'MOUSE_DOWN' | 'MOUSE_UP' | 'MOUSE_MOVE' | 'TOUCH_DOWN' | 'TOUCH_UP';
  code: string;
  detail: string;
}
