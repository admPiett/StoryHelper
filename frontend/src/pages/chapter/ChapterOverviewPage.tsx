import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import { CalendarRange, Eye, ListTree, MapPin, Package, PenLine, Pencil, Target, Trash2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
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
import { CharacterMentionInput } from '@/components/CharacterMentionInput'
import { MentionText } from '@/components/MentionText'
import { EmptyText, HighlightCard, ProgressTile } from '@/components/chapter/OverviewCards'
import { ChapterTimingCard } from '@/components/dates/ChapterTimingCard'
import { useCalendars } from '@/hooks/useCalendars'
import { formatDays } from '@/lib/calendar'
import type { ChapterPage } from '@/lib/api'
import { chapterApi, extractApiError } from '@/lib/api'
import { buildCharacterDetailPath } from '@/lib/characterRoutes'
import { EVENT_ROLES, LOCATION_ROLES, OBJECT_ROLES, roleLabel } from '@/lib/chapterRoles'
import { categoryLabel } from '@/lib/objects'
import { chapterPath, useChapterPage } from '@/pages/chapter/chapterContext'

/** At a glance: what the chapter is and is for, whose eyes it's seen through, and what matters in it. */
export function ChapterOverviewPage() {
  const { page, setPage, reload } = useChapterPage()
  const calendarFor = useCalendars(page.events.map((event) => event.timelineSeriesId))
  const navigate = useNavigate()
  const [editing, setEditing] = useState(false)
  const [deleting, setDeleting] = useState(false)
  const { chapter } = page

  // Word counts and versions change on the Outline and Write tabs; refresh them on arrival.
  useEffect(() => {
    void reload()
  }, [reload])

  const povCharacters = page.characters.filter((character) => character.role === 'POV')
  const keyEvents = page.events.filter((event) => event.important)
  const keyLocations = page.locations.filter((location) => location.important)
  const keyObjects = page.objects.filter((object) => object.important)

  const handleDelete = async () => {
    try {
      await chapterApi.delete(chapter.id)
      toast.success('Chapter deleted')
      navigate(`/book/${page.book.id}/chapters`)
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't delete the chapter"))
    }
  }

  return (
    <div className="grid gap-6 lg:grid-cols-3">
      <div className="space-y-6 lg:col-span-2">
        <Card className="p-5">
          <div className="mb-4 flex items-start justify-between gap-3">
            <h2 className="text-lg font-semibold">About this chapter</h2>
            <Button size="sm" variant="outline" onClick={() => setEditing(true)}>
              <Pencil className="mr-1 h-3.5 w-3.5" aria-hidden="true" /> Edit
            </Button>
          </div>
          <dl className="space-y-4">
            <div>
              <dt className="text-xs font-medium uppercase tracking-wide text-muted-foreground">Description</dt>
              <dd className="mt-1">
                {chapter.description?.trim() ? (
                  <MentionText text={chapter.description} sourceType="CHAPTER" sourceId={chapter.id} className="text-sm" />
                ) : (
                  <EmptyText>No description yet.</EmptyText>
                )}
              </dd>
            </div>
            <div>
              <dt className="flex items-center gap-1 text-xs font-medium uppercase tracking-wide text-muted-foreground">
                <Target className="h-3.5 w-3.5" aria-hidden="true" /> Purpose
              </dt>
              <dd className="mt-1 whitespace-pre-wrap text-sm">
                {chapter.purpose?.trim() || <EmptyText>What does this chapter need to do for the story?</EmptyText>}
              </dd>
            </div>
          </dl>
        </Card>

        <Card className="p-5">
          <h2 className="mb-4 text-lg font-semibold">Progress</h2>
          <div className="grid gap-4 sm:grid-cols-2">
            <ProgressTile
              icon={<ListTree className="h-4 w-4" aria-hidden="true" />}
              title="Outline"
              summary={page.outline}
              to={chapterPath(chapter.id, 'outline')}
              emptyText="Not outlined yet"
            />
            <ProgressTile
              icon={<PenLine className="h-4 w-4" aria-hidden="true" />}
              title="Text"
              summary={page.text}
              to={chapterPath(chapter.id, 'write')}
              emptyText="Not started"
            />
          </div>
        </Card>

        <div>
          <Button variant="ghost" size="sm" className="text-destructive hover:text-destructive" onClick={() => setDeleting(true)}>
            <Trash2 className="mr-1 h-4 w-4" aria-hidden="true" /> Delete chapter
          </Button>
        </div>
      </div>

      <div className="space-y-6">
        <ChapterTimingCard page={page} onPage={setPage} />
        <HighlightCard
          title="Point of view"
          icon={<Eye className="h-4 w-4" aria-hidden="true" />}
          empty="No POV character yet."
          detailsPath={chapterPath(chapter.id, 'details')}
          items={povCharacters.map((character) => ({
            key: character.id,
            title: <Link to={buildCharacterDetailPath(character.id)} className="hover:underline">{character.name}</Link>,
            notes: character.notes,
          }))}
        />
        <HighlightCard
          title="Key events"
          icon={<CalendarRange className="h-4 w-4" aria-hidden="true" />}
          empty="No key events yet."
          detailsPath={chapterPath(chapter.id, 'details')}
          items={keyEvents.map((event) => ({
            key: event.id,
            title: <Link to={`/events?event=${event.id}`} className="hover:underline">{event.name}</Link>,
            meta: `${roleLabel(EVENT_ROLES, event.role)} · ${formatDays(calendarFor(event.timelineSeriesId), event.startDay, event.endDay)}`,
            notes: event.notes,
          }))}
        />
        <HighlightCard
          title="Key locations"
          icon={<MapPin className="h-4 w-4" aria-hidden="true" />}
          empty="No key locations yet."
          detailsPath={chapterPath(chapter.id, 'details')}
          items={keyLocations.map((location) => ({
            key: location.id,
            title: location.name,
            meta: `${roleLabel(LOCATION_ROLES, location.role)} · ${location.type}`,
            notes: location.notes,
          }))}
        />
        <HighlightCard
          title="Key objects"
          icon={<Package className="h-4 w-4" aria-hidden="true" />}
          empty="No key objects yet."
          detailsPath={chapterPath(chapter.id, 'details')}
          items={keyObjects.map((object) => ({
            key: object.id,
            title: <Link to={`/objects?object=${object.id}`} className="hover:underline">{object.name}</Link>,
            meta: `${roleLabel(OBJECT_ROLES, object.role)} · ${categoryLabel(object.category)}`,
            notes: object.notes,
          }))}
        />
      </div>

      <ChapterOverviewDialog open={editing} page={page} onClose={() => setEditing(false)} onSaved={reload} />

      <AlertDialog open={deleting} onOpenChange={setDeleting}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Delete “{chapter.title}”?</AlertDialogTitle>
            <AlertDialogDescription>
              This deletes the chapter with its outline, text and every saved version. Later chapters move up one place.
              This can't be undone.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction onClick={handleDelete} className="bg-destructive text-destructive-foreground hover:bg-destructive/90">
              Delete chapter
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}

/** Edit the chapter's title, position in the book, description and purpose. */
function ChapterOverviewDialog({
  open,
  page,
  onClose,
  onSaved,
}: {
  open: boolean
  page: ChapterPage
  onClose: () => void
  onSaved: () => Promise<void>
}) {
  return (
    <Dialog open={open} onOpenChange={(next) => !next && onClose()}>
      <DialogContent className="sm:max-w-xl">
        <DialogHeader>
          <DialogTitle>Edit chapter</DialogTitle>
          <DialogDescription>Who's in it and what happens are set on the Details page.</DialogDescription>
        </DialogHeader>
        {/* Remounted on each open so it starts from the saved values. */}
        {open && <ChapterOverviewForm page={page} onClose={onClose} onSaved={onSaved} />}
      </DialogContent>
    </Dialog>
  )
}

function ChapterOverviewForm({ page, onClose, onSaved }: { page: ChapterPage; onClose: () => void; onSaved: () => Promise<void> }) {
  const { chapter } = page
  const [title, setTitle] = useState(chapter.title)
  const [orderNumber, setOrderNumber] = useState(String(chapter.orderNumber))
  const [description, setDescription] = useState(chapter.description ?? '')
  const [purpose, setPurpose] = useState(chapter.purpose ?? '')
  const [error, setError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)

  const submit = async (event: React.FormEvent) => {
    event.preventDefault()
    const position = Number(orderNumber)
    if (!title.trim()) {
      setError('Title is required')
      return
    }
    if (!Number.isInteger(position) || position < 1 || position > page.chapterCount) {
      setError(`Position must be between 1 and ${page.chapterCount}`)
      return
    }
    setSaving(true)
    setError(null)
    try {
      await chapterApi.update(chapter.id, {
        bookId: chapter.bookId,
        title: title.trim(),
        description: description.trim() || undefined,
        purpose: purpose.trim(),
        orderNumber: position,
      })
      await onSaved()
      toast.success('Chapter updated')
      onClose()
    } catch (err) {
      setError(extractApiError(err, "Couldn't save the chapter"))
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={submit} className="space-y-4" noValidate>
      <div className="grid gap-4 sm:grid-cols-[1fr_7rem]">
        <div className="space-y-1">
          <Label htmlFor="chapter-title">Title</Label>
          <Input id="chapter-title" value={title} onChange={(e) => setTitle(e.target.value)} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="chapter-position">Position</Label>
          <Input
            id="chapter-position"
            type="number"
            min={1}
            max={page.chapterCount}
            value={orderNumber}
            onChange={(e) => setOrderNumber(e.target.value)}
          />
        </div>
      </div>
      <div className="space-y-1">
        <Label htmlFor="chapter-description">Description</Label>
        <CharacterMentionInput
          id="chapter-description"
          value={description}
          onChange={setDescription}
          sourceType="CHAPTER"
          sourceId={chapter.id}
          placeholder="What happens, in a sentence or two. Type @ to mention a character."
        />
      </div>
      <div className="space-y-1">
        <Label htmlFor="chapter-purpose">Purpose</Label>
        <Textarea
          id="chapter-purpose"
          value={purpose}
          onChange={(e) => setPurpose(e.target.value)}
          placeholder="Why the story needs this chapter: what changes, what's revealed, what it sets up."
          className="min-h-[100px]"
        />
      </div>
      {error && (
        <p role="alert" className="text-sm text-destructive">
          {error}
        </p>
      )}
      <DialogFooter>
        <Button type="button" variant="outline" onClick={onClose} disabled={saving}>
          Cancel
        </Button>
        <Button type="submit" disabled={saving}>
          {saving ? 'Saving…' : 'Save'}
        </Button>
      </DialogFooter>
    </form>
  )
}
