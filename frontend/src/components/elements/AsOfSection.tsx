import type { ReactNode } from 'react'
import { AsOfPicker } from '@/components/elements/AsOfPicker'
import { useAsOf } from '@/hooks/useAsOf'
import type { AsOfPoint } from '@/lib/periods'

/**
 * An element page's "As of" picker, followed by the sections it filters, which get the day chosen
 * (none for all time). The choice is kept in the page's address.
 */
export function AsOfSection({ seriesIds, children }: { seriesIds: number[]; children: (point?: AsOfPoint) => ReactNode }) {
  const asOf = useAsOf(seriesIds)
  return (
    <>
      <AsOfPicker asOf={asOf} />
      {children(asOf.point)}
    </>
  )
}
