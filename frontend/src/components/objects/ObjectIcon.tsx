import { Package, PawPrint } from 'lucide-react'
import type { StoryObjectCategory } from '@/lib/api'

/** Animals get a paw print; every other object a package. */
export function ObjectIcon({ category, className }: { category?: StoryObjectCategory; className?: string }) {
  const Icon = category === 'ANIMAL' ? PawPrint : Package
  return <Icon className={className} aria-hidden="true" />
}
