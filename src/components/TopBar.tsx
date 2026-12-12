import React from 'react';
import { Play } from 'lucide-react';

export type AppSection = 'dashboard' | 'studio' | 'android';

interface TopBarProps {
  activeSection: AppSection;
  onSelectSection: (section: AppSection) => void;
  onQuickLaunch: () => void;
}

export const TopBar: React.FC<TopBarProps> = ({
  activeSection,
  onSelectSection,
  onQuickLaunch,
}) => {
  const navItems: { id: AppSection; label: string }[] = [
    { id: 'dashboard', label: 'Dashboard' },
    { id: 'studio', label: 'Overlay Studio' },
    { id: 'android', label: 'Android Project' },
  ];

  return (
    <header className="sticky top-0 z-40 border-b border-white/8 bg-[#0B0E14]/95 backdrop-blur-md">
      <div className="mx-auto flex max-w-[1400px] items-center justify-between gap-4 px-4 py-3 md:gap-8 md:px-6 md:py-3.5">
        <a
          href="#dashboard"
          onClick={(e) => {
            e.preventDefault();
            onSelectSection('dashboard');
          }}
          className="font-display text-base font-bold tracking-tight text-slate-100 whitespace-nowrap shrink-0 md:text-lg"
        >
          BedrockPad
        </a>

        <nav className="flex items-center gap-4 md:gap-6" aria-label="Primary navigation">
          {navItems.map((item) => {
            const isActive = activeSection === item.id;
            const mobileShort =
              item.id === 'studio' ? 'Studio' : item.id === 'android' ? 'Android' : 'Dashboard';
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => onSelectSection(item.id)}
                className={`text-xs font-medium transition-colors whitespace-nowrap shrink-0 cursor-pointer pb-0.5 border-b-2 md:text-sm ${
                  isActive
                    ? 'text-slate-100 border-emerald-500'
                    : 'text-slate-400 border-transparent hover:text-slate-200'
                }`}
              >
                <span className="md:hidden">{mobileShort}</span>
                <span className="hidden md:inline">{item.label}</span>
              </button>
            );
          })}
        </nav>

        <div className="hidden shrink-0 sm:block">
          <button
            type="button"
            onClick={onQuickLaunch}
            className="inline-flex items-center gap-2 rounded-lg bg-emerald-500 px-4 py-2 text-xs font-semibold text-slate-950 transition-colors hover:bg-emerald-400 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Play className="h-3.5 w-3.5 fill-current" />
            Launch Overlay
          </button>
        </div>
      </div>
    </header>
  );
};
