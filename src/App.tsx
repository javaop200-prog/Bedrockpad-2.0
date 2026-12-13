/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import React, { useEffect, useState } from 'react';
import {
  DEFAULT_PERMISSIONS,
  DEFAULT_SETTINGS,
  PRESET_PROFILES,
} from './data/presets';
import {
  ControlProfile,
  GlobalSettings,
  PermissionChecklistState,
} from './types/controls';
import {
  exportProfileToJson,
  importProfileFromJson,
} from './utils/layoutEngine';
import { AppSection, TopBar } from './components/TopBar';
import { DashboardView } from './components/DashboardView';
import { OverlayStudioView } from './components/OverlayStudioView';
import { AndroidProjectView } from './components/AndroidProjectView';

const STORAGE_PROFILES_KEY = 'bedrockpad_profiles_v4';
const STORAGE_ACTIVE_ID_KEY = 'bedrockpad_active_profile_v4';
const STORAGE_SETTINGS_KEY = 'bedrockpad_settings_v2';

function loadInitialProfiles(): ControlProfile[] {
  try {
    const raw = localStorage.getItem(STORAGE_PROFILES_KEY);
    if (raw) {
      const parsed = JSON.parse(raw);
      if (Array.isArray(parsed) && parsed.length > 0) {
        return parsed.map((prof: ControlProfile) => {
          if (prof.id === 'preset_pojav_pvp' && (prof.version ?? 0) < 6) {
            return PRESET_PROFILES[0];
          }
          return prof;
        });
      }
    }
  } catch {
    // ignore storage errors
  }
  return PRESET_PROFILES;
}

function loadInitialSettings(): GlobalSettings {
  try {
    const raw = localStorage.getItem(STORAGE_SETTINGS_KEY);
    if (raw) {
      const parsed = JSON.parse(raw);
      return {
        ...DEFAULT_SETTINGS,
        ...parsed,
        selectedApps: Array.isArray(parsed.selectedApps)
          ? parsed.selectedApps
          : DEFAULT_SETTINGS.selectedApps,
        activeAppPackage:
          typeof parsed.activeAppPackage === 'string'
            ? parsed.activeAppPackage
            : DEFAULT_SETTINGS.activeAppPackage,
        swipeableEnabled:
          typeof parsed.swipeableEnabled === 'boolean'
            ? parsed.swipeableEnabled
            : DEFAULT_SETTINGS.swipeableEnabled,
      };
    }
  } catch {
    // ignore storage errors
  }
  return DEFAULT_SETTINGS;
}

export default function App() {
  const [activeSection, setActiveSection] = useState<AppSection>(() => {
    const params = new URLSearchParams(window.location.search);
    return params.get('autostart') === '1' ? 'studio' : 'dashboard';
  });

  const [profiles, setProfiles] = useState<ControlProfile[]>(loadInitialProfiles);
  const [activeProfileId, setActiveProfileId] = useState<string>(() => {
    const saved = localStorage.getItem(STORAGE_ACTIVE_ID_KEY);
    return saved || PRESET_PROFILES[0].id;
  });
  const [settings, setSettings] = useState<GlobalSettings>(loadInitialSettings);
  const [permissions, setPermissions] =
    useState<PermissionChecklistState>(DEFAULT_PERMISSIONS);
  const [importError, setImportError] = useState<string | null>(null);
  const [importNotice, setImportNotice] = useState<string | null>(null);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_PROFILES_KEY, JSON.stringify(profiles));
    } catch {
      // ignore quota errors
    }
  }, [profiles]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_ACTIVE_ID_KEY, activeProfileId);
    } catch {
      // ignore quota errors
    }
  }, [activeProfileId]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_SETTINGS_KEY, JSON.stringify(settings));
    } catch {
      // ignore quota errors
    }
  }, [settings]);

  const activeProfile =
    profiles.find((p) => p.id === activeProfileId) ?? profiles[0] ?? PRESET_PROFILES[0];

  const handleTogglePermission = (key: keyof PermissionChecklistState) => {
    setPermissions((prev) => ({ ...prev, [key]: !prev[key] }));
  };

  const handleCreateProfile = (name: string) => {
    const created: ControlProfile = {
      id: `prof_${Date.now()}`,
      name,
      description: 'Custom user layout',
      version: 2,
      buttons: PRESET_PROFILES[0].buttons.map((b) => ({ ...b })),
      updatedAtEpochMs: Date.now(),
    };
    setProfiles((prev) => [...prev, created]);
    setActiveProfileId(created.id);
    setImportError(null);
    setImportNotice(`Created profile "${created.name}".`);
  };

  const handleDuplicateProfile = (id: string) => {
    const source = profiles.find((p) => p.id === id);
    if (!source) return;
    const copy: ControlProfile = {
      ...source,
      id: `prof_${Date.now()}`,
      name: `${source.name} Copy`,
      buttons: source.buttons.map((b) => ({ ...b })),
      updatedAtEpochMs: Date.now(),
    };
    setProfiles((prev) => [...prev, copy]);
    setActiveProfileId(copy.id);
    setImportError(null);
    setImportNotice(`Duplicated "${source.name}" as "${copy.name}".`);
  };

  const handleDeleteProfile = (id: string) => {
    if (profiles.length <= 1) return;
    const next = profiles.filter((p) => p.id !== id);
    setProfiles(next);
    if (activeProfileId === id) {
      setActiveProfileId(next[0].id);
    }
  };

  const handleUpdateProfile = (updated: ControlProfile) => {
    setProfiles((prev) =>
      prev.map((p) =>
        p.id === updated.id ? { ...updated, updatedAtEpochMs: Date.now() } : p
      )
    );
  };

  const handleImportJsonText = (raw: string) => {
    try {
      const result = importProfileFromJson(raw);
      setProfiles((prev) => [...prev, result.profile]);
      setActiveProfileId(result.profile.id);
      if (result.settings) {
        setSettings((prev) => ({ ...prev, ...result.settings }));
      }
      setImportError(null);
      setImportNotice(`Imported "${result.profile.name}" (${result.profile.buttons.length} buttons).`);
    } catch (err) {
      setImportNotice(null);
      setImportError(err instanceof Error ? err.message : 'Failed to import JSON layout.');
    }
  };

  const handleExportProfileJson = (profile: ControlProfile) => {
    const json = exportProfileToJson(profile, settings);
    const blob = new Blob([json], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${profile.name.toLowerCase().replace(/\s+/g, '_')}_layout.json`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  };

  const handleLaunchOverlay = (targetPackage?: string) => {
    if (!permissions.overlayGranted) return;
    if (typeof targetPackage === 'string') {
      setSettings((prev) => ({ ...prev, activeAppPackage: targetPackage }));
    }
    setActiveSection('studio');
  };

  return (
    <div className="min-h-screen bg-[#0B0E14] text-slate-100">
      <TopBar
        activeSection={activeSection}
        onSelectSection={setActiveSection}
        onQuickLaunch={() => handleLaunchOverlay()}
      />

      <main>
        {activeSection === 'dashboard' && (
          <DashboardView
            permissions={permissions}
            onTogglePermission={handleTogglePermission}
            profiles={profiles}
            activeProfileId={activeProfile.id}
            settings={settings}
            onSelectProfile={setActiveProfileId}
            onCreateProfile={handleCreateProfile}
            onDuplicateProfile={handleDuplicateProfile}
            onDeleteProfile={handleDeleteProfile}
            onEditProfileInStudio={(id) => {
              setActiveProfileId(id);
              setActiveSection('studio');
            }}
            onImportJsonText={handleImportJsonText}
            onExportProfileJson={handleExportProfileJson}
            onUpdateSettings={setSettings}
            onLaunchOverlayAndApp={handleLaunchOverlay}
            importError={importError}
            importNotice={importNotice}
          />
        )}

        {activeSection === 'studio' && (
          <OverlayStudioView
            profiles={profiles}
            activeProfile={activeProfile}
            settings={settings}
            permissions={permissions}
            onSelectProfile={setActiveProfileId}
            onCreateProfile={handleCreateProfile}
            onDeleteProfile={handleDeleteProfile}
            onUpdateProfile={handleUpdateProfile}
            onUpdateSettings={setSettings}
            onImportJsonText={handleImportJsonText}
            onExportJson={handleExportProfileJson}
          />
        )}

        {activeSection === 'android' && <AndroidProjectView />}
      </main>
    </div>
  );
}
