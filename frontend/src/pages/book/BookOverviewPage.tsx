import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import { CalendarRange, ListOrdered, ListTree, MapPin, Package, Pencil, Target, Trash2, Users } from 'lucide-react'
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
import type { BookPage } from '@/lib/api'
import { bookApi, extractApiError } from '@/lib/api'
import { buildCharacterDetailPath } from '@/lib/characterRoutes'
import { CHARACTER_ROLES, EVENT_ROLES, LOCATION_ROLES, OBJECT_ROLES, roleLabel } from '@/lib/chapterRoles'
import { categoryLabel } from '@/lib/objects'
import { useCalendars } from '@/hooks/useCalendars'
import { formatDays } from '@/lib/calendar'
import { bookPath, useBookPage } from '@/pages/book/bookContext'

/** At a glance: what the book is and is for, who carries it, what matters in it, and how far along it is. */
export function BookOverviewPage() {
  const { page, reload } = useBookPage()
  const calendarFor = useCalendars(page.events.map((event) => event.timelineSeriesId))
  const navigate = useNavigate()
  const [editing, setEditing] = useState(false)
  const [deleting, setDeleting] = useState(false)
  const { book } = page

  // Word counts and versions change on other pages; refresh them on arrival.
  useEffect(() => {
    void reload()
  }, [reload])

  const mainCharacters = page.characters.filter((character) => character.role === 'POV' || character.role === 'MAJOR')
  const keyEvents = page.events.filter((event) => event.important)
  const keyLocations = page.locations.filter((location) => location.important)
  const keyObjects = page.objects.filter((object) => object.important)
  const chaptersStarted = page.chapters.filter((chapter) => chapter.textUpdatedAt).length

  const handleDelete = async () => {
    try {
      await bookApi.delete(book.id)
      toast.success('Book deleted')
      navigate(`/series/${page.series.id}`)
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't delete the book"))
    }
  }

  return (
    <div className="grid gap-6 lg:grid-cols-3">
      <div className="space-y-6 lg:col-span-2">
        <Card className="p-5">
          <div className="mb-4 flex items-start justify-between gap-3">
            <h2 className="text-lg font-semibold">About this book</h2>
            <Button size="sm" variant="outline" onClick={() => setEditing(true)}>
              <Pencil className="mr-1 h-3.5 w-3.5" aria-hidden="true" /> Edit
            </Button>
          </div>
          <dl className="space-y-4">
            <div>
              <dt className="text-xs font-medium uppercase tracking-wide text-muted-foreground">Description</dt>
              <dd className="mt-1">
                {book.description?.trim() ? (
                  <MentionText text={book.description} sourceType="BOOK" sourceId={book.id} className="text-sm" />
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
                {book.purpose?.trim() || <EmptyText>What does this book need to do for the series?</EmptyText>}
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
              to={bookPath(book.id, 'outline')}
              emptyText="Not outlined yet"
            />
            <ProgressTile
              icon={<ListOrdered className="h-4 w-4" aria-hidden="true" />}
              title="Chapters"
              summary={{
                wordCount: page.totalWords,
                updatedAt: page.chapters.length > 0 ? book.updatedAt : null,
                versionCount: 0,
              }}
              to={bookPath(book.id, 'chapters')}
              emptyText="No chapters yet"
              footnote={`${page.chapters.length} ${page.chapters.length === 1 ? 'chapter' : 'chapters'} · ${chaptersStarted} with text`}
            />
          </div>
        </Card>

        <div>
          <Button variant="ghost" size="sm" className="text-destructive hover:text-destructive" onClick={() => setDeleting(true)}>
            <Trash2 className="mr-1 h-4 w-4" aria-hidden="true" /> Delete book
          </Button>
        </div>
      </div>

      <div className="space-y-6">
        <HighlightCard
          title="Main characters"
          icon={<Users className="h-4 w-4" aria-hidden="true" />}
          empty="No main characters yet."
          detailsPath={bookPath(book.id, 'details')}
          items={mainCharacters.map((character) => ({
            key: character.id,
            title: <Link to={buildCharacterDetailPath(character.id)} className="hover:underline">{character.name}</Link>,
            meta: roleLabel(CHARACTER_ROLES, character.role),
            notes: character.notes,
          }))}
        />
        <HighlightCard
          title="Key events"
          icon={<CalendarRange className="h-4 w-4" aria-hidden="true" />}
          empty="No key events yet."
          detailsPath={bookPath(book.id, 'details')}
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
          detailsPath={bookPath(book.id, 'details')}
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
          detailsPath={bookPath(book.id, 'details')}
          items={keyObjects.map((object) => ({
            key: object.id,
            title: <Link to={`/objects?object=${object.id}`} className="hover:underline">{object.name}</Link>,
            meta: `${roleLabel(OBJECT_ROLES, object.role)} · ${categoryLabel(object.category)}`,
            notes: object.notes,
          }))}
        />
      </div>

      <Dialog open={editing} onOpenChange={(next) => !next && setEditing(false)}>
        <DialogContent className="sm:max-w-xl">
          <DialogHeader>
            <DialogTitle>Edit book</DialogTitle>
            <DialogDescription>Who's in it and what happens are set on the Details page.</DialogDescription>
          </DialogHeader>
          {/* Remounted on each open so it starts from the saved values. */}
          {editing && <BookOverviewForm page={page} onClose={() => setEditing(false)} onSaved={reload} />}
        </DialogContent>
      </Dialog>

      <AlertDialog open={deleting} onOpenChange={setDeleting}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Delete “{book.title}”?</AlertDialogTitle>
            <AlertDialogDescription>
              This deletes the book with all {page.chapters.length} of its chapters, their outlines and text, and every
              saved version. Later books move up one place. This can't be undone.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction onClick={handleDelete} className="bg-destructive text-destructive-foreground hover:bg-destructive/90">
              Delete book
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}

/** Edit the book's title, position in the series, description and purpose. */
function BookOverviewForm({ page, onClose, onSaved }: { page: BookPage; onClose: () => void; onSaved: () => Promise<void> }) {
  const { book } = page
  const [title, setTitle] = useState(book.title)
  const [orderNumber, setOrderNumber] = useState(String(book.orderNumber))
  const [description, setDescription] = useState(book.description ?? '')
  const [purpose, setPurpose] = useState(book.purpose ?? '')
  const [error, setError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)

  const submit = async (event: React.FormEvent) => {
    event.preventDefault()
    const position = Number(orderNumber)
    if (!title.trim()) {
      setError('Title is required')
      return
    }
    if (!Number.isInteger(position) || position < 1 || position > page.bookCount) {
      setError(`Position must be between 1 and ${page.bookCount}`)
      return
    }
    setSaving(true)
    setError(null)
    try {
      await bookApi.update(book.id, {
        seriesId: book.seriesId,
        title: title.trim(),
        description: description.trim() || undefined,
        purpose: purpose.trim(),
        orderNumber: position,
      })
      await onSaved()
      toast.success('Book updated')
      onClose()
    } catch (err) {
      setError(extractApiError(err, "Couldn't save the book"))
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={submit} className="space-y-4" noValidate>
      <div className="grid gap-4 sm:grid-cols-[1fr_7rem]">
        <div className="space-y-1">
          <Label htmlFor="book-title">Title</Label>
          <Input id="book-title" value={title} onChange={(e) => setTitle(e.target.value)} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="book-position">Position</Label>
          <Input
            id="book-position"
            type="number"
            min={1}
            max={page.bookCount}
            value={orderNumber}
            onChange={(e) => setOrderNumber(e.target.value)}
          />
        </div>
      </div>
      <div className="space-y-1">
        <Label htmlFor="book-description">Description</Label>
        <CharacterMentionInput
          id="book-description"
          value={description}
          onChange={setDescription}
          sourceType="BOOK"
          sourceId={book.id}
          placeholder="What the book is about. Type @ to mention a character."
        />
      </div>
      <div className="space-y-1">
        <Label htmlFor="book-purpose">Purpose</Label>
        <Textarea
          id="book-purpose"
          value={purpose}
          onChange={(e) => setPurpose(e.target.value)}
          placeholder="Why the series needs this book: what changes, what's resolved, what it sets up."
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
