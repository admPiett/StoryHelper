import { useState } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { Clock, Pencil } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Badge } from '@/components/ui/badge'
import { Label } from '@/components/ui/label'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { StoryDayInput } from '@/components/dates/StoryDayInput'
import { useCalendar } from '@/hooks/useCalendars'
import type { ChapterPage } from '@/lib/api'
import { chapterPageApi, extractApiError } from '@/lib/api'
import { formatDays } from '@/lib/calendar'

/** When the chapter happens: its days on the series' timeline, or that it's a prelude. */
export function ChapterTimingCard({ page, onPage }: { page: ChapterPage; onPage: (page: ChapterPage) => void }) {
  const calendar = useCalendar(page.series.id)
  const [editing, setEditing] = useState(false)
  const { chapter } = page

  return (
    <Card className="p-5">
      <div className="mb-3 flex items-start justify-between gap-2">
        <h2 className="flex items-center gap-2 font-semibold">
          <Clock className="h-4 w-4" aria-hidden="true" /> When
          {chapter.prelude && <Badge variant="secondary">Prelude</Badge>}
        </h2>
        <Button size="sm" variant="ghost" className="h-7" onClick={() => setEditing(true)} aria-label="Edit when the chapter happens">
          <Pencil className="h-3.5 w-3.5" aria-hidden="true" />
        </Button>
      </div>
      <p className="text-sm">{formatDays(calendar, chapter.startDay, chapter.endDay)}</p>
      {chapter.dayZero && (
        <p className="mt-1 text-xs text-muted-foreground">
          The story's first chapter that isn't a prelude: every other day is counted from this one.
        </p>
      )}
      {calendar === null && (
        <p className="mt-2 text-xs text-muted-foreground">
          <Link to={`/series/${page.series.id}/calendar`} className="underline-offset-4 hover:underline">
            Set up a calendar
          </Link>{' '}
          to see days as dates.
        </p>
      )}

      <Dialog open={editing} onOpenChange={setEditing}>
        <DialogContent className="sm:max-w-lg">
          <DialogHeader>
            <DialogTitle>When does “{chapter.title}” happen?</DialogTitle>
            <DialogDescription>
              Days are counted from day 0, the first chapter that isn't a prelude. Earlier days are negative.
            </DialogDescription>
          </DialogHeader>
          {editing && <TimingForm page={page} calendar={calendar ?? null} onClose={() => setEditing(false)} onPage={onPage} />}
        </DialogContent>
      </Dialog>
    </Card>
  )
}

function TimingForm({
  page,
  calendar,
  onClose,
  onPage,
}: {
  page: ChapterPage
  calendar: Parameters<typeof StoryDayInput>[0]['calendar']
  onClose: () => void
  onPage: (page: ChapterPage) => void
}) {
  const { chapter } = page
  const [prelude, setPrelude] = useState(chapter.prelude)
  const [startDay, setStartDay] = useState<number | null>(chapter.startDay ?? null)
  const [endDay, setEndDay] = useState<number | null>(chapter.endDay ?? null)
  const [error, setError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)
  // Day 0 is fixed while this is the story's first chapter.
  const startFixed = chapter.dayZero && !prelude

  const submit = async (event: React.FormEvent) => {
    event.preventDefault()
    const start = startFixed ? 0 : startDay
    if (endDay !== null && start === null) return setError('Give a start day before an end day')
    if (start !== null && endDay !== null && endDay < start) return setError("The end can't be before the start")
    setSaving(true)
    setError(null)
    try {
      const { data } = await chapterPageApi.saveTiming(chapter.id, { prelude, startDay: start, endDay })
      onPage(data)
      if (data.chapter.dayZero && !chapter.dayZero) toast.success(`“${chapter.title}” is now day 0; other days moved with it`)
      onClose()
    } catch (err) {
      setError(extractApiError(err, "Couldn't save when the chapter happens"))
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={submit} className="space-y-4" noValidate>
      <div className="flex items-start gap-2">
        <input
          id="chapter-prelude"
          type="checkbox"
          className="mt-0.5 h-4 w-4 accent-primary"
          checked={prelude}
          onChange={(event) => setPrelude(event.target.checked)}
        />
        <div>
          <Label htmlFor="chapter-prelude">Prelude</Label>
          <p className="text-xs text-muted-foreground">
            Set before the story proper, like a prologue years earlier. Day 0 is the first chapter that isn't one.
          </p>
        </div>
      </div>
      {startFixed ? (
        <div className="rounded-md border bg-muted/40 p-3 text-sm">
          <p className="font-medium">Starts on day 0</p>
          <p className="text-xs text-muted-foreground">
            This is the story's first chapter that isn't a prelude, so every other day is counted from it.
            {calendar ? ' Change its date in the calendar.' : ''}
          </p>
        </div>
      ) : (
        <StoryDayInput label="Start" value={startDay} onChange={setStartDay} calendar={calendar} />
      )}
      <StoryDayInput label="End" value={endDay} onChange={setEndDay} calendar={calendar} />
      <p className="text-xs text-muted-foreground">Leave the end empty for a chapter that takes place on one day.</p>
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
