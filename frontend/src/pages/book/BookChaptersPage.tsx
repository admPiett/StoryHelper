import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import { ArrowDown, ArrowUp, Clock, Eye, Pencil, Plus, Trash2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@/components/ui/dialog'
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
import { ChapterForm } from '@/components/ChapterForm'
import { CharacterMentionInput } from '@/components/CharacterMentionInput'
import { MentionText } from '@/components/MentionText'
import { Badge } from '@/components/ui/badge'
import { useCalendar } from '@/hooks/useCalendars'
import type { BookChapterSummary, ChapterRequest, StoryCalendar } from '@/lib/api'
import { formatDays } from '@/lib/calendar'
import { chapterApi, extractApiError } from '@/lib/api'
import { formatTimestamp } from '@/lib/format'
import { chapterPath } from '@/pages/chapter/chapterContext'
import { useBookPage } from '@/pages/book/bookContext'

/** The book's chapters in order, each with its description, which can be edited in place. */
export function BookChaptersPage() {
  const { page, reload } = useBookPage()
  const navigate = useNavigate()
  const calendar = useCalendar(page.series.id)
  const bookId = page.book.id
  const [creating, setCreating] = useState(false)
  const [saving, setSaving] = useState(false)
  const [deleting, setDeleting] = useState<BookChapterSummary | null>(null)
  const [moving, setMoving] = useState<number | null>(null)

  // Word counts change on the chapter pages; refresh them on arrival.
  useEffect(() => {
    void reload()
  }, [reload])

  const update = (chapter: BookChapterSummary, changes: Partial<ChapterRequest>) =>
    chapterApi.update(chapter.id, {
      bookId,
      title: chapter.title,
      description: chapter.description ?? undefined,
      orderNumber: chapter.orderNumber,
      ...changes,
    })

  const saveDescription = async (chapter: BookChapterSummary, description: string) => {
    await update(chapter, { description: description.trim() || undefined })
    await reload()
  }

  // Moving a chapter renumbers its neighbours on the server, so reload the list afterwards.
  const move = async (chapter: BookChapterSummary, offset: -1 | 1) => {
    setMoving(chapter.id)
    try {
      await update(chapter, { orderNumber: chapter.orderNumber + offset })
      await reload()
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't move the chapter"))
    } finally {
      setMoving(null)
    }
  }

  const create = async (request: ChapterRequest) => {
    setSaving(true)
    try {
      const { data: created } = await chapterApi.create({ ...request, bookId })
      await reload()
      setCreating(false)
      toast.success(`Added “${created.title}”`, {
        action: { label: 'Open', onClick: () => navigate(chapterPath(created.id)) },
      })
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't create the chapter"))
    } finally {
      setSaving(false)
    }
  }

  const remove = async () => {
    if (!deleting) return
    try {
      await chapterApi.delete(deleting.id)
      await reload()
      toast.success(`Deleted “${deleting.title}”`)
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't delete the chapter"))
    } finally {
      setDeleting(null)
    }
  }

  const described = page.chapters.filter((chapter) => chapter.description?.trim()).length

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 className="text-lg font-semibold">Chapters</h2>
          <p className="text-sm text-muted-foreground">
            {page.chapters.length === 0
              ? 'No chapters yet.'
              : `${page.chapters.length} ${page.chapters.length === 1 ? 'chapter' : 'chapters'} · ${page.totalWords.toLocaleString()} words written · ${described} described`}
          </p>
        </div>
        <Button onClick={() => setCreating(true)}>
          <Plus className="mr-1 h-4 w-4" aria-hidden="true" /> New chapter
        </Button>
      </div>

      {page.chapters.length === 0 ? (
        <Card className="p-10 text-center">
          <p className="font-medium">This book has no chapters yet.</p>
          <p className="mt-1 text-sm text-muted-foreground">
            Add one to start planning it. Each chapter gets its own outline and writing space.
          </p>
          <Button className="mt-4" onClick={() => setCreating(true)}>
            <Plus className="mr-1 h-4 w-4" aria-hidden="true" /> New chapter
          </Button>
        </Card>
      ) : (
        <ol className="space-y-3" aria-label="Chapters">
          {page.chapters.map((chapter, index) => (
            <ChapterRow
              key={chapter.id}
              chapter={chapter}
              calendar={calendar ?? null}
              first={index === 0}
              last={index === page.chapters.length - 1}
              moving={moving === chapter.id}
              onMove={(offset) => void move(chapter, offset)}
              onSaveDescription={(description) => saveDescription(chapter, description)}
              onDelete={() => setDeleting(chapter)}
            />
          ))}
        </ol>
      )}

      <Dialog open={creating} onOpenChange={(open) => !saving && setCreating(open)}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>New chapter</DialogTitle>
          </DialogHeader>
          {creating && (
            <ChapterForm
              bookId={bookId}
              chapterCount={page.chapters.length}
              isLoading={saving}
              onSubmit={create}
              onCancel={() => setCreating(false)}
            />
          )}
        </DialogContent>
      </Dialog>

      <AlertDialog open={!!deleting} onOpenChange={(open) => !open && setDeleting(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Delete “{deleting?.title}”?</AlertDialogTitle>
            <AlertDialogDescription>
              This deletes the chapter with its outline, text and every saved version. Later chapters move up one place.
              This can't be undone.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction onClick={remove} className="bg-destructive text-destructive-foreground hover:bg-destructive/90">
              Delete chapter
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}

function ChapterRow({
  chapter,
  calendar,
  first,
  last,
  moving,
  onMove,
  onSaveDescription,
  onDelete,
}: {
  chapter: BookChapterSummary
  calendar: StoryCalendar | null
  first: boolean
  last: boolean
  moving: boolean
  onMove: (offset: -1 | 1) => void
  onSaveDescription: (description: string) => Promise<void>
  onDelete: () => void
}) {
  const [editing, setEditing] = useState(false)
  const [draft, setDraft] = useState('')
  const [saving, setSaving] = useState(false)
  const inputId = `chapter-${chapter.id}-description`

  const startEditing = () => {
    setDraft(chapter.description ?? '')
    setEditing(true)
  }

  const save = async (event: React.FormEvent) => {
    event.preventDefault()
    setSaving(true)
    try {
      await onSaveDescription(draft)
      setEditing(false)
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't save the description"))
    } finally {
      setSaving(false)
    }
  }

  return (
    <li>
      <Card className="p-4">
        <div className="flex items-start gap-3">
          <span
            className="mt-0.5 flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-muted text-sm font-semibold tabular-nums"
            aria-hidden="true"
          >
            {chapter.orderNumber}
          </span>
          <div className="min-w-0 flex-1">
            <div className="flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1">
              <h3 className="font-medium">
                <span className="sr-only">Chapter {chapter.orderNumber}: </span>
                <Link to={chapterPath(chapter.id)} className="hover:underline">
                  {chapter.title}
                </Link>
              </h3>
              <ChapterStats chapter={chapter} />
            </div>
            {(chapter.prelude || chapter.startDay != null) && (
              <p className="mt-0.5 flex flex-wrap items-center gap-1.5 text-xs text-muted-foreground">
                <Clock className="h-3.5 w-3.5" aria-hidden="true" />
                {chapter.prelude && <Badge variant="secondary" className="px-1.5 py-0 text-[11px]">Prelude</Badge>}
                {chapter.startDay != null && <span>{formatDays(calendar, chapter.startDay, chapter.endDay)}</span>}
              </p>
            )}
            {chapter.povCharacters.length > 0 && (
              <p className="mt-0.5 flex items-center gap-1 text-xs text-muted-foreground">
                <Eye className="h-3.5 w-3.5" aria-hidden="true" />
                <span className="sr-only">Point of view:</span> {chapter.povCharacters.join(', ')}
              </p>
            )}

            {editing ? (
              <form onSubmit={save} className="mt-3 space-y-2">
                <label htmlFor={inputId} className="sr-only">
                  Description of {chapter.title}
                </label>
                <CharacterMentionInput
                  id={inputId}
                  value={draft}
                  onChange={setDraft}
                  sourceType="CHAPTER"
                  sourceId={chapter.id}
                  placeholder="What happens, in a sentence or two. Type @ to mention a character."
                />
                <div className="flex gap-2">
                  <Button type="submit" size="sm" disabled={saving}>
                    {saving ? 'Saving…' : 'Save'}
                  </Button>
                  <Button type="button" size="sm" variant="outline" onClick={() => setEditing(false)} disabled={saving}>
                    Cancel
                  </Button>
                </div>
              </form>
            ) : (
              <div className="group mt-2 flex items-start gap-2">
                <div className="min-w-0 flex-1">
                  {chapter.description?.trim() ? (
                    <MentionText text={chapter.description} sourceType="CHAPTER" sourceId={chapter.id} className="text-sm" />
                  ) : (
                    <button type="button" onClick={startEditing} className="text-sm italic text-muted-foreground hover:text-foreground">
                      Add a description…
                    </button>
                  )}
                </div>
                {chapter.description?.trim() && (
                  <Button
                    size="icon"
                    variant="ghost"
                    className="h-7 w-7 shrink-0"
                    onClick={startEditing}
                    aria-label={`Edit description of ${chapter.title}`}
                  >
                    <Pencil className="h-3.5 w-3.5" aria-hidden="true" />
                  </Button>
                )}
              </div>
            )}
          </div>

          <div className="flex shrink-0 items-center gap-1">
            <Button
              size="icon"
              variant="ghost"
              className="h-8 w-8"
              disabled={first || moving}
              onClick={() => onMove(-1)}
              aria-label={`Move ${chapter.title} up`}
            >
              <ArrowUp className="h-4 w-4" aria-hidden="true" />
            </Button>
            <Button
              size="icon"
              variant="ghost"
              className="h-8 w-8"
              disabled={last || moving}
              onClick={() => onMove(1)}
              aria-label={`Move ${chapter.title} down`}
            >
              <ArrowDown className="h-4 w-4" aria-hidden="true" />
            </Button>
            <Button
              size="icon"
              variant="ghost"
              className="h-8 w-8 text-muted-foreground hover:text-destructive"
              onClick={onDelete}
              aria-label={`Delete ${chapter.title}`}
            >
              <Trash2 className="h-4 w-4" aria-hidden="true" />
            </Button>
          </div>
        </div>

      </Card>
    </li>
  )
}

function ChapterStats({ chapter }: { chapter: BookChapterSummary }) {
  if (!chapter.textUpdatedAt) {
    return (
      <span className="text-xs text-muted-foreground">
        {chapter.outlineWords > 0 ? `Outlined · ${chapter.outlineWords.toLocaleString()} words` : 'Not started'}
      </span>
    )
  }
  return (
    <span className="text-xs tabular-nums text-muted-foreground" title={`Last saved ${formatTimestamp(chapter.textUpdatedAt)}`}>
      {chapter.textWords.toLocaleString()} words
    </span>
  )
}
