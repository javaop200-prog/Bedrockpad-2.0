import React, { useMemo, useState } from 'react';
import JSZip from 'jszip';
import { Check, Copy, Download, FileCode2, FolderTree } from 'lucide-react';
import workflowYaml from '../../android/.github/workflows/build-apk.yml?raw';
import rootWorkflowYaml from '../../.github/workflows/build-apk.yml?raw';

const androidRawFiles = import.meta.glob('/android/**/*', {
  query: '?raw',
  import: 'default',
  eager: true,
}) as Record<string, string>;

interface ProjectFileEntry {
  path: string;
  content: string;
}

export const AndroidProjectView: React.FC = () => {
  const files: ProjectFileEntry[] = useMemo(() => {
    const map = new Map<string, string>();
    Object.entries(androidRawFiles).forEach(([fullPath, content]) => {
      const cleanPath = fullPath.replace(/^\/android\//, '');
      map.set(cleanPath, content);
    });
    map.set('.github/workflows/build-apk.yml', workflowYaml);

    return Array.from(map.entries())
      .map(([path, content]) => ({ path, content }))
      .sort((a, b) => a.path.localeCompare(b.path));
  }, []);

  const [selectedPath, setSelectedPath] = useState<string>(
    () =>
      files.find((f) => f.path.endsWith('OverlayForegroundService.kt'))?.path ??
      files[0]?.path ??
      ''
  );
  const [copied, setCopied] = useState(false);
  const [copiedWorkflow, setCopiedWorkflow] = useState(false);
  const [downloading, setDownloading] = useState(false);

  const selectedFile = files.find((f) => f.path === selectedPath) ?? files[0];

  const handleCopy = async () => {
    if (!selectedFile) return;
    await navigator.clipboard.writeText(selectedFile.content);
    setCopied(true);
    setTimeout(() => setCopied(false), 1600);
  };

  const handleCopyRootWorkflow = async () => {
    await navigator.clipboard.writeText(rootWorkflowYaml);
    setCopiedWorkflow(true);
    setTimeout(() => setCopiedWorkflow(false), 1800);
  };

  const handleDownloadZip = async () => {
    setDownloading(true);
    try {
      const zip = new JSZip();
      files.forEach((f) => {
        zip.file(`BedrockPad/${f.path}`, f.content);
      });
      const blob = await zip.generateAsync({ type: 'blob' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'BedrockPad-Android-Kotlin.zip';
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
    } finally {
      setDownloading(false);
    }
  };

  return (
    <div className="mx-auto max-w-[1400px] space-y-6 px-6 py-8">
      <div className="flex flex-col justify-between gap-4 border-b border-white/8 pb-6 sm:flex-row sm:items-center">
        <div>
          <h1 className="font-display text-2xl font-bold text-slate-100">
            Android Kotlin Project & APK Build Package
          </h1>
          <p className="mt-1 text-sm text-slate-400">
            Complete Jetpack Compose + Material 3 source targeting Android 14–16 (API 34–36) with
            Shizuku, AccessibilityService fallback, WindowManager overlay, and GitHub Actions APK
            workflow.
          </p>
        </div>

        <button
          type="button"
          onClick={handleDownloadZip}
          disabled={downloading}
          className="inline-flex items-center gap-2 rounded-xl bg-emerald-500 px-5 py-3 text-xs font-semibold text-slate-950 transition-colors hover:bg-emerald-400 disabled:opacity-60 cursor-pointer whitespace-nowrap shrink-0"
        >
          <Download className="h-4 w-4" />
          {downloading ? 'Packaging ZIP...' : 'Download Android Project (.zip)'}
        </button>
      </div>

      {/* Build Instructions Banner */}
      <div className="flex flex-col gap-3 rounded-xl border border-white/8 bg-[#131720] p-4 text-xs text-slate-300 leading-relaxed sm:flex-row sm:items-center sm:justify-between">
        <div>
          <span className="font-semibold text-slate-100">GitHub APK Build:</span> GitHub Actions
          only reads workflows placed at the repository root{' '}
          <code className="text-emerald-400">.github/workflows/build-apk.yml</code> (not{' '}
          <code className="text-slate-400">android/.github/workflows/</code>). Once added to your
          repo root and pushed, GitHub builds and publishes{' '}
          <code className="text-emerald-400">BedrockPad-debug.apk</code> straight to your
          repository&apos;s <strong className="text-slate-100">Releases</strong> &amp;{' '}
          <strong className="text-slate-100">Actions</strong> tabs.
        </div>
        <button
          type="button"
          onClick={handleCopyRootWorkflow}
          className="inline-flex items-center gap-1.5 rounded-lg border border-emerald-500/30 bg-emerald-500/15 px-3 py-2 text-xs font-medium text-emerald-300 hover:bg-emerald-500/25 cursor-pointer whitespace-nowrap shrink-0"
        >
          {copiedWorkflow ? <Check className="h-3.5 w-3.5" /> : <Copy className="h-3.5 w-3.5" />}
          {copiedWorkflow ? 'Copied Workflow YAML' : 'Copy Root Workflow YAML'}
        </button>
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* File Tree */}
        <aside className="rounded-2xl border border-white/8 bg-[#131720] p-4 lg:col-span-4">
          <div className="mb-3 flex items-center gap-2 text-xs font-semibold text-slate-200">
            <FolderTree className="h-4 w-4 text-emerald-400" />
            Project Files ({files.length})
          </div>
          <div className="max-h-[560px] space-y-1 overflow-y-auto pr-1">
            {files.map((file) => {
              const active = file.path === selectedFile?.path;
              return (
                <button
                  key={file.path}
                  type="button"
                  onClick={() => setSelectedPath(file.path)}
                  className={`flex w-full items-center gap-2 rounded-lg px-2.5 py-2 text-left font-mono text-xs transition-colors cursor-pointer ${
                    active
                      ? 'bg-emerald-500/15 text-emerald-300'
                      : 'text-slate-300 hover:bg-white/5 hover:text-slate-100'
                  }`}
                >
                  <FileCode2 className="h-3.5 w-3.5 shrink-0 opacity-75" />
                  <span className="truncate">{file.path}</span>
                </button>
              );
            })}
          </div>
        </aside>

        {/* Source Viewer */}
        <section className="rounded-2xl border border-white/8 bg-[#131720] lg:col-span-8 flex flex-col overflow-hidden">
          <div className="flex items-center justify-between border-b border-white/8 px-4 py-3">
            <span className="font-mono text-xs text-slate-200 truncate">
              {selectedFile?.path}
            </span>
            <button
              type="button"
              onClick={handleCopy}
              className="inline-flex items-center gap-1.5 rounded-lg border border-white/10 bg-[#1A202C] px-3 py-1.5 text-xs font-medium text-slate-200 hover:bg-white/10 cursor-pointer shrink-0"
            >
              {copied ? <Check className="h-3.5 w-3.5 text-emerald-400" /> : <Copy className="h-3.5 w-3.5" />}
              {copied ? 'Copied' : 'Copy'}
            </button>
          </div>
          <pre className="max-h-[560px] overflow-auto bg-[#0B0E14] p-4 font-mono text-xs leading-relaxed text-slate-200">
            <code>{selectedFile?.content ?? ''}</code>
          </pre>
        </section>
      </div>
    </div>
  );
};
