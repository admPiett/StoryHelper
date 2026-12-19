import { useCallback, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { Landmark, Plus, Search } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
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
import { OrganizationCard } from '@/components/organizations/OrganizationCard'
import { OrganizationDetailView } from '@/components/organizations/OrganizationDetailView'
import { OrganizationForm, type OrganizationDefaults } from '@/components/organizations/OrganizationForm'
import {
  bookApi,
  chapterApi,
  extractApiError,
  organizationApi,
  seriesApi,
  type Organization,
  type OrganizationDetail,
  type OrganizationListParams,
  type OrganizationRequest,
  type OrganizationType,
} from '@/lib/api'
import { ORGANIZATION_TYPES } from '@/lib/organizations'

const PAGE_SIZE = 100
const ALL_TYPES = 'all'

interface Scope {
  params: Pick<OrganizationListParams, 'seriesId' | 'bookId' | 'chapterId'>
  key: string
}

/** The list scope comes from the URL, e.g. /organizations?bookId=3 from a book page. */
function readScope(searchParams: URLSearchParams): Scope {
  const read = (name: string) => {
    const value = Number(searchParams.get(name))
    return Number.isInteger(value) && value > 0 ? value : undefined
  }
  const params = {
    seriesId: read('seriesId'),
    bookId: read('bookId'),
    chapterId: read('chapterId'),
  }
  return { params, key: JSON.stringify(params) }
}

/**
 * A readable name for the scope, and what a new organization starts with, so one created from a
 * book's list is already in that book and its series.
 */
async function describeScope(params: Scope['params']): Promise<{ label: string; defaults: OrganizationDefaults }> {
  if (params.chapterId) {
    const { data: chapter } = await chapterApi.getById(params.chapterId)
    const { data: book } = await bookApi.getById(chapter.bookId)
    return {
      label: `Chapter: ${chapter.title}`,
      defaults: { seriesIds: [book.seriesId], bookIds: [book.id], chapterIds: [chapter.id] },
    }
  }
  if (params.bookId) {
    const { data: book } = await bookApi.getById(params.bookId)
    return { label: `Book: ${book.title}`, defaults: { seriesIds: [book.seriesId], bookIds: [book.id] } }
  }
  if (params.seriesId) {
    const { data: series } = await seriesApi.getById(params.seriesId)
    return { label: `Series: ${series.title}`, defaults: { seriesIds: [series.seriesId] } }
  }
  return { label: 'All organizations', defaults: {} }
}

export function OrganizationPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const scope = readScope(searchParams)
  const selectedParam = Number(searchParams.get('organization')) || undefined

  const [scopeInfo, setScopeInfo] = useState<{ key: string; label: string; defaults: OrganizationDefaults }>()
  const [organizations, setOrganizations] = useState<Organization[]>([])
  const [seriesTitles, setSeriesTitles] = useState<Map<number, string>>(new Map())
  const [hasMore, setHasMore] = useState(false)
  const [isLoading, setIsLoading] = useState(true)
  const [search, setSearch] = useState('')
  const [debouncedSearch, setDebouncedSearch] = useState('')
  const [typeFilter, setTypeFilter] = useState<string>(ALL_TYPES)
  const [detail, setDetail] = useState<OrganizationDetail>()
  const [showForm, setShowForm] = useState(false)
  const [editing, setEditing] = useState<OrganizationDetail>()
  const [deleting, setDeleting] = useState<Organization>()
  const [isSaving, setIsSaving] = useState(false)

  // Without an explicit choice, show the first organization in the list.
  const selectedId = selectedParam ?? organizations[0]?.id
  const shownDetail = detail?.id === selectedId ? detail : undefined

  useEffect(() => {
    let cancelled = false
    seriesApi
      .getAll()
      .then(({ data }) => {
        if (!cancelled) setSeriesTitles(new Map(data.map((series) => [series.seriesId, series.title])))
      })
      .catch(() => undefined)
    return () => {
      cancelled = true
    }
  }, [])

  useEffect(() => {
    const timer = setTimeout(() => setDebouncedSearch(search.trim()), 300)
    return () => clearTimeout(timer)
  }, [search])

  useEffect(() => {
    let cancelled = false
    describeScope(scope.params)
      .then((info) => {
        if (!cancelled) setScopeInfo({ key: scope.key, ...info })
      })
      .catch(() => {
        if (!cancelled) setScopeInfo({ key: scope.key, label: 'Filtered organizations', defaults: {} })
      })
    return () => {
      cancelled = true
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps -- scope.key captures scope.params
  }, [scope.key])

  const loadOrganizations = useCallback(async () => {
    try {
      const { data } = await organizationApi.getAll({
        ...scope.params,
        page: 0,
        size: PAGE_SIZE,
        type: typeFilter === ALL_TYPES ? undefined : (typeFilter as OrganizationType),
        search: debouncedSearch || undefined,
      })
      setOrganizations(data.content)
      setHasMore(data.hasNext)
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't load organizations"))
    } finally {
      setIsLoading(false)
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps -- scope.key captures scope.params
  }, [scope.key, typeFilter, debouncedSearch])

  useEffect(() => {
    void loadOrganizations()
  }, [loadOrganizations])

  const loadDetail = useCallback(async (organizationId: number) => {
    try {
      const { data } = await organizationApi.getById(organizationId)
      setDetail(data)
      return data
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't load the organization"))
      return undefined
    }
  }, [])

  useEffect(() => {
    if (selectedId !== undefined) void loadDetail(selectedId)
  }, [loadDetail, selectedId])

  const selectOrganization = (organizationId: number | undefined) => {
    setSearchParams((params) => {
      const next = new URLSearchParams(params)
      if (organizationId === undefined) next.delete('organization')
      else next.set('organization', String(organizationId))
      return next
    })
  }

  const openEditor = async (organizationId: number) => {
    const data = detail?.id === organizationId ? detail : await loadDetail(organizationId)
    if (!data) return
    setEditing(data)
    setShowForm(true)
  }

  const closeForm = () => {
    setShowForm(false)
    setEditing(undefined)
  }

  const handleSave = async (request: OrganizationRequest) => {
    setIsSaving(true)
    try {
      const { data } = editing ? await organizationApi.update(editing.id, request) : await organizationApi.create(request)
      closeForm()
      setDetail(data)
      selectOrganization(data.id)
      await loadOrganizations()
      toast.success(`${data.name} ${editing ? 'updated' : 'created'}`)
    } catch (err) {
      toast.error(extractApiError(err, `Couldn't ${editing ? 'update' : 'create'} the organization`))
    } finally {
      setIsSaving(false)
    }
  }

  const handleDelete = async () => {
    if (!deleting) return
    try {
      await organizationApi.delete(deleting.id)
      toast.success(`${deleting.name} deleted`)
      if (selectedParam === deleting.id) selectOrganization(undefined)
      await loadOrganizations()
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't delete the organization"))
    } finally {
      setDeleting(undefined)
    }
  }

  const scopeLabel = scopeInfo?.key === scope.key ? scopeInfo.label : '…'
  const isScoped = Object.values(scope.params).some((value) => value !== undefined)

  return (
    <div className="min-h-screen bg-background">
      <header className="sticky top-0 z-10 border-b bg-card">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-4 px-4 py-4">
          <div className="flex min-w-0 items-center gap-2">
            <Landmark className="h-6 w-6 shrink-0 text-primary" aria-hidden="true" />
            <div className="min-w-0">
              <h1 className="text-xl font-bold tracking-tight">Organizations</h1>
              <p className="truncate text-sm text-muted-foreground">
                {scopeLabel}
                {isScoped && (
                  <>
                    {' · '}
                    <Link to="/organizations" className="underline-offset-4 hover:underline">
                      Show all organizations
                    </Link>
                  </>
                )}
              </p>
            </div>
          </div>
          <Button
            onClick={() => {
              setEditing(undefined)
              setShowForm(true)
            }}
          >
            <Plus className="mr-1 h-4 w-4" aria-hidden="true" /> New Organization
          </Button>
        </div>
      </header>

      <main className="mx-auto max-w-7xl space-y-6 px-4 py-6">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <p className="text-sm text-muted-foreground" aria-live="polite">
            {isLoading
              ? 'Loading…'
              : `${organizations.length}${hasMore ? '+' : ''} organization${organizations.length === 1 ? '' : 's'}`}
          </p>
          <div className="flex w-full flex-col gap-2 sm:w-auto sm:flex-row">
            <Select value={typeFilter} onValueChange={setTypeFilter}>
              <SelectTrigger className="sm:w-44" aria-label="Filter by type">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value={ALL_TYPES}>All types</SelectItem>
                {ORGANIZATION_TYPES.map((option) => (
                  <SelectItem key={option.value} value={option.value}>
                    {option.label}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
            <div className="relative sm:w-72">
              <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" aria-hidden="true" />
              <Input
                aria-label="Search organizations"
                placeholder="Search organizations..."
                className="pl-9"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
              />
            </div>
          </div>
        </div>

        <div className="grid gap-6 xl:grid-cols-[1.1fr_1fr]">
          <section aria-label="Organization list" className="space-y-4">
            {isLoading ? (
              <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
                {Array.from({ length: 4 }).map((_, index) => (
                  <div key={index} className="h-40 animate-pulse rounded-lg bg-muted" />
                ))}
              </div>
            ) : organizations.length === 0 ? (
              <Card className="p-10 text-center text-muted-foreground">
                <Landmark className="mx-auto mb-3 h-10 w-10 opacity-40" aria-hidden="true" />
                <p className="font-medium">No organizations here yet</p>
                <p className="mt-1 text-sm">Create one for an army, a guild, a school or a religious order.</p>
              </Card>
            ) : (
              <>
                <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
                  {organizations.map((organization) => (
                    <OrganizationCard
                      key={organization.id}
                      organization={organization}
                      seriesTitles={seriesTitles}
                      isSelected={organization.id === selectedId}
                      onView={(next) => selectOrganization(next.id)}
                      onEdit={(next) => void openEditor(next.id)}
                      onDelete={setDeleting}
                    />
                  ))}
                </div>
                {hasMore && (
                  <p className="text-sm text-muted-foreground">
                    Showing the first {PAGE_SIZE} organizations. Search or filter by type to find others.
                  </p>
                )}
              </>
            )}
          </section>

          <OrganizationDetailView organization={shownDetail} onEdit={(organization) => void openEditor(organization.id)} />
        </div>
      </main>

      <Dialog open={showForm} onOpenChange={(open) => !open && closeForm()}>
        <DialogContent className="max-h-[90vh] max-w-2xl overflow-y-auto">
          <DialogHeader>
            <DialogTitle>{editing ? 'Edit Organization' : 'New Organization'}</DialogTitle>
          </DialogHeader>
          <OrganizationForm
            key={editing?.id ?? 'new'}
            organization={editing}
            defaults={scopeInfo?.key === scope.key ? scopeInfo.defaults : undefined}
            isLoading={isSaving}
            onSubmit={handleSave}
            onCancel={closeForm}
          />
        </DialogContent>
      </Dialog>

      <AlertDialog open={!!deleting} onOpenChange={(open) => !open && setDeleting(undefined)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Delete organization?</AlertDialogTitle>
            <AlertDialogDescription>
              {deleting
                ? `Delete ${deleting.name}? It will be removed from every series, book and chapter. This can't be undone.`
                : 'Delete this organization?'}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction onClick={handleDelete}>Delete</AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}
