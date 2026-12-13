import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Check, Keyboard, Search, X } from 'lucide-react';
import {
  filterKeyCatalog,
  KEY_CATEGORY_TABS,
  KeyPickerScope,
  mapKeyboardEventToKeyOption,
} from '../data/keyCatalog';
import { KeyCategory, KeyOption } from '../types/controls';

interface KeyMappingPickerModalProps {
  title?: string;
  scope?: KeyPickerScope;
  currentKeyCodeName?: string;
  currentActionType?: KeyOption['actionType'];
  currentKeyCode?: number;
  currentMouseButton?: number;
  onSelect: (opt: KeyOption) => void;
  onClose: () => void;
}

export const KeyMappingPickerModal: React.FC<KeyMappingPickerModalProps> = ({
  title = 'Select Key or Action',
  scope = 'all',
  currentKeyCodeName,
  currentActionType,
  currentKeyCode,
  currentMouseButton,
  onSelect,
  onClose,
}) => {
  const [query, setQuery] = useState('');
  const [activeCategory, setActiveCategory] = useState<'all' | KeyCategory>('all');
  const [isRecording, setIsRecording] = useState(false);
  const [recordHint, setRecordHint] = useState<string | null>(null);
  const searchInputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    searchInputRef.current?.focus();
  }, []);

  useEffect(() => {
    if (!isRecording) {
      const handleEsc = (e: KeyboardEvent) => {
        if (e.key === 'Escape') {
          e.stopPropagation();
          onClose();
        }
      };
      window.addEventListener('keydown', handleEsc);
      return () => window.removeEventListener('keydown', handleEsc);
    }

    const handleRecordKey = (e: KeyboardEvent) => {
      e.preventDefault();
      e.stopPropagation();
      const mapped = mapKeyboardEventToKeyOption({ code: e.code, key: e.key });
      setIsRecording(false);
      if (mapped) {
        onSelect(mapped);
        onClose();
      } else {
        setRecordHint(`Unrecognized key (${e.code || e.key}). Search below.`);
      }
    };
    window.addEventListener('keydown', handleRecordKey, true);
    return () => window.removeEventListener('keydown', handleRecordKey, true);
  }, [isRecording, onSelect, onClose]);

  const filtered = useMemo(
    () => filterKeyCatalog(query, activeCategory, scope),
    [query, activeCategory, scope]
  );

  const isSelected = (opt: KeyOption): boolean => {
    if (currentKeyCodeName && opt.keyCodeName === currentKeyCodeName) return true;
    if (!currentActionType || opt.actionType !== currentActionType) return false;
    if (opt.actionType === 'mouse_button') return opt.mouseButton === currentMouseButton;
    if (opt.actionType === 'key') return opt.keyCode === currentKeyCode;
    return true;
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label={title}
      onPointerDown={(e) => e.stopPropagation()}
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
      className="fixed inset-0 z-[60] flex items-center justify-center bg-black/75 p-4 backdrop-blur-sm"
    >
      <div className="w-full max-w-[680px] h-[460px] max-h-[85vh] flex flex-col rounded-2xl border border-white/15 bg-[#131720] shadow-2xl overflow-hidden">
        <div className="flex items-center justify-between border-b border-white/10 px-5 py-3.5">
          <div>
            <h3 className="font-display text-base font-bold text-slate-100">{title}</h3>
            <p className="text-[11px] text-slate-400">
              Search by key name, symbol, or KeyEvent code
            </p>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              aria-pressed={isRecording}
              onClick={() => {
                setRecordHint(null);
                setIsRecording((v) => !v);
              }}
              className={`inline-flex items-center gap-1.5 rounded-lg border px-2.5 py-1.5 text-xs font-semibold cursor-pointer transition-colors ${
                isRecording
                  ? 'border-amber-400 bg-amber-500/20 text-amber-200 animate-pulse'
                  : 'border-white/12 bg-[#1A202C] text-slate-200 hover:bg-white/10'
              }`}
            >
              <Keyboard className="h-3.5 w-3.5" />
              {isRecording ? 'Press Any Key...' : 'Record Key'}
            </button>
            <button
              type="button"
              aria-label="Close key picker"
              onClick={onClose}
              className="rounded-lg p-1.5 text-slate-400 hover:bg-white/10 hover:text-slate-100 cursor-pointer"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        </div>

        <div className="space-y-2.5 border-b border-white/10 bg-[#0F131B] px-5 py-3">
          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-slate-500" />
            <input
              ref={searchInputRef}
              type="text"
              aria-label="Search keys or keycodes"
              value={query}
              onChange={(e) => {
                setQuery(e.target.value);
                setRecordHint(null);
              }}
              placeholder="Search (e.g. W, Numpad 7, RCTRL, F12, Insert, [ )"
              className="w-full rounded-lg border border-white/12 bg-[#0B0E14] py-2 pl-9 pr-8 text-xs text-slate-100 placeholder:text-slate-500 focus:border-emerald-400 focus:outline-none"
            />
            {query && (
              <button
                type="button"
                aria-label="Clear key search"
                onClick={() => setQuery('')}
                className="absolute right-2 top-1/2 -translate-y-1/2 rounded p-1 text-slate-400 hover:text-slate-100 cursor-pointer"
              >
                <X className="h-3 w-3" />
              </button>
            )}
          </div>

          {recordHint && <p className="text-[11px] text-amber-300">{recordHint}</p>}

          <div
            role="tablist"
            aria-label="Key categories"
            className="flex items-center gap-1 overflow-x-auto pb-0.5"
          >
            {KEY_CATEGORY_TABS.map((tab) => {
              const active = activeCategory === tab.id;
              return (
                <button
                  key={tab.id}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  onClick={() => setActiveCategory(tab.id)}
                  className={`whitespace-nowrap shrink-0 rounded-md px-2 py-1 text-[11px] font-medium cursor-pointer ${
                    active
                      ? 'bg-emerald-500 text-slate-950 font-semibold'
                      : 'bg-white/5 text-slate-300 hover:bg-white/10 hover:text-slate-100'
                  }`}
                >
                  {tab.label}
                </button>
              );
            })}
          </div>
        </div>

        <div className="flex-1 overflow-y-auto divide-y divide-white/6 px-2 py-1.5">
          {filtered.length === 0 ? (
            <div className="flex flex-col items-center justify-center py-10 text-center">
              <p className="text-xs font-medium text-slate-300">No matching keys found</p>
              <button
                type="button"
                onClick={() => {
                  setQuery('');
                  setActiveCategory('all');
                }}
                className="mt-2 rounded-lg border border-white/12 bg-[#1A202C] px-3 py-1.5 text-[11px] font-medium text-emerald-300 hover:bg-white/10 cursor-pointer"
              >
                Reset filters
              </button>
            </div>
          ) : (
            filtered.map((opt) => {
              const selected = isSelected(opt);
              return (
                <button
                  key={`${opt.actionType}_${opt.keyCodeName}`}
                  type="button"
                  onClick={() => {
                    onSelect(opt);
                    onClose();
                  }}
                  className={`flex w-full min-h-[42px] items-center justify-between gap-3 rounded-lg px-3 py-2 text-left transition-colors cursor-pointer ${
                    selected
                      ? 'bg-emerald-500/12 text-emerald-200'
                      : 'text-slate-100 hover:bg-white/6'
                  }`}
                >
                  <div className="flex min-w-0 items-center gap-2">
                    <span className="truncate text-xs font-medium">{opt.label}</span>
                  </div>
                  <div className="flex shrink-0 items-center gap-2.5">
                    <span className="font-mono tabular-nums text-[11px] text-slate-400">
                      {opt.keyCodeName}
                    </span>
                    {selected && <Check className="h-3.5 w-3.5 text-emerald-400" />}
                  </div>
                </button>
              );
            })
          )}
        </div>
      </div>
    </div>
  );
};
