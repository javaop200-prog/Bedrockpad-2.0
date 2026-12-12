import React, { useRef, useState } from 'react';
import {
  CheckCircle2,
  ClipboardPaste,
  Copy,
  Download,
  Play,
  Plus,
  Sliders,
  Trash2,
  Upload,
  AlertTriangle,
} from 'lucide-react';
import {
  ControlProfile,
  GlobalSettings,
  PermissionChecklistState,
} from '../types/controls';

interface DashboardViewProps {
  permissions: PermissionChecklistState;
  onTogglePermission: (key: keyof PermissionChecklistState) => void;
  profiles: ControlProfile[];
  activeProfileId: string;
  settings: GlobalSettings;
  onSelectProfile: (id: string) => void;
  onCreateProfile: (name: string) => void;
  onDuplicateProfile: (id: string) => void;
  onDeleteProfile: (id: string) => void;
  onEditProfileInStudio: (id: string) => void;
  onImportJsonText: (raw: string) => void;
  onExportProfileJson: (profile: ControlProfile) => void;
  onUpdateSettings: (next: GlobalSettings) => void;
  onLaunchOverlayAndMinecraft: () => void;
  importError: string | null;
  importNotice: string | null;
}

export const DashboardView: React.FC<DashboardViewProps> = ({
  permissions,
  onTogglePermission,
  profiles,
  activeProfileId,
  settings,
  onSelectProfile,
  onCreateProfile,
  onDuplicateProfile,
  onDeleteProfile,
  onEditProfileInStudio,
  onImportJsonText,
  onExportProfileJson,
  onUpdateSettings,
  onLaunchOverlayAndMinecraft,
  importError,
  importNotice,
}) => {
  const [newProfileName, setNewProfileName] = useState('');
  const [showCreateForm, setShowCreateForm] = useState(false);
  const [showPasteForm, setShowPasteForm] = useState(false);
  const [pastedJson, setPastedJson] = useState('');
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  const activeProfile = profiles.find((p) => p.id === activeProfileId) ?? profiles[0];
  const activeBackendLabel =
    settings.preferShizuku && permissions.shizukuRunning && permissions.shizukuGranted
      ? 'Shizuku Privileged Input'
      : permissions.accessibilityEnabled
      ? 'Accessibility Service Fallback'
      : 'No Input Backend Active';

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        onImportJsonText(reader.result);
      }
    };
    reader.readAsText(file);
    e.target.value = '';
  };

  const handleCreateSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = newProfileName.trim();
    if (!trimmed) return;
    onCreateProfile(trimmed);
    setNewProfileName('');
    setShowCreateForm(false);
  };

  return (
    <div className="mx-auto max-w-[1320px] space-y-8 px-6 py-8">
      {/* Hero Launch Row */}
      <section className="flex flex-col justify-between gap-6 border-b border-white/8 pb-8 lg:flex-row lg:items-end">
        <div className="max-w-2xl space-y-2">
          <p className="text-xs font-medium text-emerald-400">
            Android 14–16 (API 34–36) · Edge-to-Edge Cutout Ready · Original PojavLauncher JSON Compatible
          </p>
          <h1 className="font-display text-3xl font-bold tracking-tight text-slate-100 [text-wrap:balance]">
            Java-style floating controls for Minecraft: Bedrock Edition
          </h1>
          <p className="text-sm leading-relaxed text-slate-400">
            Configure virtual keyboard and mouse overlays, calibrate camera and cursor sensitivity,
            and manage swappable JSON profiles before launching into Minecraft.
          </p>
        </div>

        <div className="flex flex-col items-start gap-2 sm:items-end shrink-0">
          <button
            type="button"
            disabled={!permissions.overlayGranted}
            onClick={onLaunchOverlayAndMinecraft}
            className="inline-flex items-center gap-2.5 rounded-xl bg-emerald-500 px-6 py-3.5 text-sm font-semibold text-slate-950 transition-colors hover:bg-emerald-400 disabled:cursor-not-allowed disabled:bg-slate-800 disabled:text-slate-500 cursor-pointer whitespace-nowrap"
          >
            <Play className="h-4 w-4 fill-current" />
            Launch Overlay & Open Minecraft
          </button>
          <p className="text-xs text-slate-400 font-mono">
            Active Profile: {activeProfile?.name ?? 'None'} · Backend: {activeBackendLabel}
          </p>
        </div>
      </section>

      <div className="grid grid-cols-1 gap-8 lg:grid-cols-12">
        {/* Left Column: Permissions + Global Sensitivity */}
        <div className="space-y-6 lg:col-span-5">
          {/* Permission Setup Checklist */}
          <section className="rounded-2xl border border-white/8 bg-[#131720] p-6">
            <div className="mb-4 flex items-center justify-between">
              <h2 className="font-display text-base font-semibold text-slate-100">
                Permission Setup Checklist
              </h2>
              <span className="text-xs text-slate-400">API 34–36</span>
            </div>

            <div className="divide-y divide-white/6">
              <div className="flex items-center justify-between gap-4 py-3.5 first:pt-0">
                <div className="flex items-start gap-3">
                  {permissions.overlayGranted ? (
                    <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-400" />
                  ) : (
                    <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-amber-400" />
                  )}
                  <div>
                    <p className="text-sm font-medium text-slate-100">Display over other apps</p>
                    <p className="text-xs text-slate-400">
                      SYSTEM_ALERT_WINDOW for WindowManager HUD service
                    </p>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => onTogglePermission('overlayGranted')}
                  className={`rounded-lg border px-3 py-1.5 text-xs font-medium transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                    permissions.overlayGranted
                      ? 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300'
                      : 'border-amber-500/40 bg-amber-500/10 text-amber-300'
                  }`}
                >
                  {permissions.overlayGranted ? 'Granted' : 'Grant'}
                </button>
              </div>

              <div className="flex items-center justify-between gap-4 py-3.5">
                <div className="flex items-start gap-3">
                  {permissions.shizukuGranted && permissions.shizukuRunning ? (
                    <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-400" />
                  ) : (
                    <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-amber-400" />
                  )}
                  <div>
                    <p className="text-sm font-medium text-slate-100">Shizuku Privileged Input</p>
                    <p className="text-xs text-slate-400">
                      Zero-root low-latency KeyEvent & MotionEvent injection
                    </p>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => onTogglePermission('shizukuGranted')}
                  className={`rounded-lg border px-3 py-1.5 text-xs font-medium transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                    permissions.shizukuGranted
                      ? 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300'
                      : 'border-white/12 bg-white/5 text-slate-300'
                  }`}
                >
                  {permissions.shizukuGranted ? 'Authorized' : 'Authorize'}
                </button>
              </div>

              <div className="flex items-center justify-between gap-4 py-3.5 last:pb-0">
                <div className="flex items-start gap-3">
                  {permissions.accessibilityEnabled ? (
                    <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-400" />
                  ) : (
                    <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-amber-400" />
                  )}
                  <div>
                    <p className="text-sm font-medium text-slate-100">Accessibility Fallback</p>
                    <p className="text-xs text-slate-400">
                      Non-root gesture & tap bridge when Shizuku is offline
                    </p>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => onTogglePermission('accessibilityEnabled')}
                  className={`rounded-lg border px-3 py-1.5 text-xs font-medium transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                    permissions.accessibilityEnabled
                      ? 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300'
                      : 'border-white/12 bg-white/5 text-slate-300'
                  }`}
                >
                  {permissions.accessibilityEnabled ? 'Enabled' : 'Enable'}
                </button>
              </div>
            </div>
          </section>

          {/* Sensitivity & Touch Calibration */}
          <section className="rounded-2xl border border-white/8 bg-[#131720] p-6 space-y-5">
            <div className="flex items-center justify-between">
              <h2 className="font-display text-base font-semibold text-slate-100">
                Sensitivity & Touch Calibration
              </h2>
              <Sliders className="h-4 w-4 text-slate-400" />
            </div>

            <div className="space-y-4">
              <div>
                <div className="mb-1.5 flex items-center justify-between text-xs">
                  <label htmlFor="camera-sensitivity" className="font-medium text-slate-200">
                    Camera / Cursor Sensitivity
                  </label>
                  <span className="font-mono text-emerald-400">
                    {settings.cameraSensitivity.toFixed(1)}x
                  </span>
                </div>
                <input
                  id="camera-sensitivity"
                  type="range"
                  min={0.1}
                  max={5.0}
                  step={0.1}
                  value={settings.cameraSensitivity}
                  onChange={(e) =>
                    onUpdateSettings({
                      ...settings,
                      cameraSensitivity: Number(e.target.value),
                    })
                  }
                  className="w-full accent-emerald-500 cursor-pointer"
                />
              </div>

              <div className="grid grid-cols-2 gap-4">
                <div>
                  <div className="mb-1.5 flex items-center justify-between text-xs">
                    <label htmlFor="axis-x" className="text-slate-300">
                      X Multiplier
                    </label>
                    <span className="font-mono text-slate-300">
                      {settings.axisMultiplierX.toFixed(2)}x
                    </span>
                  </div>
                  <input
                    id="axis-x"
                    type="range"
                    min={0.3}
                    max={2.5}
                    step={0.05}
                    value={settings.axisMultiplierX}
                    onChange={(e) =>
                      onUpdateSettings({
                        ...settings,
                        axisMultiplierX: Number(e.target.value),
                      })
                    }
                    className="w-full accent-emerald-500 cursor-pointer"
                  />
                </div>
                <div>
                  <div className="mb-1.5 flex items-center justify-between text-xs">
                    <label htmlFor="axis-y" className="text-slate-300">
                      Y Multiplier
                    </label>
                    <span className="font-mono text-slate-300">
                      {settings.axisMultiplierY.toFixed(2)}x
                    </span>
                  </div>
                  <input
                    id="axis-y"
                    type="range"
                    min={0.3}
                    max={2.5}
                    step={0.05}
                    value={settings.axisMultiplierY}
                    onChange={(e) =>
                      onUpdateSettings({
                        ...settings,
                        axisMultiplierY: Number(e.target.value),
                      })
                    }
                    className="w-full accent-emerald-500 cursor-pointer"
                  />
                </div>
              </div>

              <div>
                <div className="mb-1.5 flex items-center justify-between text-xs">
                  <label htmlFor="swipe-threshold" className="font-medium text-slate-200">
                    Swipe-to-Activate Threshold
                  </label>
                  <span className="font-mono text-slate-300">
                    {settings.swipeThresholdDp} dp
                  </span>
                </div>
                <input
                  id="swipe-threshold"
                  type="range"
                  min={4}
                  max={36}
                  step={1}
                  value={settings.swipeThresholdDp}
                  onChange={(e) =>
                    onUpdateSettings({
                      ...settings,
                      swipeThresholdDp: Number(e.target.value),
                    })
                  }
                  className="w-full accent-emerald-500 cursor-pointer"
                />
              </div>

              <div className="grid grid-cols-2 gap-4">
                <div>
                  <div className="mb-1.5 flex items-center justify-between text-xs">
                    <label htmlFor="cursor-speed" className="text-slate-300">
                      Virtual Cursor Speed
                    </label>
                    <span className="font-mono text-slate-300">
                      {settings.virtualCursorSpeed.toFixed(1)}x
                    </span>
                  </div>
                  <input
                    id="cursor-speed"
                    type="range"
                    min={0.5}
                    max={3.5}
                    step={0.1}
                    value={settings.virtualCursorSpeed}
                    onChange={(e) =>
                      onUpdateSettings({
                        ...settings,
                        virtualCursorSpeed: Number(e.target.value),
                      })
                    }
                    className="w-full accent-emerald-500 cursor-pointer"
                  />
                </div>

                <div>
                  <div className="mb-1.5 flex items-center justify-between text-xs">
                    <label htmlFor="cursor-size" className="text-slate-300">
                      Pointer Icon Size
                    </label>
                    <span className="font-mono text-slate-300">
                      {settings.virtualCursorSizeDp} dp
                    </span>
                  </div>
                  <input
                    id="cursor-size"
                    type="range"
                    min={14}
                    max={42}
                    step={2}
                    value={settings.virtualCursorSizeDp}
                    onChange={(e) =>
                      onUpdateSettings({
                        ...settings,
                        virtualCursorSizeDp: Number(e.target.value),
                      })
                    }
                    className="w-full accent-emerald-500 cursor-pointer"
                  />
                </div>
              </div>

              <div className="flex items-center justify-between border-t border-white/6 pt-4">
                <div>
                  <p className="text-xs font-medium text-slate-200">Prefer Shizuku Backend</p>
                  <p className="text-xs text-slate-400">
                    Fall back to AccessibilityService when disconnected
                  </p>
                </div>
                <button
                  type="button"
                  role="switch"
                  aria-checked={settings.preferShizuku}
                  aria-label="Prefer Shizuku Backend"
                  onClick={() =>
                    onUpdateSettings({
                      ...settings,
                      preferShizuku: !settings.preferShizuku,
                    })
                  }
                  className={`relative inline-flex h-6 w-11 shrink-0 items-center rounded-full transition-colors cursor-pointer ${
                    settings.preferShizuku ? 'bg-emerald-500' : 'bg-slate-700'
                  }`}
                >
                  <span
                    className={`inline-block h-4 w-4 transform rounded-full bg-white transition-transform ${
                      settings.preferShizuku ? 'translate-x-6' : 'translate-x-1'
                    }`}
                  />
                </button>
              </div>
            </div>
          </section>
        </div>

        {/* Right Column: Control Profiles & JSON Import/Export */}
        <div className="lg:col-span-7">
          <section className="rounded-2xl border border-white/8 bg-[#131720] p-6">
            <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
              <div>
                <h2 className="font-display text-base font-semibold text-slate-100">
                  Control Profiles
                </h2>
                <p className="text-xs text-slate-400">
                  Imports & exports original PojavLauncher .json (mControlDataList, mJoystickDataList, dynamicX/Y, GLFW keycodes)
                </p>
              </div>

              <div className="flex flex-wrap items-center gap-2">
                <input
                  ref={fileInputRef}
                  type="file"
                  accept="application/json,.json"
                  onChange={handleFileChange}
                  className="hidden"
                />
                <button
                  type="button"
                  onClick={() => fileInputRef.current?.click()}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-white/12 bg-[#1A202C] px-3 py-2 text-xs font-medium text-slate-200 transition-colors hover:bg-white/10 whitespace-nowrap shrink-0 cursor-pointer"
                >
                  <Upload className="h-3.5 w-3.5" />
                  Import JSON
                </button>
                <button
                  type="button"
                  onClick={() => setShowPasteForm((v) => !v)}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-white/12 bg-[#1A202C] px-3 py-2 text-xs font-medium text-slate-200 transition-colors hover:bg-white/10 whitespace-nowrap shrink-0 cursor-pointer"
                >
                  <ClipboardPaste className="h-3.5 w-3.5" />
                  Paste JSON
                </button>
                <button
                  type="button"
                  onClick={() => setShowCreateForm((v) => !v)}
                  className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-500 px-3 py-2 text-xs font-semibold text-slate-950 transition-colors hover:bg-emerald-400 whitespace-nowrap shrink-0 cursor-pointer"
                >
                  <Plus className="h-3.5 w-3.5" />
                  New Profile
                </button>
              </div>
            </div>

            {showPasteForm && (
              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  if (!pastedJson.trim()) return;
                  onImportJsonText(pastedJson);
                  setPastedJson('');
                  setShowPasteForm(false);
                }}
                className="mb-5 space-y-2.5 rounded-xl border border-white/10 bg-[#0B0E14] p-3.5"
              >
                <label
                  htmlFor="paste-pojav-json"
                  className="block text-xs font-medium text-slate-300"
                >
                  Paste original PojavLauncher control .json
                </label>
                <textarea
                  id="paste-pojav-json"
                  rows={4}
                  value={pastedJson}
                  onChange={(e) => setPastedJson(e.target.value)}
                  placeholder='{"version": 8, "scaledAt": 100, "mControlDataList": [...], "mJoystickDataList": [...]}'
                  className="w-full rounded-lg border border-white/10 bg-[#131720] p-2.5 font-mono text-[11px] text-slate-100 placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
                />
                <div className="flex items-center justify-end gap-2">
                  <button
                    type="button"
                    onClick={() => setShowPasteForm(false)}
                    className="rounded-lg border border-white/10 px-3 py-1.5 text-xs text-slate-300 hover:bg-white/5 cursor-pointer"
                  >
                    Cancel
                  </button>
                  <button
                    type="submit"
                    className="rounded-lg bg-emerald-500 px-3.5 py-1.5 text-xs font-semibold text-slate-950 hover:bg-emerald-400 cursor-pointer"
                  >
                    Import Pasted JSON
                  </button>
                </div>
              </form>
            )}

            {importError && (
              <div className="mb-4 rounded-lg border border-red-500/30 bg-red-500/10 px-3.5 py-2.5 text-xs text-red-300">
                {importError}
              </div>
            )}
            {importNotice && (
              <div className="mb-4 rounded-lg border border-emerald-500/30 bg-emerald-500/10 px-3.5 py-2.5 text-xs text-emerald-300">
                {importNotice}
              </div>
            )}

            {showCreateForm && (
              <form
                onSubmit={handleCreateSubmit}
                className="mb-5 flex items-center gap-2 rounded-xl border border-white/10 bg-[#0B0E14] p-3"
              >
                <input
                  type="text"
                  value={newProfileName}
                  onChange={(e) => setNewProfileName(e.target.value)}
                  placeholder="Profile name (e.g. Bedwars Rush)"
                  aria-label="New profile name"
                  className="flex-1 rounded-lg border border-white/10 bg-[#131720] px-3 py-2 text-xs text-slate-100 placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
                />
                <button
                  type="submit"
                  className="rounded-lg bg-emerald-500 px-3.5 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400 cursor-pointer whitespace-nowrap"
                >
                  Create
                </button>
                <button
                  type="button"
                  onClick={() => setShowCreateForm(false)}
                  className="rounded-lg border border-white/10 px-3 py-2 text-xs text-slate-300 hover:bg-white/5 cursor-pointer whitespace-nowrap"
                >
                  Cancel
                </button>
              </form>
            )}

            <div className="space-y-3">
              {profiles.map((profile) => {
                const isActive = profile.id === activeProfileId;
                return (
                  <div
                    key={profile.id}
                    className={`flex flex-col justify-between gap-4 rounded-xl border p-4 transition-colors sm:flex-row sm:items-center ${
                      isActive
                        ? 'border-emerald-500/60 bg-emerald-500/5'
                        : 'border-white/8 bg-[#0B0E14]/60 hover:border-white/15'
                    }`}
                  >
                    <button
                      type="button"
                      onClick={() => onSelectProfile(profile.id)}
                      className="flex-1 text-left cursor-pointer"
                    >
                      <div className="flex items-center gap-2 text-sm font-semibold text-slate-100">
                        <span>{profile.name}</span>
                        {isActive && (
                          <span className="text-xs font-medium text-emerald-400">· Active</span>
                        )}
                      </div>
                      <p className="mt-1 text-xs text-slate-400">
                        {profile.buttons.length} virtual buttons · {profile.description}
                      </p>
                    </button>

                    <div className="flex items-center gap-1.5 shrink-0">
                      <button
                        type="button"
                        onClick={() => onEditProfileInStudio(profile.id)}
                        className="rounded-lg border border-white/10 bg-[#1A202C] px-3 py-1.5 text-xs font-medium text-slate-200 hover:bg-white/10 cursor-pointer whitespace-nowrap"
                      >
                        Edit Layout
                      </button>
                      <button
                        type="button"
                        onClick={() => onDuplicateProfile(profile.id)}
                        aria-label={`Duplicate ${profile.name}`}
                        title="Duplicate profile"
                        className="rounded-lg border border-white/10 bg-[#1A202C] p-2 text-slate-300 hover:bg-white/10 hover:text-white cursor-pointer"
                      >
                        <Copy className="h-3.5 w-3.5" />
                      </button>
                      <button
                        type="button"
                        onClick={() => onExportProfileJson(profile)}
                        aria-label={`Export ${profile.name} JSON`}
                        title="Export .json"
                        className="rounded-lg border border-white/10 bg-[#1A202C] p-2 text-slate-300 hover:bg-white/10 hover:text-white cursor-pointer"
                      >
                        <Download className="h-3.5 w-3.5" />
                      </button>
                      {profiles.length > 1 && (
                        <button
                          type="button"
                          onClick={() => onDeleteProfile(profile.id)}
                          aria-label={`Delete ${profile.name}`}
                          title="Delete profile"
                          className="rounded-lg border border-white/10 bg-[#1A202C] p-2 text-slate-400 hover:border-red-500/40 hover:text-red-400 cursor-pointer"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          </section>
        </div>
      </div>
    </div>
  );
};
