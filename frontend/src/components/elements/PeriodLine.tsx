import { useState } from 'react'
import { AlertTriangle, CalendarClock } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { PeriodEditor } from '@/components/elements/PeriodEditor'
import { useCalendar } from '@/hooks/useCalendars'
import type { Period, PeriodRequest } from '@/lib/api'
import { periodText, periodToRequest } from '@/lib/periods'

interface PeriodLineProps {
  period?: Period | null
  /** The series both related things are in: the timelines the period can be on. */
  sharedSeriesIds: number[]
  /** The two related things, for messages: "Bilbo and Bag End". */
  pairLabel: string
  /** What the period is of, for the button's label: "Set when Bag End is linked". */
  subject: string
  /** Saves the period; throws to keep the editor open, after showing the error. */
  onSave: (period: PeriodRequest | undefined) => Promise<void>
}

/**
 * When a relationship is true, as a sentence with the days it falls on, a warning when it ends before
 * it starts, and a button that opens the period editor.
 */
export function PeriodLine({ period, sharedSeriesIds, pairLabel, subject, onSave }: PeriodLineProps) {
  const [editing, setEditing] = useState(false)
  const calendar = useCalendar(period?.timelineSeriesId)

  return (
    <>
      <div className="flex flex-wrap items-center gap-2 text-sm">
        <CalendarClock className="h-4 w-4 text-muted-foreground" aria-hidden="true" />
        <span className={period ? undefined : 'text-muted-foreground'}>{periodText(period, calendar)}</span>
        {period?.endsBeforeStart && (
          <span className="flex items-center gap-1 text-destructive">
            <AlertTriangle className="h-4 w-4" aria-hidden="true" /> Ends before it starts
          </span>
        )}
        {!editing && (
          <Button
            variant="link"
            size="sm"
            className="h-auto p-0"
            onClick={() => setEditing(true)}
            aria-label={`${period ? 'Change' : 'Set'} when ${subject}`}
          >
            {period ? 'Change when' : 'Set when'}
          </Button>
        )}
      </div>

      {editing && (
        <PeriodEditor
          pairLabel={pairLabel}
          sharedSeriesIds={sharedSeriesIds}
          initial={periodToRequest(period)}
          onCancel={() => setEditing(false)}
          onSave={async (next) => {
            try {
              await onSave(next)
              setEditing(false)
            } catch {
              // The error is shown; the editor stays open to fix it.
            }
          }}
        />
      )}
    </>
  )
}
