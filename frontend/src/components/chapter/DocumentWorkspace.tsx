import type { StoryDocumentState } from '@/hooks/useStoryDocument'
import { SaveStatusBadge, SaveVersionButton, VersionHistory } from '@/components/chapter/VersionHistory'

interface DocumentWorkspaceProps {
  title: string
  hint: string
  document: StoryDocumentState
  children: React.ReactNode
}

/** The outline and writing tabs: the editor, its save status, and the version history beside it. */
export function DocumentWorkspace({ title, hint, document, children }: DocumentWorkspaceProps) {
  return (
    <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_18rem]">
      <div className="min-w-0 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-lg font-semibold">{title}</h2>
            <p className="text-sm text-muted-foreground">{hint}</p>
          </div>
          <div className="flex items-center gap-3">
            <SaveStatusBadge status={document.status} error={document.error} />
            <SaveVersionButton document={document} />
          </div>
        </div>
        {document.content === null ? (
          document.status === 'error' ? (
            <p role="alert" className="rounded-lg border p-6 text-sm text-destructive">
              {document.error}
            </p>
          ) : (
            <div className="h-64 animate-pulse rounded-lg bg-muted" aria-busy="true" />
          )
        ) : (
          children
        )}
      </div>
      <aside className="lg:sticky lg:top-40 lg:self-start">
        <VersionHistory document={document} />
      </aside>
    </div>
  )
}
