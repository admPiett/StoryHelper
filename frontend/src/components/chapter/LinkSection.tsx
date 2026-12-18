import { useEffect, useId, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { Plus, X } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import {
  Select,
  SelectContent,
  SelectGroup,
  SelectItem,
  SelectLabel,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import type { ChapterLinkRequest } from '@/lib/api'
import { extractApiError } from '@/lib/api'
import type { RoleOption } from '@/lib/kinds'

export interface LinkedRecord {
  id: number
  name: string
  meta?: string
  href?: string
  role: string
  important?: boolean
  notes?: string | null
}

export interface LinkCandidate {
  id: number
  name: string
  meta?: string
  /** Shown first, under "In this series". */
  inSeries: boolean
}

interface LinkSectionProps {
  /** What the links belong to, for labels: "chapter" or "book". */
  parentNoun: string
  title: string
  description: string
  icon: React.ReactNode
  /** Singular noun for labels, e.g. "character". */
  noun: string
  roles: RoleOption<string>[]
  defaultRole: string
  /** Whether links can be marked key, which puts them on the overview (every kind but characters). */
  showImportant: boolean
  items: LinkedRecord[]
  loadCandidates: () => Promise<LinkCandidate[]>
  /** Change this to load the candidates again, e.g. after creating one. */
  candidatesVersion?: number
  onSave: (targetId: number, request: ChapterLinkRequest) => Promise<void>
  onRemove: (targetId: number) => Promise<void>
  /** Extra buttons beside the heading. */
  actions?: React.ReactNode
  /** Heading level, for sections inside a page's own heading. */
  headingLevel?: 'h2' | 'h3'
  /** What the notes are for, e.g. "How Frodo features in this chapter…". */
  notesPlaceholder?: (name: string) => string
  /** The notes' label for screen readers, e.g. "Notes on Frodo in this chapter". */
  notesLabel?: (name: string) => string
  /** The message after removing one, e.g. "Removed Frodo from this chapter". */
  removedMessage?: (name: string) => string
}

/** One section of a Details page: what's linked, how it features in the chapter or book, and adding more. */
export function LinkSection({
  parentNoun,
  title,
  description,
  icon,
  noun,
  roles,
  defaultRole,
  showImportant,
  items,
  loadCandidates,
  candidatesVersion = 0,
  onSave,
  onRemove,
  actions,
  headingLevel: Heading = 'h2',
  notesPlaceholder = (name) => `How ${name} features in this ${parentNoun}…`,
  notesLabel = (name) => `Notes on ${name} in this ${parentNoun}`,
  removedMessage = (name) => `Removed ${name} from this ${parentNoun}`,
}: LinkSectionProps) {
  const [candidates, setCandidates] = useState<LinkCandidate[] | null>(null)
  const [selected, setSelected] = useState('')
  const [role, setRole] = useState(defaultRole)
  const [adding, setAdding] = useState(false)
  const headingId = useId()

  useEffect(() => {
    let cancelled = false
    loadCandidates()
      .then((list) => !cancelled && setCandidates(list))
      .catch(() => !cancelled && setCandidates([]))
    return () => {
      cancelled = true
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps -- load once per section, and again on request
  }, [candidatesVersion])

  const available = useMemo(() => {
    const linked = new Set(items.map((item) => item.id))
    const list = (candidates ?? []).filter((candidate) => !linked.has(candidate.id))
    return {
      inSeries: list.filter((candidate) => candidate.inSeries),
      other: list.filter((candidate) => !candidate.inSeries),
    }
  }, [candidates, items])
  const availableCount = available.inSeries.length + available.other.length

  const save = onSave

  const add = async () => {
    if (!selected) return
    setAdding(true)
    try {
      await save(Number(selected), { role })
      setSelected('')
      setRole(defaultRole)
    } catch (err) {
      toast.error(extractApiError(err, `Couldn't add the ${noun}`))
    } finally {
      setAdding(false)
    }
  }

  const remove = async (item: LinkedRecord) => {
    try {
      await onRemove(item.id)
      toast(removedMessage(item.name), {
        action: {
          label: 'Undo',
          onClick: () => {
            save(item.id, { role: item.role, important: item.important, notes: item.notes ?? undefined }).catch((err) =>
              toast.error(extractApiError(err, `Couldn't put ${item.name} back`)),
            )
          },
        },
      })
    } catch (err) {
      toast.error(extractApiError(err, `Couldn't remove the ${noun}`))
    }
  }

  return (
    <Card className="p-5" aria-labelledby={headingId} role="region">
      <div className="mb-4 flex flex-wrap items-start justify-between gap-3">
        <div>
          <Heading id={headingId} className="flex items-center gap-2 text-lg font-semibold">
            {icon} {title}
          </Heading>
          <p className="text-sm text-muted-foreground">{description}</p>
        </div>
        {actions}
      </div>

      {items.length === 0 ? (
        <p className="mb-4 text-sm italic text-muted-foreground">No {noun}s linked yet.</p>
      ) : (
        <ul className="mb-4 divide-y rounded-md border">
          {items.map((item) => (
            <LinkedRow
              key={item.id}
              parentNoun={parentNoun}
              item={item}
              roles={roles}
              showImportant={showImportant}
              notesPlaceholder={notesPlaceholder(item.name)}
              notesLabel={notesLabel(item.name)}
              onSave={(request) =>
                save(item.id, request).catch((err) => {
                  toast.error(extractApiError(err, `Couldn't save the ${noun}`))
                })
              }
              onRemove={() => remove(item)}
            />
          ))}
        </ul>
      )}

      <div className="flex flex-col gap-2 sm:flex-row">
        <Select value={selected} onValueChange={setSelected} disabled={candidates === null || availableCount === 0}>
          <SelectTrigger className="sm:flex-1" aria-label={`${noun[0].toUpperCase()}${noun.slice(1)} to add`}>
            <SelectValue
              placeholder={
                candidates === null ? 'Loading…' : availableCount === 0 ? `No more ${noun}s to add` : `Choose a ${noun}…`
              }
            />
          </SelectTrigger>
          <SelectContent>
            {available.inSeries.length > 0 && (
              <SelectGroup>
                <SelectLabel>In this series</SelectLabel>
                {available.inSeries.map((candidate) => (
                  <SelectItem key={candidate.id} value={String(candidate.id)}>
                    {candidate.name}
                    {candidate.meta && <span className="text-muted-foreground"> · {candidate.meta}</span>}
                  </SelectItem>
                ))}
              </SelectGroup>
            )}
            {available.other.length > 0 && (
              <SelectGroup>
                <SelectLabel>Elsewhere</SelectLabel>
                {available.other.map((candidate) => (
                  <SelectItem key={candidate.id} value={String(candidate.id)}>
                    {candidate.name}
                    {candidate.meta && <span className="text-muted-foreground"> · {candidate.meta}</span>}
                  </SelectItem>
                ))}
              </SelectGroup>
            )}
          </SelectContent>
        </Select>
        <Select value={role} onValueChange={setRole}>
          <SelectTrigger className="sm:w-44" aria-label={`Role of the ${noun} to add`}>
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            {roles.map((option) => (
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

function LinkedRow({
  parentNoun,
  item,
  roles,
  showImportant,
  notesPlaceholder,
  notesLabel,
  onSave,
  onRemove,
}: {
  parentNoun: string
  item: LinkedRecord
  roles: RoleOption<string>[]
  showImportant: boolean
  notesPlaceholder: string
  notesLabel: string
  onSave: (request: ChapterLinkRequest) => Promise<void>
  onRemove: () => void
}) {
  const [notes, setNotes] = useState(item.notes ?? '')
  const notesId = useId()
  const current = (changes: ChapterLinkRequest): ChapterLinkRequest => ({
    role: item.role,
    important: item.important,
    notes: notes.trim() || undefined,
    ...changes,
  })

  return (
    <li className="space-y-2 p-3">
      <div className="flex flex-wrap items-center gap-x-3 gap-y-2">
        <div className="min-w-0 flex-1">
          <p className="truncate font-medium">
            {item.href ? (
              <Link to={item.href} className="hover:underline">
                {item.name}
              </Link>
            ) : (
              item.name
            )}
          </p>
          {item.meta && <p className="truncate text-xs text-muted-foreground">{item.meta}</p>}
        </div>
        <Select value={item.role} onValueChange={(value) => onSave(current({ role: value }))}>
          <SelectTrigger className="h-8 w-40" aria-label={`Role of ${item.name}`}>
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            {roles.map((option) => (
              <SelectItem key={option.value} value={option.value}>
                {option.label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        {showImportant && (
          <label className="flex cursor-pointer items-center gap-1.5 text-sm" title={`Key items are shown on the ${parentNoun} overview`}>
            <input
              type="checkbox"
              className="h-4 w-4 accent-primary"
              checked={!!item.important}
              onChange={(event) => onSave(current({ important: event.target.checked }))}
            />
            Key
          </label>
        )}
        <Button variant="ghost" size="icon" className="h-8 w-8" onClick={onRemove} aria-label={`Remove ${item.name}`}>
          <X className="h-4 w-4" aria-hidden="true" />
        </Button>
      </div>
      <div>
        <Label htmlFor={notesId} className="sr-only">
          {notesLabel}
        </Label>
        <Textarea
          id={notesId}
          value={notes}
          onChange={(event) => setNotes(event.target.value)}
          onBlur={() => {
            if ((notes.trim() || null) !== (item.notes?.trim() || null)) {
              void onSave(current({}))
            }
          }}
          placeholder={notesPlaceholder}
          className="min-h-[60px] text-sm"
        />
      </div>
    </li>
  )
}
