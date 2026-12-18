import { useCallback, useEffect, useId, useState } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { AlertTriangle, CalendarClock, Plus, X } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import { Select, SelectContent, SelectGroup, SelectItem, SelectLabel, SelectTrigger, SelectValue } from '@/components/ui/select'
import { PeriodEditor } from '@/components/elements/PeriodEditor'
import { useCalendar } from '@/hooks/useCalendars'
import type { ElementKind, ElementSummary, LinkedElement, LinkRequest, NewLinkRequest } from '@/lib/api'
import { elementApi, extractApiError, linkApi } from '@/lib/api'
import { KINDS, typeLabel } from '@/lib/kinds'
import type { LinkSide } from '@/lib/links'
import { linkSides } from '@/lib/links'
import { periodText, periodToRequest } from '@/lib/periods'

/** The element whose links are shown. */
export interface LinkedFrom {
  id: number
  kind: ElementKind
  name: string
  /** The series it's in, to list those series' elements first when adding links. */
  seriesIds: number[]
}

/**
 * An element's links to other kinds: a section for each kind it can be linked to, with how each one
 * is linked, when, notes, and adding more. A link made here shows on the other element's page too.
 * Two elements can be linked more than once, for different periods: each link is its own row.
 */
export function ElementLinks({ element }: { element: LinkedFrom }) {
  const [links, setLinks] = useState<LinkedElement[] | null>(null)

  useEffect(() => {
    let cancelled = false
    linkApi
      .getAll(element.id)
      .then(({ data }) => !cancelled && setLinks(data))
      .catch((err) => {
        if (cancelled) return
        setLinks([])
        toast.error(extractApiError(err, `Couldn't load the links of ${element.name}`))
      })
    return () => {
      cancelled = true
    }
  }, [element.id, element.name])

  const create = useCallback(
    async (request: NewLinkRequest) => {
      const { data } = await linkApi.create(element.id, request)
      setLinks(data)
    },
    [element.id],
  )

  const update = useCallback(
    async (linkId: number, request: LinkRequest) => {
      const { data } = await linkApi.update(element.id, linkId, request)
      setLinks(data)
    },
    [element.id],
  )

  const remove = useCallback(
    async (linkId: number) => {
      const { data } = await linkApi.remove(element.id, linkId)
      setLinks(data)
    },
    [element.id],
  )

  return (
    <div className="space-y-4">
      {linkSides(element.kind).map((side) => (
        <LinksToKind
          key={side.other}
          element={element}
          side={side}
          links={links === null ? null : links.filter((link) => link.kind === side.other)}
          onCreate={create}
          onUpdate={update}
          onRemove={remove}
        />
      ))}
    </div>
  )
}

interface Candidate {
  summary: ElementSummary
  inSeries: boolean
}

function LinksToKind({
  element,
  side,
  links,
  onCreate,
  onUpdate,
  onRemove,
}: {
  element: LinkedFrom
  side: LinkSide
  links: LinkedElement[] | null
  onCreate: (request: NewLinkRequest) => Promise<void>
  onUpdate: (linkId: number, request: LinkRequest) => Promise<void>
  onRemove: (linkId: number) => Promise<void>
}) {
  const other = KINDS[side.other]
  const own = KINDS[element.kind]
  // Two kinds that are each in exactly one series can only be linked within it.
  const sameSeriesOnly = own.singleSeries && other.singleSeries
  const seriesKey = element.seriesIds.join(',')
  const headingId = useId()
  const [candidates, setCandidates] = useState<Candidate[] | null>(null)
  const [selected, setSelected] = useState('')
  const [role, setRole] = useState(side.defaultRole)
  const [adding, setAdding] = useState(false)

  useEffect(() => {
    let cancelled = false
    const seriesIds = seriesKey ? seriesKey.split(',').map(Number) : []
    elementApi
      .listAll({ kind: side.other, seriesId: sameSeriesOnly ? seriesIds[0] : undefined })
      .then((list) => {
        if (cancelled) return
        setCandidates(
          list
            .filter((candidate) => candidate.id !== element.id)
            .map((candidate) => ({ summary: candidate, inSeries: candidate.seriesIds.some((id) => seriesIds.includes(id)) })),
        )
      })
      .catch(() => !cancelled && setCandidates([]))
    return () => {
      cancelled = true
    }
  }, [element.id, side.other, sameSeriesOnly, seriesKey])

  const add = async () => {
    if (!selected) return
    setAdding(true)
    try {
      await onCreate({ otherId: Number(selected), role })
      setSelected('')
      setRole(side.defaultRole)
    } catch (err) {
      toast.error(extractApiError(err, `Couldn't link the ${other.noun}`))
    } finally {
      setAdding(false)
    }
  }

  const remove = async (link: LinkedElement) => {
    try {
      await onRemove(link.linkId)
      toast(`Unlinked ${link.name} from ${element.name}`, {
        action: {
          label: 'Undo',
          onClick: () => {
            onCreate({ otherId: link.id, role: link.role, notes: link.notes ?? undefined, period: periodToRequest(link.period) }).catch(
              (err) => toast.error(extractApiError(err, `Couldn't link ${link.name} again`)),
            )
          },
        },
      })
    } catch (err) {
      toast.error(extractApiError(err, `Couldn't unlink ${link.name}`))
    }
  }

  const groups: [string, Candidate[]][] = [
    ['In this series', (candidates ?? []).filter((candidate) => candidate.inSeries)],
    ['Elsewhere', (candidates ?? []).filter((candidate) => !candidate.inSeries)],
  ]
  const Icon = other.icon

  return (
    <Card className="p-5" aria-labelledby={headingId} role="region">
      <div className="mb-4">
        <h3 id={headingId} className="flex items-center gap-2 text-lg font-semibold">
          <Icon className="h-4 w-4" aria-hidden="true" /> {other.plural}
        </h3>
        <p className="text-sm text-muted-foreground">{side.description}</p>
      </div>

      {links === null ? (
        <p className="mb-4 text-sm text-muted-foreground">Loading…</p>
      ) : links.length === 0 ? (
        <p className="mb-4 text-sm italic text-muted-foreground">No {other.noun}s linked yet.</p>
      ) : (
        <ul className="mb-4 divide-y rounded-md border">
          {links.map((link) => (
            <LinkRow
              key={link.linkId}
              element={element}
              link={link}
              side={side}
              onUpdate={(request) => onUpdate(link.linkId, request)}
              onRemove={() => remove(link)}
            />
          ))}
        </ul>
      )}

      <div className="flex flex-col gap-2 sm:flex-row">
        <Select value={selected} onValueChange={setSelected} disabled={candidates === null || candidates.length === 0}>
          <SelectTrigger className="sm:flex-1" aria-label={`${other.label} to add`}>
            <SelectValue
              placeholder={candidates === null ? 'Loading…' : candidates.length === 0 ? `No ${other.noun}s to link` : `Choose a ${other.noun}…`}
            />
          </SelectTrigger>
          <SelectContent>
            {groups.map(([label, group]) =>
              group.length === 0 ? null : (
                <SelectGroup key={label}>
                  <SelectLabel>{label}</SelectLabel>
                  {group.map(({ summary }) => (
                    <SelectItem key={summary.id} value={String(summary.id)}>
                      {summary.name}
                      {summary.type && <span className="text-muted-foreground"> · {typeLabel(summary.kind, summary.type)}</span>}
                    </SelectItem>
                  ))}
                </SelectGroup>
              ),
            )}
          </SelectContent>
        </Select>
        <Select value={role} onValueChange={setRole}>
          <SelectTrigger className="sm:w-44" aria-label={`Role of the ${other.noun} to add`}>
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            {side.roles.map((option) => (
              <SelectItem key={option.value} value={option.value}>
                {option.label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        <Button onClick={add} disabled={!selected || adding}>
          <Plus className="mr-1 h-4 w-4" aria-hidden="true" /> Add
        </Button>
      </div>
    </Card>
  )
}

function LinkRow({
  element,
  link,
  side,
  onUpdate,
  onRemove,
}: {
  element: LinkedFrom
  link: LinkedElement
  side: LinkSide
  onUpdate: (request: LinkRequest) => Promise<void>
  onRemove: () => void
}) {
  const other = KINDS[side.other]
  const [notes, setNotes] = useState(link.notes ?? '')
  const [editingPeriod, setEditingPeriod] = useState(false)
  const notesId = useId()
  const calendar = useCalendar(link.period?.timelineSeriesId)
  const meta = typeLabel(link.kind, link.type)

  // Saving the role or notes sends the period back, so it's kept. Errors are shown, then passed on.
  const save = async (changes: LinkRequest) => {
    try {
      await onUpdate({ role: link.role, notes: notes.trim() || undefined, period: periodToRequest(link.period), ...changes })
    } catch (err) {
      toast.error(extractApiError(err, `Couldn't save the link to ${link.name}`))
      throw err
    }
  }

  return (
    <li className="space-y-2 p-3">
      <div className="flex flex-wrap items-center gap-x-3 gap-y-2">
        <div className="min-w-0 flex-1">
          <p className="truncate font-medium">
            <Link to={other.path(link.id)} className="hover:underline">
              {link.name}
            </Link>
          </p>
          {meta && <p className="truncate text-xs text-muted-foreground">{meta}</p>}
        </div>
        <Select value={link.role} onValueChange={(value) => void save({ role: value }).catch(() => undefined)}>
          <SelectTrigger className="h-8 w-40" aria-label={`Role of ${link.name}`}>
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            {side.roles.map((option) => (
              <SelectItem key={option.value} value={option.value}>
                {option.label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        <Button variant="ghost" size="icon" className="h-8 w-8" onClick={onRemove} aria-label={`Remove ${link.name}`}>
          <X className="h-4 w-4" aria-hidden="true" />
        </Button>
      </div>

      <div className="flex flex-wrap items-center gap-2 text-sm">
        <CalendarClock className="h-4 w-4 text-muted-foreground" aria-hidden="true" />
        <span className={link.period ? undefined : 'text-muted-foreground'}>{periodText(link.period, calendar)}</span>
        {link.period?.endsBeforeStart && (
          <span className="flex items-center gap-1 text-destructive">
            <AlertTriangle className="h-4 w-4" aria-hidden="true" /> Ends before it starts
          </span>
        )}
        {!editingPeriod && (
          <Button
            variant="link"
            size="sm"
            className="h-auto p-0"
            onClick={() => setEditingPeriod(true)}
            aria-label={`${link.period ? 'Change' : 'Set'} when ${link.name} is linked`}
          >
            {link.period ? 'Change when' : 'Set when'}
          </Button>
        )}
      </div>

      {editingPeriod && (
        <PeriodEditor
          pairLabel={`${element.name} and ${link.name}`}
          sharedSeriesIds={link.sharedSeriesIds}
          initial={periodToRequest(link.period)}
          onCancel={() => setEditingPeriod(false)}
          onSave={async (period) => {
            try {
              await save({ period })
              setEditingPeriod(false)
            } catch {
              // The error is shown; the editor stays open to fix it.
            }
          }}
        />
      )}

      <div>
        <Label htmlFor={notesId} className="sr-only">
          Notes on {link.name}
        </Label>
        <Textarea
          id={notesId}
          value={notes}
          onChange={(event) => setNotes(event.target.value)}
          onBlur={() => {
            if ((notes.trim() || null) !== (link.notes?.trim() || null)) {
              void save({ notes: notes.trim() || undefined }).catch(() => undefined)
            }
          }}
          placeholder={`How ${link.name} and ${element.name} are linked…`}
          className="min-h-[60px] text-sm"
        />
      </div>
    </li>
  )
}
