import { useMemo, useState } from 'react'
import { toast } from 'sonner'
import { Check, CloudOff, GitCompare, History, Loader2, Save, Undo2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog'
import { RichTextView } from '@/components/chapter/RichTextEditor'
import type { DocumentKind, DocumentVersion, DocumentVersionSummary } from '@/lib/api'
import { extractApiError } from '@/lib/api'
import type { SaveStatus, StoryDocumentState } from '@/hooks/useStoryDocument'
import { diffDocuments, diffStats } from '@/lib/documentText'
import { formatTimestamp } from '@/lib/format'
import { parseOutline } from '@/lib/outline'
import { cn } from '@/lib/utils'

const NOUN: Record<DocumentKind, string> = { outline: 'outline', text: 'chapter text' }

/** "Saved", "Saving…", "Unsaved changes" or the save error, next to the editor. */
export function SaveStatusBadge({ status, error }: { status: SaveStatus; error: string | null }) {
  const content: Record<SaveStatus, React.ReactNode> = {
    loading: <>Loading…</>,
    saving: (
      <>
        <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" /> Saving…
      </>
    ),
    saved: (
      <>
        <Check className="h-3.5 w-3.5" aria-hidden="true" /> Draft saved
      </>
    ),
    unsaved: <>Unsaved changes</>,
    error: (
      <>
        <CloudOff className="h-3.5 w-3.5" aria-hidden="true" /> {error ?? "Couldn't save"}
      </>
    ),
  }
  return (
    <span
      role="status"
      className={cn(
        'inline-flex items-center gap-1 text-xs text-muted-foreground',
        status === 'error' && 'text-destructive',
      )}
    >
      {content[status]}
    </span>
  )
}

/** The "Save as new version" button and its dialog. */
export function SaveVersionButton({ document }: { document: StoryDocumentState }) {
  const [open, setOpen] = useState(false)
  const [label, setLabel] = useState('')
  const [saving, setSaving] = useState(false)

  const submit = async (event: React.FormEvent) => {
    event.preventDefault()
    setSaving(true)
    try {
      const version = await document.saveVersion(label)
      toast.success(`Saved as version ${version.versionNumber}`)
      setOpen(false)
      setLabel('')
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't save the version"))
    } finally {
      setSaving(false)
    }
  }

  return (
    <>
      <Button size="sm" onClick={() => setOpen(true)} disabled={document.status === 'loading'}>
        <Save className="mr-1 h-4 w-4" aria-hidden="true" /> Save as new version
      </Button>
      <Dialog open={open} onOpenChange={(next) => !saving && setOpen(next)}>
        <DialogContent className="sm:max-w-md">
          <form onSubmit={submit}>
            <DialogHeader>
              <DialogTitle>Save as new version</DialogTitle>
              <DialogDescription>
                Keeps a copy of the {NOUN[document.kind]} as it is now. Your draft carries on saving as usual; versions are only
                made when you ask.
              </DialogDescription>
            </DialogHeader>
            <div className="my-4 space-y-1">
              <Label htmlFor="version-label">
                Label <span className="font-normal text-muted-foreground">(optional)</span>
              </Label>
              <Input
                id="version-label"
                value={label}
                maxLength={255}
                onChange={(event) => setLabel(event.target.value)}
                placeholder="e.g. First draft, After beta read"
                autoFocus
              />
            </div>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setOpen(false)} disabled={saving}>
                Cancel
              </Button>
              <Button type="submit" disabled={saving}>
                {saving ? 'Saving…' : 'Save version'}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>
    </>
  )
}

interface VersionHistoryProps {
  document: StoryDocumentState
}

/** Saved versions, newest first, each of which can be read, compared with the draft, or restored. */
export function VersionHistory({ document }: VersionHistoryProps) {
  const kind = document.kind
  const [opened, setOpened] = useState<{ version: DocumentVersion; mode: 'read' | 'compare' } | null>(null)
  const [loadingId, setLoadingId] = useState<number | null>(null)
  const [restoring, setRestoring] = useState<DocumentVersionSummary | null>(null)
  const [busy, setBusy] = useState(false)

  const open = async (summary: DocumentVersionSummary, mode: 'read' | 'compare') => {
    setLoadingId(summary.id)
    try {
      setOpened({ version: await document.getVersion(summary.id), mode })
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't open that version"))
    } finally {
      setLoadingId(null)
    }
  }

  const restore = async (saveCurrentFirst: boolean) => {
    if (!restoring) return
    setBusy(true)
    try {
      if (saveCurrentFirst) {
        const saved = await document.saveVersion(`Before restoring version ${restoring.versionNumber}`)
        toast.success(`Current draft saved as version ${saved.versionNumber}`)
      }
      await document.restoreVersion(restoring.id)
      toast.success(`Restored version ${restoring.versionNumber}`)
      setRestoring(null)
      setOpened(null)
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't restore that version"))
    } finally {
      setBusy(false)
    }
  }

  return (
    <section aria-labelledby={`${kind}-versions-heading`} className="rounded-lg border bg-card p-4">
      <h2 id={`${kind}-versions-heading`} className="mb-3 flex items-center gap-2 text-sm font-semibold">
        <History className="h-4 w-4 text-muted-foreground" aria-hidden="true" /> Versions
      </h2>
      {document.versions.length === 0 ? (
        <p className="text-sm text-muted-foreground">
          No versions yet. Use <strong>Save as new version</strong> to keep a copy you can come back to.
        </p>
      ) : (
        <ol className="space-y-2">
          {document.versions.map((version) => (
            <li key={version.id} className="rounded-md border p-2.5">
              <div className="flex items-baseline justify-between gap-2">
                <span className="text-sm font-medium">Version {version.versionNumber}</span>
                <span className="text-xs tabular-nums text-muted-foreground">
                  {version.wordCount.toLocaleString()} words
                </span>
              </div>
              {version.label && <p className="text-sm">{version.label}</p>}
              <p className="text-xs text-muted-foreground">{formatTimestamp(version.createdAt)}</p>
              <div className="mt-2 flex flex-wrap gap-1">
                <Button
                  size="sm"
                  variant="ghost"
                  className="h-7 px-2"
                  onClick={() => open(version, 'read')}
                  disabled={loadingId === version.id}
                  aria-label={`View version ${version.versionNumber}`}
                >
                  View
                </Button>
                <Button
                  size="sm"
                  variant="ghost"
                  className="h-7 px-2"
                  onClick={() => open(version, 'compare')}
                  disabled={loadingId === version.id}
                  aria-label={`Compare version ${version.versionNumber} with the current draft`}
                >
                  <GitCompare className="mr-1 h-3.5 w-3.5" aria-hidden="true" /> Compare
                </Button>
                <Button
                  size="sm"
                  variant="ghost"
                  className="h-7 px-2"
                  onClick={() => setRestoring(version)}
                  aria-label={`Restore version ${version.versionNumber}`}
                >
                  <Undo2 className="mr-1 h-3.5 w-3.5" aria-hidden="true" /> Restore
                </Button>
              </div>
            </li>
          ))}
        </ol>
      )}

      <Dialog open={!!opened} onOpenChange={(next) => !next && setOpened(null)}>
        <DialogContent className="max-h-[85vh] overflow-y-auto sm:max-w-3xl">
          {opened && (
            <>
              <DialogHeader>
                <DialogTitle>
                  Version {opened.version.versionNumber}
                  {opened.version.label ? `: ${opened.version.label}` : ''}
                </DialogTitle>
                <DialogDescription>
                  Saved {formatTimestamp(opened.version.createdAt)} · {opened.version.wordCount.toLocaleString()} words
                </DialogDescription>
              </DialogHeader>
              <div className="flex gap-1" role="tablist" aria-label="Version view">
                {(['read', 'compare'] as const).map((mode) => (
                  <Button
                    key={mode}
                    role="tab"
                    aria-selected={opened.mode === mode}
                    size="sm"
                    variant={opened.mode === mode ? 'secondary' : 'ghost'}
                    onClick={() => setOpened({ ...opened, mode })}
                  >
                    {mode === 'read' ? 'Read' : 'Compare with current draft'}
                  </Button>
                ))}
              </div>
              <div className="rounded-md border p-4">
                {opened.mode === 'read' ? (
                  <DocumentView kind={kind} content={opened.version.content} />
                ) : (
                  <DiffView kind={kind} before={opened.version.content} after={document.content ?? ''} />
                )}
              </div>
              <DialogFooter>
                <Button variant="outline" onClick={() => setRestoring(opened.version)}>
                  <Undo2 className="mr-1 h-4 w-4" aria-hidden="true" /> Restore this version
                </Button>
              </DialogFooter>
            </>
          )}
        </DialogContent>
      </Dialog>

      <AlertDialog open={!!restoring} onOpenChange={(next) => !next && !busy && setRestoring(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Restore version {restoring?.versionNumber}?</AlertDialogTitle>
            <AlertDialogDescription>
              Your current draft will be replaced by this version. The draft isn't kept unless you save it as a version
              first. Your saved versions aren't changed.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={busy}>Cancel</AlertDialogCancel>
            <Button variant="outline" disabled={busy} onClick={() => restore(true)}>
              Save draft as a version, then restore
            </Button>
            <AlertDialogAction
              disabled={busy}
              onClick={(event) => {
                event.preventDefault()
                void restore(false)
              }}
            >
              Restore
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </section>
  )
}

/** Read-only rendering of an outline or chapter text. */
export function DocumentView({ kind, content }: { kind: DocumentKind; content: string }) {
  if (kind === 'text') {
    return content ? <RichTextView content={content} /> : <p className="text-sm text-muted-foreground">Empty.</p>
  }
  const items = parseOutline(content)
  if (items.length === 0) return <p className="text-sm text-muted-foreground">Empty.</p>
  return (
    <ul className="space-y-1 text-sm">
      {items.map((item) => (
        <li key={item.id} style={{ paddingLeft: `${item.depth * 1.5}rem` }} className={cn(item.depth === 0 && 'font-medium')}>
          • {item.text}
        </li>
      ))}
    </ul>
  )
}

/** Word-level (text) or line-level (outline) differences from a version to the current draft. */
export function DiffView({ kind, before, after }: { kind: DocumentKind; before: string; after: string }) {
  const parts = useMemo(() => diffDocuments(kind, before, after), [kind, before, after])
  const stats = useMemo(() => diffStats(parts), [parts])
  const unchanged = parts.every((part) => !part.added && !part.removed)

  return (
    <div className="space-y-3">
      <p className="text-xs text-muted-foreground">
        {unchanged ? (
          'The current draft is the same as this version.'
        ) : (
          <>
            Changes since this version:{' '}
            <span className="text-emerald-700 dark:text-emerald-400">+{stats.added.toLocaleString()} words added</span>,{' '}
            <span className="text-red-700 dark:text-red-400">−{stats.removed.toLocaleString()} removed</span>
          </>
        )}
      </p>
      <div className={cn('whitespace-pre-wrap text-sm leading-7', kind === 'text' && 'font-serif')}>
        {parts.map((part, index) =>
          part.added ? (
            <ins key={index} className="rounded-sm bg-emerald-100 text-emerald-900 no-underline dark:bg-emerald-900/40 dark:text-emerald-100">
              {part.value}
            </ins>
          ) : part.removed ? (
            <del key={index} className="rounded-sm bg-red-100 text-red-900 dark:bg-red-900/40 dark:text-red-100">
              {part.value}
            </del>
          ) : (
            <span key={index}>{part.value}</span>
          ),
        )}
      </div>
    </div>
  )
}
