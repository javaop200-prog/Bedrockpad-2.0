import React, { useEffect, useState } from 'react';
import {
  Check,
  ChevronDown,
  Copy,
  Download,
  Eye,
  EyeOff,
  FolderOpen,
  Gamepad2,
  Keyboard,
  Layers,
  Plus,
  Save,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import { MACRO_TEMPLATES } from '../data/presets';
import {
  findCatalogOption,
  mapKeyboardEventToKeyOption,
  shouldAutoFillControlLabel,
} from '../data/keyCatalog';
import {
  ControlButtonData,
  ControlProfile,
  DrawerOrientation,
  KeyOption,
} from '../types/controls';
import {
  evaluateDynamicExpression,
  hexArgbToCssRgba,
  normalizeToArgbHex,
} from '../utils/pojavJsonCodec';
import { KeyMappingPickerModal } from './KeyMappingPickerModal';

interface PojavTopToolbarProps {
  profiles: ControlProfile[];
  activeProfile: ControlProfile;
  isHidden: boolean;
  justSaved: boolean;
  onSelectProfile: (id: string) => void;
  onOpenProfiles: () => void;
  onToggleHidden: () => void;
  onOpenAdd: () => void;
  onSave: () => void;
  onOpenImport: () => void;
  onExport: () => void;
  onCloseEditMode: () => void;
}

export const PojavTopToolbar: React.FC<PojavTopToolbarProps> = ({
  profiles,
  activeProfile,
  isHidden,
  justSaved,
  onSelectProfile,
  onOpenProfiles,
  onToggleHidden,
  onOpenAdd,
  onSave,
  onOpenImport,
  onExport,
  onCloseEditMode,
}) => {
  if (isHidden) {
    return (
      <div
        onPointerDown={(e) => e.stopPropagation()}
        className="absolute left-1/2 top-2 z-30 -translate-x-1/2"
      >
        <button
          type="button"
          onClick={onToggleHidden}
          className="inline-flex items-center gap-1.5 rounded-lg border border-sky-400/50 bg-[#131720]/92 px-3 py-1.5 text-xs font-semibold text-sky-300 shadow-lg backdrop-blur-md hover:bg-[#1A2130] cursor-pointer"
        >
          <Eye className="h-3.5 w-3.5" />
          Show Toolbar
        </button>
      </div>
    );
  }

  return (
    <div
      onPointerDown={(e) => e.stopPropagation()}
      data-testid="pojav-editor-toolbar"
      className="absolute inset-x-2 top-2 z-30 flex flex-wrap items-center justify-between gap-1.5 rounded-xl border border-white/15 bg-[#10141D]/92 px-2.5 py-1.5 shadow-2xl backdrop-blur-md"
    >
      <div className="flex flex-wrap items-center gap-1.5">
        <label className="sr-only" htmlFor="pojav-toolbar-profile">
          Active profile
        </label>
        <div className="relative">
          <select
            id="pojav-toolbar-profile"
            aria-label="Active profile"
            value={activeProfile.id}
            onChange={(e) => onSelectProfile(e.target.value)}
            className="appearance-none rounded-md border border-white/15 bg-[#19202D] py-1 pl-2.5 pr-7 text-[11px] font-semibold text-slate-100 focus:border-emerald-400 focus:outline-none cursor-pointer"
          >
            {profiles.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name}
              </option>
            ))}
          </select>
          <ChevronDown className="pointer-events-none absolute right-2 top-1/2 h-3 w-3 -translate-y-1/2 text-slate-400" />
        </div>

        <button
          type="button"
          onClick={onOpenProfiles}
          className="inline-flex items-center gap-1 rounded-md border border-white/12 bg-[#1A202C] px-2 py-1 text-[11px] font-medium text-slate-200 hover:bg-white/10 cursor-pointer"
        >
          <FolderOpen className="h-3 w-3 text-amber-300" />
          Profiles
        </button>

        <button
          type="button"
          onClick={onToggleHidden}
          className="inline-flex items-center gap-1 rounded-md border border-white/12 bg-[#1A202C] px-2 py-1 text-[11px] font-medium text-slate-200 hover:bg-white/10 cursor-pointer"
        >
          <EyeOff className="h-3 w-3 text-slate-400" />
          Hide
        </button>

        <button
          type="button"
          onClick={onOpenAdd}
          className="inline-flex items-center gap-1 rounded-md border border-emerald-500/40 bg-emerald-500/15 px-2.5 py-1 text-[11px] font-semibold text-emerald-300 hover:bg-emerald-500/25 cursor-pointer"
        >
          <Plus className="h-3 w-3" />
          Add
        </button>
      </div>

      <div className="flex flex-wrap items-center gap-1.5">
        <button
          type="button"
          onClick={onSave}
          className="inline-flex items-center gap-1 rounded-md border border-sky-500/40 bg-sky-500/15 px-2.5 py-1 text-[11px] font-semibold text-sky-300 hover:bg-sky-500/25 cursor-pointer"
        >
          {justSaved ? <Check className="h-3 w-3 text-emerald-400" /> : <Save className="h-3 w-3" />}
          {justSaved ? 'Saved' : 'Save'}
        </button>

        <button
          type="button"
          onClick={onOpenImport}
          className="inline-flex items-center gap-1 rounded-md border border-white/12 bg-[#1A202C] px-2 py-1 text-[11px] font-medium text-slate-200 hover:bg-white/10 cursor-pointer"
        >
          <Upload className="h-3 w-3 text-slate-300" />
          Import
        </button>

        <button
          type="button"
          onClick={onExport}
          className="inline-flex items-center gap-1 rounded-md border border-white/12 bg-[#1A202C] px-2 py-1 text-[11px] font-medium text-slate-200 hover:bg-white/10 cursor-pointer"
        >
          <Download className="h-3 w-3 text-slate-300" />
          Export
        </button>

        <button
          type="button"
          onClick={onCloseEditMode}
          className="inline-flex items-center gap-1 rounded-md bg-emerald-500 px-2.5 py-1 text-[11px] font-bold text-slate-950 hover:bg-emerald-400 cursor-pointer"
        >
          <X className="h-3 w-3 stroke-[2.5]" />
          Close
        </button>
      </div>
    </div>
  );
};

interface ProfilesModalProps {
  profiles: ControlProfile[];
  activeProfileId: string;
  onSelectProfile: (id: string) => void;
  onCreateProfile: (name: string) => void;
  onDeleteProfile: (id: string) => void;
  onClose: () => void;
}

export const ProfilesModal: React.FC<ProfilesModalProps> = ({
  profiles,
  activeProfileId,
  onSelectProfile,
  onCreateProfile,
  onDeleteProfile,
  onClose,
}) => {
  const [newName, setNewName] = useState('');

  const handleCreate = (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = newName.trim();
    if (!trimmed) return;
    onCreateProfile(trimmed);
    setNewName('');
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Profiles Manager"
      onPointerDown={(e) => e.stopPropagation()}
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4 backdrop-blur-sm"
    >
      <div className="w-full max-w-md rounded-2xl border border-white/12 bg-[#131720] p-5 shadow-2xl space-y-4">
        <div className="flex items-center justify-between border-b border-white/8 pb-3">
          <h3 className="font-display text-base font-bold text-slate-100">Control Profiles</h3>
          <button
            type="button"
            aria-label="Close profiles dialog"
            onClick={onClose}
            className="rounded-lg p-1 text-slate-400 hover:bg-white/10 hover:text-slate-100 cursor-pointer"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <form onSubmit={handleCreate} className="flex items-center gap-2">
          <input
            type="text"
            aria-label="New profile name"
            placeholder="New profile name (e.g. Bedwars)"
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            className="min-w-0 flex-1 rounded-lg border border-white/12 bg-[#0B0E14] px-3 py-2 text-xs text-slate-100 placeholder:text-slate-500 focus:border-emerald-400 focus:outline-none"
          />
          <button
            type="submit"
            disabled={!newName.trim()}
            className="inline-flex items-center gap-1 rounded-lg bg-emerald-500 px-3 py-2 text-xs font-bold text-slate-950 hover:bg-emerald-400 disabled:opacity-40 cursor-pointer shrink-0"
          >
            <Plus className="h-3.5 w-3.5" />
            New profile
          </button>
        </form>

        <div className="max-h-60 space-y-1.5 overflow-y-auto pr-1">
          {profiles.map((p) => {
            const isActive = p.id === activeProfileId;
            return (
              <div
                key={p.id}
                className={`flex items-center justify-between gap-2 rounded-xl border px-3 py-2 ${
                  isActive
                    ? 'border-emerald-500/45 bg-emerald-500/10'
                    : 'border-white/8 bg-[#0B0E14]'
                }`}
              >
                <button
                  type="button"
                  onClick={() => onSelectProfile(p.id)}
                  className="min-w-0 flex-1 text-left cursor-pointer"
                >
                  <div className="text-xs font-semibold text-slate-100 truncate">{p.name}</div>
                  <div className="text-[11px] text-slate-400">{p.buttons.length} controls</div>
                </button>
                <button
                  type="button"
                  disabled={profiles.length <= 1}
                  aria-label={`Delete profile ${p.name}`}
                  onClick={() => onDeleteProfile(p.id)}
                  className="inline-flex items-center gap-1 rounded-lg border border-red-500/25 bg-red-500/10 px-2.5 py-1 text-[11px] font-medium text-red-300 hover:bg-red-500/20 disabled:opacity-35 cursor-pointer shrink-0"
                >
                  <Trash2 className="h-3 w-3" />
                  Delete
                </button>
              </div>
            );
          })}
        </div>

        <div className="flex justify-end border-t border-white/8 pt-3">
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg border border-white/12 bg-[#1A202C] px-4 py-1.5 text-xs font-semibold text-slate-200 hover:bg-white/10 cursor-pointer"
          >
            Done
          </button>
        </div>
      </div>
    </div>
  );
};

interface AddControlModalProps {
  onAddType: (type: 'button' | 'joystick' | 'drawer') => void;
  onClose: () => void;
}

export const AddControlModal: React.FC<AddControlModalProps> = ({ onAddType, onClose }) => (
  <div
    role="dialog"
    aria-modal="true"
    aria-label="Add Control"
    onPointerDown={(e) => e.stopPropagation()}
    className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4 backdrop-blur-sm"
  >
    <div className="w-full max-w-sm rounded-2xl border border-white/12 bg-[#131720] p-5 shadow-2xl space-y-4">
      <div className="flex items-center justify-between border-b border-white/8 pb-3">
        <h3 className="font-display text-base font-bold text-slate-100">Add Control</h3>
        <button
          type="button"
          aria-label="Close add control dialog"
          onClick={onClose}
          className="rounded-lg p-1 text-slate-400 hover:bg-white/10 hover:text-slate-100 cursor-pointer"
        >
          <X className="h-4 w-4" />
        </button>
      </div>

      <div className="space-y-2">
        <button
          type="button"
          onClick={() => onAddType('button')}
          className="flex w-full items-center gap-3 rounded-xl border border-white/10 bg-[#0B0E14] p-3 text-left hover:border-emerald-500/45 hover:bg-emerald-500/5 cursor-pointer"
        >
          <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-emerald-500/15 text-emerald-300">
            <Keyboard className="h-4 w-4" />
          </div>
          <div>
            <div className="text-xs font-bold text-slate-100">Add Button</div>
            <div className="text-[11px] text-slate-400">Keyboard key, mouse click, or touch point</div>
          </div>
        </button>

        <button
          type="button"
          onClick={() => onAddType('joystick')}
          className="flex w-full items-center gap-3 rounded-xl border border-white/10 bg-[#0B0E14] p-3 text-left hover:border-sky-500/45 hover:bg-sky-500/5 cursor-pointer"
        >
          <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-sky-500/15 text-sky-300">
            <Gamepad2 className="h-4 w-4" />
          </div>
          <div>
            <div className="text-xs font-bold text-slate-100">Add Joystick</div>
            <div className="text-[11px] text-slate-400">Circular analog thumbstick for WASD movement</div>
          </div>
        </button>

        <button
          type="button"
          onClick={() => onAddType('drawer')}
          className="flex w-full items-center gap-3 rounded-xl border border-white/10 bg-[#0B0E14] p-3 text-left hover:border-amber-500/45 hover:bg-amber-500/5 cursor-pointer"
        >
          <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-amber-500/15 text-amber-300">
            <Layers className="h-4 w-4" />
          </div>
          <div>
            <div className="text-xs font-bold text-slate-100">Add Drawer</div>
            <div className="text-[11px] text-slate-400">Collapsible vertical or horizontal button stack</div>
          </div>
        </button>
      </div>

      <div className="flex justify-end">
        <button
          type="button"
          onClick={onClose}
          className="rounded-lg border border-white/12 px-3 py-1.5 text-xs font-medium text-slate-300 hover:bg-white/10 cursor-pointer"
        >
          CANCEL
        </button>
      </div>
    </div>
  </div>
);

interface ImportJsonModalProps {
  onImport: (raw: string) => void;
  onClose: () => void;
}

export const ImportJsonModal: React.FC<ImportJsonModalProps> = ({ onImport, onClose }) => {
  const [rawJson, setRawJson] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const text = await file.text();
    setRawJson(text);
    setErrorMsg(null);
  };

  const handleSubmit = () => {
    if (!rawJson.trim()) {
      setErrorMsg('Paste PojavLauncher or BedrockPad JSON first.');
      return;
    }
    try {
      onImport(rawJson);
      onClose();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Invalid JSON layout.');
    }
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Import Control JSON"
      onPointerDown={(e) => e.stopPropagation()}
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4 backdrop-blur-sm"
    >
      <div className="w-full max-w-lg rounded-2xl border border-white/12 bg-[#131720] p-5 shadow-2xl space-y-4">
        <div className="flex items-center justify-between border-b border-white/8 pb-3">
          <h3 className="font-display text-base font-bold text-slate-100">Import Pojav / BedrockPad JSON</h3>
          <button
            type="button"
            aria-label="Close import dialog"
            onClick={onClose}
            className="rounded-lg p-1 text-slate-400 hover:bg-white/10 hover:text-slate-100 cursor-pointer"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="flex items-center justify-between gap-2">
          <span className="text-xs text-slate-400">Supports mControlDataList, mDrawerDataList &amp; mJoystickDataList</span>
          <label className="inline-flex items-center gap-1.5 rounded-lg border border-white/12 bg-[#1A202C] px-3 py-1.5 text-xs font-medium text-slate-200 hover:bg-white/10 cursor-pointer shrink-0">
            <Upload className="h-3.5 w-3.5" />
            Choose .json
            <input type="file" accept=".json,application/json" onChange={handleFileChange} className="sr-only" />
          </label>
        </div>

        <textarea
          aria-label="Control layout JSON text"
          rows={8}
          value={rawJson}
          onChange={(e) => {
            setRawJson(e.target.value);
            setErrorMsg(null);
          }}
          placeholder='{"version":8,"mControlDataList":[...],"mDrawerDataList":[...],"mJoystickDataList":[...]}'
          className="w-full rounded-xl border border-white/12 bg-[#0B0E14] p-3 font-mono text-[11px] text-slate-200 placeholder:text-slate-600 focus:border-emerald-400 focus:outline-none"
        />

        {errorMsg && <p className="text-xs text-red-400">{errorMsg}</p>}

        <div className="flex justify-end gap-2 border-t border-white/8 pt-3">
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg border border-white/12 px-4 py-1.5 text-xs font-semibold text-slate-300 hover:bg-white/10 cursor-pointer"
          >
            CANCEL
          </button>
          <button
            type="button"
            onClick={handleSubmit}
            className="rounded-lg bg-emerald-500 px-4 py-1.5 text-xs font-bold text-slate-950 hover:bg-emerald-400 cursor-pointer"
          >
            IMPORT
          </button>
        </div>
      </div>
    </div>
  );
};

interface ControlPropertiesModalProps {
  button: ControlButtonData;
  canvasW: number;
  canvasH: number;
  onApply: (updated: ControlButtonData) => void;
  onDuplicate: () => void;
  onDelete: () => void;
  onClose: () => void;
}

export const ControlPropertiesModal: React.FC<ControlPropertiesModalProps> = ({
  button,
  canvasW,
  canvasH,
  onApply,
  onDuplicate,
  onDelete,
  onClose,
}) => {
  const [draft, setDraft] = useState<ControlButtonData>(() => ({
    ...button,
    bgColorHex: normalizeToArgbHex(button.bgColorHex, button.bgOpacity, '#4D000000'),
    strokeColorHex: normalizeToArgbHex(button.strokeColorHex, 1, '#FFFFFFFF'),
    xExpression: button.xExpression || `${button.xFraction.toFixed(4)} * \${screen_width}`,
    yExpression: button.yExpression || `${button.yFraction.toFixed(4)} * \${screen_height}`,
    drawerOrientation: button.drawerOrientation ?? 'VERTICAL',
    drawerButtons: button.drawerButtons ? button.drawerButtons.map((c) => ({ ...c })) : [],
  }));
  const [widthStr, setWidthStr] = useState(String(Math.round(button.widthDp)));
  const [heightStr, setHeightStr] = useState(String(Math.round(button.heightDp)));
  const [opacityPctStr, setOpacityPctStr] = useState(String(Math.round(button.bgOpacity * 100)));
  const [recordingKey, setRecordingKey] = useState(false);
  const [pickerTarget, setPickerTarget] = useState<'main' | { drawerIdx: number } | null>(null);

  const applySelectedOption = (opt: KeyOption) => {
    setDraft((prev) => {
      const nextLabel = shouldAutoFillControlLabel(prev.label) ? opt.shortLabel : prev.label;
      const nextName = shouldAutoFillControlLabel(prev.name) ? opt.shortLabel : prev.name;
      return {
        ...prev,
        label: nextLabel,
        name: nextName,
        actionType: opt.actionType,
        keyCode: opt.keyCode,
        keyCodeName: opt.keyCodeName,
        mouseButton: opt.mouseButton,
        macroSteps:
          opt.actionType === 'macro' && !prev.macroSteps?.length
            ? MACRO_TEMPLATES[0].steps.map((s) => ({ ...s }))
            : prev.macroSteps,
      };
    });
  };

  useEffect(() => {
    if (!recordingKey) return;
    const handleKey = (e: KeyboardEvent) => {
      e.preventDefault();
      e.stopPropagation();
      const mapped = mapKeyboardEventToKeyOption({ code: e.code, key: e.key });
      if (mapped) {
        applySelectedOption(mapped);
      }
      setRecordingKey(false);
    };
    window.addEventListener('keydown', handleKey, true);
    return () => window.removeEventListener('keydown', handleKey, true);
  }, [recordingKey]);

  const handleSave = (e: React.FormEvent) => {
    e.preventDefault();
    const w = Math.min(280, Math.max(20, Number(widthStr) || draft.widthDp));
    const h = Math.min(280, Math.max(20, Number(heightStr) || draft.heightDp));
    const opacityPct = Math.min(100, Math.max(0, Number(opacityPctStr) || 0));
    const opacity = Number((opacityPct / 100).toFixed(2));

    const vars = {
      screen_width: canvasW,
      screen_height: canvasH,
      width: w,
      height: h,
      margin: 4,
      preferred_scale: 1,
    };
    const evalX = evaluateDynamicExpression(draft.xExpression, vars);
    const evalY = evaluateDynamicExpression(draft.yExpression, vars);
    const xFraction = Number(
      Math.min(Math.max(0, evalX / canvasW), Math.max(0, (canvasW - w) / canvasW)).toFixed(4)
    );
    const yFraction = Number(
      Math.min(Math.max(0, evalY / canvasH), Math.max(0, (canvasH - h) / canvasH)).toFixed(4)
    );

    const normalizedBg = normalizeToArgbHex(draft.bgColorHex, opacity, '#4D000000');
    const normalizedStroke = normalizeToArgbHex(draft.strokeColorHex, 1, '#FFFFFFFF');

    onApply({
      ...draft,
      name: draft.label.trim() || draft.name,
      label: draft.label.trim() || draft.name,
      widthDp: w,
      heightDp: h,
      bgOpacity: opacity,
      bgColorHex: normalizedBg,
      strokeColorHex: normalizedStroke,
      xFraction,
      yFraction,
    });
  };

  const updateDrawerChild = (idx: number, patch: Partial<ControlButtonData>) => {
    setDraft((prev) => ({
      ...prev,
      drawerButtons: (prev.drawerButtons ?? []).map((child, i) =>
        i === idx ? { ...child, ...patch } : child
      ),
    }));
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Control properties"
      onPointerDown={(e) => e.stopPropagation()}
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4 backdrop-blur-sm"
    >
      <form
        onSubmit={handleSave}
        className="w-full max-w-lg max-h-[90vh] flex flex-col rounded-2xl border border-white/15 bg-[#131720] shadow-2xl overflow-hidden"
      >
        <div className="flex items-center justify-between border-b border-white/10 px-5 py-3.5">
          <div>
            <h3 className="font-display text-base font-bold text-slate-100">Control properties</h3>
            <p className="text-[11px] text-slate-400">
              {draft.actionType === 'joystick'
                ? 'Virtual Analog Joystick'
                : draft.actionType === 'drawer'
                ? 'Collapsible Drawer Stack'
                : 'PojavLauncher Control Button'}
            </p>
          </div>
          <div className="flex items-center gap-1.5">
            <button
              type="button"
              onClick={onDuplicate}
              aria-label="Duplicate control"
              className="inline-flex items-center gap-1 rounded-lg border border-white/12 bg-[#1A202C] px-2.5 py-1 text-xs font-medium text-slate-200 hover:bg-white/10 cursor-pointer"
            >
              <Copy className="h-3 w-3" />
              Clone
            </button>
            <button
              type="button"
              onClick={onDelete}
              aria-label="Delete control"
              className="rounded-lg border border-red-500/25 bg-red-500/10 p-1.5 text-red-300 hover:bg-red-500/20 cursor-pointer"
            >
              <Trash2 className="h-3.5 w-3.5" />
            </button>
          </div>
        </div>

        <div className="flex-1 overflow-y-auto px-5 py-4 space-y-3.5 text-xs">
          {/* Name + Key Mapping */}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-slate-400" htmlFor="prop-name">
                Name
              </label>
              <input
                id="prop-name"
                type="text"
                value={draft.label}
                onChange={(e) => setDraft({ ...draft, label: e.target.value, name: e.target.value })}
                className="w-full rounded-lg border border-white/12 bg-[#0B0E14] px-3 py-2 text-slate-100 focus:border-emerald-400 focus:outline-none"
              />
            </div>

            <div>
              <label className="mb-1 block text-slate-400" htmlFor="prop-key">
                Key mapping
              </label>
              <div className="flex items-center gap-1.5">
                <button
                  id="prop-key"
                  type="button"
                  onClick={() => setPickerTarget('main')}
                  className="flex min-w-0 flex-1 items-center justify-between gap-2 rounded-lg border border-white/12 bg-[#0B0E14] px-2.5 py-2 text-left text-slate-100 hover:border-emerald-400/70 focus:border-emerald-400 focus:outline-none cursor-pointer"
                >
                  <span className="truncate">
                    {findCatalogOption(
                      draft.actionType,
                      draft.keyCode,
                      draft.mouseButton,
                      draft.keyCodeName
                    )?.label ?? draft.keyCodeName}
                  </span>
                  <ChevronDown className="h-3.5 w-3.5 shrink-0 text-slate-400" />
                </button>
                <button
                  type="button"
                  onClick={() => setRecordingKey((v) => !v)}
                  className={`rounded-lg border px-2.5 py-2 text-[11px] font-semibold cursor-pointer shrink-0 ${
                    recordingKey
                      ? 'border-amber-400 bg-amber-500/20 text-amber-200 animate-pulse'
                      : 'border-white/12 bg-[#1A202C] text-slate-200 hover:bg-white/10'
                  }`}
                >
                  {recordingKey ? 'Press Key...' : 'Record'}
                </button>
              </div>
            </div>
          </div>

          {/* X Expression & Y Expression */}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-slate-400" htmlFor="prop-x-expr">
                X expression
              </label>
              <input
                id="prop-x-expr"
                type="text"
                value={draft.xExpression ?? ''}
                onChange={(e) => setDraft({ ...draft, xExpression: e.target.value })}
                className="w-full rounded-lg border border-white/12 bg-[#0B0E14] px-3 py-2 font-mono text-[11px] text-slate-100 focus:border-emerald-400 focus:outline-none"
              />
            </div>
            <div>
              <label className="mb-1 block text-slate-400" htmlFor="prop-y-expr">
                Y expression
              </label>
              <input
                id="prop-y-expr"
                type="text"
                value={draft.yExpression ?? ''}
                onChange={(e) => setDraft({ ...draft, yExpression: e.target.value })}
                className="w-full rounded-lg border border-white/12 bg-[#0B0E14] px-3 py-2 font-mono text-[11px] text-slate-100 focus:border-emerald-400 focus:outline-none"
              />
            </div>
          </div>

          {/* Width, Height, Opacity (0-100) */}
          <div className="grid grid-cols-3 gap-3">
            <div>
              <label className="mb-1 block text-slate-400" htmlFor="prop-width">
                Width (dp)
              </label>
              <input
                id="prop-width"
                type="number"
                min={20}
                max={280}
                value={widthStr}
                onChange={(e) => setWidthStr(e.target.value)}
                className="w-full rounded-lg border border-white/12 bg-[#0B0E14] px-3 py-2 font-mono text-slate-100 focus:border-emerald-400 focus:outline-none"
              />
            </div>
            <div>
              <label className="mb-1 block text-slate-400" htmlFor="prop-height">
                Height (dp)
              </label>
              <input
                id="prop-height"
                type="number"
                min={20}
                max={280}
                value={heightStr}
                onChange={(e) => setHeightStr(e.target.value)}
                className="w-full rounded-lg border border-white/12 bg-[#0B0E14] px-3 py-2 font-mono text-slate-100 focus:border-emerald-400 focus:outline-none"
              />
            </div>
            <div>
              <label className="mb-1 block text-slate-400" htmlFor="prop-opacity">
                Opacity (0–100)
              </label>
              <input
                id="prop-opacity"
                type="number"
                min={0}
                max={100}
                value={opacityPctStr}
                onChange={(e) => setOpacityPctStr(e.target.value)}
                className="w-full rounded-lg border border-white/12 bg-[#0B0E14] px-3 py-2 font-mono text-slate-100 focus:border-emerald-400 focus:outline-none"
              />
            </div>
          </div>

          {/* Background ARGB & Stroke ARGB */}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-slate-400" htmlFor="prop-bg-argb">
                Background ARGB
              </label>
              <div className="flex items-center gap-2">
                <span
                  aria-hidden="true"
                  className="h-8 w-8 shrink-0 rounded-md border border-white/20"
                  style={{ backgroundColor: hexArgbToCssRgba(draft.bgColorHex, 1) }}
                />
                <input
                  id="prop-bg-argb"
                  type="text"
                  value={draft.bgColorHex}
                  onChange={(e) => setDraft({ ...draft, bgColorHex: e.target.value.toUpperCase() })}
                  placeholder="#4D000000"
                  className="min-w-0 flex-1 rounded-lg border border-white/12 bg-[#0B0E14] px-3 py-2 font-mono text-slate-100 focus:border-emerald-400 focus:outline-none"
                />
              </div>
            </div>
            <div>
              <label className="mb-1 block text-slate-400" htmlFor="prop-stroke-argb">
                Stroke ARGB
              </label>
              <div className="flex items-center gap-2">
                <span
                  aria-hidden="true"
                  className="h-8 w-8 shrink-0 rounded-md border border-white/20"
                  style={{ backgroundColor: hexArgbToCssRgba(draft.strokeColorHex, 1) }}
                />
                <input
                  id="prop-stroke-argb"
                  type="text"
                  value={draft.strokeColorHex}
                  onChange={(e) =>
                    setDraft({ ...draft, strokeColorHex: e.target.value.toUpperCase() })
                  }
                  placeholder="#FFFFFFFF"
                  className="min-w-0 flex-1 rounded-lg border border-white/12 bg-[#0B0E14] px-3 py-2 font-mono text-slate-100 focus:border-emerald-400 focus:outline-none"
                />
              </div>
            </div>
          </div>

          {/* Touch Point Coordinates */}
          {draft.actionType === 'touch_point' && (
            <div className="grid grid-cols-2 gap-3 rounded-xl border border-white/10 bg-[#0B0E14] p-3">
              <div>
                <label className="mb-1 block text-slate-400" htmlFor="prop-tap-x">
                  Target Screen X (%)
                </label>
                <input
                  id="prop-tap-x"
                  type="number"
                  min={0}
                  max={100}
                  value={Math.round((draft.tapXFraction ?? 0.5) * 100)}
                  onChange={(e) =>
                    setDraft({
                      ...draft,
                      tapXFraction: Math.min(1, Math.max(0, (Number(e.target.value) || 0) / 100)),
                    })
                  }
                  className="w-full rounded-lg border border-white/12 bg-[#131720] px-2.5 py-1.5 font-mono text-slate-100"
                />
              </div>
              <div>
                <label className="mb-1 block text-slate-400" htmlFor="prop-tap-y">
                  Target Screen Y (%)
                </label>
                <input
                  id="prop-tap-y"
                  type="number"
                  min={0}
                  max={100}
                  value={Math.round((draft.tapYFraction ?? 0.5) * 100)}
                  onChange={(e) =>
                    setDraft({
                      ...draft,
                      tapYFraction: Math.min(1, Math.max(0, (Number(e.target.value) || 0) / 100)),
                    })
                  }
                  className="w-full rounded-lg border border-white/12 bg-[#131720] px-2.5 py-1.5 font-mono text-slate-100"
                />
              </div>
            </div>
          )}

          {/* Trigger + Swipeable */}
          {draft.actionType !== 'joystick' && draft.actionType !== 'drawer' && (
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="mb-1 block text-slate-400" htmlFor="prop-trigger">
                  Trigger Mode
                </label>
                <select
                  id="prop-trigger"
                  value={draft.triggerMode}
                  onChange={(e) =>
                    setDraft({
                      ...draft,
                      triggerMode: e.target.value === 'toggle' ? 'toggle' : 'momentary',
                    })
                  }
                  className="w-full rounded-lg border border-white/12 bg-[#0B0E14] px-2.5 py-2 text-slate-100"
                >
                  <option value="momentary">Hold / Momentary</option>
                  <option value="toggle">Toggle Latch</option>
                </select>
              </div>
              <div className="flex items-end pb-1">
                <label className="inline-flex items-center gap-2 cursor-pointer text-slate-200">
                  <input
                    type="checkbox"
                    checked={draft.swipeable}
                    onChange={(e) => setDraft({ ...draft, swipeable: e.target.checked })}
                    className="h-4 w-4 accent-emerald-500 rounded"
                  />
                  Swipeable button
                </label>
              </div>
            </div>
          )}

          {/* Drawer Orientation + Sub-Buttons */}
          {draft.actionType === 'drawer' && (
            <div className="space-y-2.5 rounded-xl border border-amber-500/25 bg-[#0B0E14] p-3">
              <div className="flex items-center justify-between gap-2">
                <label className="text-amber-300 font-semibold" htmlFor="prop-drawer-ori">
                  Drawer Orientation
                </label>
                <select
                  id="prop-drawer-ori"
                  value={draft.drawerOrientation ?? 'VERTICAL'}
                  onChange={(e) =>
                    setDraft({ ...draft, drawerOrientation: e.target.value as DrawerOrientation })
                  }
                  className="rounded-lg border border-white/12 bg-[#131720] px-2.5 py-1 text-slate-100"
                >
                  <option value="VERTICAL">Vertical (Auto)</option>
                  <option value="HORIZONTAL">Horizontal (Auto)</option>
                  <option value="DOWN">Down</option>
                  <option value="UP">Up</option>
                  <option value="RIGHT">Right</option>
                  <option value="LEFT">Left</option>
                </select>
              </div>

              <div className="flex items-center justify-between">
                <span className="text-slate-400">
                  Drawer Buttons ({draft.drawerButtons?.length ?? 0})
                </span>
                <button
                  type="button"
                  onClick={() => {
                    const idx = (draft.drawerButtons?.length ?? 0) + 1;
                    const child: ControlButtonData = {
                      id: `drw_sub_${Date.now()}_${idx}`,
                      name: `Sub ${idx}`,
                      label: `K${idx}`,
                      actionType: 'key',
                      keyCode: 62,
                      keyCodeName: 'KEYCODE_SPACE',
                      mouseButton: 0,
                      xFraction: 0,
                      yFraction: 0,
                      widthDp: draft.widthDp,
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
                    };
                    setDraft({
                      ...draft,
                      drawerButtons: [...(draft.drawerButtons ?? []), child],
                    });
                  }}
                  className="inline-flex items-center gap-1 rounded-md border border-amber-500/35 bg-amber-500/15 px-2 py-1 text-[11px] font-semibold text-amber-200 hover:bg-amber-500/25 cursor-pointer"
                >
                  <Plus className="h-3 w-3" />
                  Add Sub-Button
                </button>
              </div>

              <div className="max-h-36 space-y-1.5 overflow-y-auto pr-1">
                {(draft.drawerButtons ?? []).map((child, idx) => (
                  <div
                    key={child.id}
                    className="flex items-center gap-1.5 rounded-lg border border-white/8 bg-[#131720] p-1.5"
                  >
                    <input
                      type="text"
                      aria-label={`Drawer button ${idx + 1} name`}
                      value={child.label}
                      onChange={(e) =>
                        updateDrawerChild(idx, { label: e.target.value, name: e.target.value })
                      }
                      className="w-20 rounded border border-white/10 bg-[#0B0E14] px-2 py-1 text-[11px] text-slate-100"
                    />
                    <button
                      type="button"
                      aria-label={`Drawer button ${idx + 1} key`}
                      onClick={() => setPickerTarget({ drawerIdx: idx })}
                      className="flex min-w-0 flex-1 items-center justify-between gap-2 rounded border border-white/10 bg-[#0B0E14] px-2 py-1 text-left text-[11px] text-slate-100 hover:border-emerald-400/60 cursor-pointer"
                    >
                      <span className="truncate">
                        {findCatalogOption(
                          child.actionType,
                          child.keyCode,
                          child.mouseButton,
                          child.keyCodeName
                        )?.label ?? child.keyCodeName}
                      </span>
                      <ChevronDown className="h-3 w-3 shrink-0 text-slate-400" />
                    </button>
                    <button
                      type="button"
                      aria-label={`Remove drawer button ${idx + 1}`}
                      onClick={() =>
                        setDraft({
                          ...draft,
                          drawerButtons: (draft.drawerButtons ?? []).filter((_, i) => i !== idx),
                        })
                      }
                      className="p-1 text-slate-400 hover:text-red-400 cursor-pointer"
                    >
                      <Trash2 className="h-3 w-3" />
                    </button>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>

        <div className="flex items-center justify-end gap-2 border-t border-white/10 px-5 py-3.5 bg-[#0F131B]">
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg border border-white/12 px-4 py-2 text-xs font-semibold text-slate-300 hover:bg-white/10 cursor-pointer"
          >
            CANCEL
          </button>
          <button
            type="submit"
            className="rounded-lg bg-emerald-500 px-5 py-2 text-xs font-bold text-slate-950 hover:bg-emerald-400 cursor-pointer"
          >
            OK
          </button>
        </div>
      </form>

      {pickerTarget !== null && (() => {
        const isMain = pickerTarget === 'main';
        const drawerChild =
          !isMain && draft.drawerButtons ? draft.drawerButtons[pickerTarget.drawerIdx] : null;
        return (
          <KeyMappingPickerModal
            title={isMain ? 'Select Key or Action' : `Drawer Item ${(pickerTarget as { drawerIdx: number }).drawerIdx + 1} Key`}
            scope={isMain ? 'all' : 'drawer_child'}
            currentKeyCodeName={isMain ? draft.keyCodeName : drawerChild?.keyCodeName}
            currentActionType={isMain ? draft.actionType : drawerChild?.actionType}
            currentKeyCode={isMain ? draft.keyCode : drawerChild?.keyCode}
            currentMouseButton={isMain ? draft.mouseButton : drawerChild?.mouseButton}
            onSelect={(opt) => {
              if (isMain) {
                applySelectedOption(opt);
              } else {
                const idx = (pickerTarget as { drawerIdx: number }).drawerIdx;
                const prevChild = draft.drawerButtons?.[idx];
                updateDrawerChild(idx, {
                  label:
                    prevChild && shouldAutoFillControlLabel(prevChild.label)
                      ? opt.shortLabel
                      : prevChild?.label ?? opt.shortLabel,
                  name:
                    prevChild && shouldAutoFillControlLabel(prevChild.name)
                      ? opt.shortLabel
                      : prevChild?.name ?? opt.shortLabel,
                  actionType: opt.actionType,
                  keyCode: opt.keyCode,
                  keyCodeName: opt.keyCodeName,
                  mouseButton: opt.mouseButton,
                });
              }
            }}
            onClose={() => setPickerTarget(null)}
          />
        );
      })()}
    </div>
  );
};
