import { useEffect, useState, useCallback } from 'react'
import { useParams, useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { Plus, Search, BookOpen, Users } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import {
  Dialog,
  DialogContent,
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
import { Separator } from '@/components/ui/separator'
import { Badge } from '@/components/ui/badge'
import type { Character, CharacterReferenceItem, CharacterRequest, SeriesNavigationInfo } from '@/lib/api'
import { characterApi, extractApiError, seriesApi } from '@/lib/api'
import { CharacterCard } from '@/components/CharacterCard'
import { CharacterEditDialog } from '@/components/CharacterEditDialog'
import { CharacterForm } from '@/components/CharacterForm'
import { RelationshipManager } from '@/components/RelationshipManager'
import { MentionText } from '@/components/MentionText'

function buildDisplayName(c: Character): string {
  return [c.title, c.firstName, c.middleName, c.lastName].filter(Boolean).join(' ')
}

export function CharactersPage() {
  const { characterId } = useParams<{ characterId: string }>()
  const [searchParams] = useSearchParams()

  const [characters, setCharacters] = useState<Character[]>([])
  const [search, setSearch] = useState('')
  const [isLoading, setIsLoading] = useState(true)
  const [isSaving, setIsSaving] = useState(false)
  const [referenceItems, setReferenceItems] = useState<CharacterReferenceItem[]>([])
  const [seriesOptions, setSeriesOptions] = useState<SeriesNavigationInfo[]>([])

  // Dialogs
  const [showForm, setShowForm] = useState(false)
  const [editingCharacter, setEditingCharacter] = useState<Character | undefined>()
  const [viewingCharacter, setViewingCharacter] = useState<Character | undefined>()
  const [deletingCharacter, setDeletingCharacter] = useState<Character | undefined>()

  const loadCharacters = useCallback(async (q?: string) => {
    setIsLoading(true)
    try {
      const { data } = await characterApi.getAll(q)
      setCharacters(data)
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to load characters'))
    } finally {
      setIsLoading(false)
    }
  }, [])

  useEffect(() => {
    void loadCharacters()
    void seriesApi.getAll()
      .then(({ data }) => setSeriesOptions(data))
      .catch((err) => toast.error(extractApiError(err, 'Failed to load series options')))
  }, [loadCharacters])

  // Debounced search
  useEffect(() => {
    const timer = setTimeout(() => {
      void loadCharacters(search || undefined)
    }, 300)
    return () => clearTimeout(timer)
  }, [search, loadCharacters])

  useEffect(() => {
    const queryId = searchParams.get('characterId')
    const idFromRoute = characterId ?? queryId
    if (!idFromRoute) {
      return
    }

    const targetId = Number(idFromRoute)
    if (!Number.isFinite(targetId)) {
      return
    }

    const target = characters.find((c) => c.id === targetId)
    if (target) {
      setViewingCharacter(target)
    }
  }, [characterId, characters, searchParams])

  useEffect(() => {
    if (!viewingCharacter) {
      setReferenceItems([])
      return
    }

    let cancelled = false
    const loadReferences = async () => {
      try {
        const { data } = await characterApi.getCharacterReferences(viewingCharacter.id)
        if (!cancelled) {
          setReferenceItems(data)
        }
      } catch (err) {
        if (!cancelled) {
          toast.error(extractApiError(err, 'Failed to load character references'))
          setReferenceItems([])
        }
      }
    }

    void loadReferences()
    return () => {
      cancelled = true
    }
  }, [viewingCharacter])

  const handleCreate = async (data: CharacterRequest) => {
    setIsSaving(true)
    try {
      const { data: created } = await characterApi.create(data)
      setCharacters((prev) => [...prev, created])
      setShowForm(false)
      toast.success(`${buildDisplayName(created)} created!`)
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to create character'))
    } finally {
      setIsSaving(false)
    }
  }

  const handleDelete = async () => {
    if (!deletingCharacter) return
    try {
      await characterApi.delete(deletingCharacter.id)
      setCharacters((prev) => prev.filter((c) => c.id !== deletingCharacter.id))
      if (viewingCharacter?.id === deletingCharacter.id) setViewingCharacter(undefined)
      toast.success(`${buildDisplayName(deletingCharacter)} deleted`)
    } catch {
      toast.error('Failed to delete character')
    } finally {
      setDeletingCharacter(undefined)
    }
  }

  const handleRelationshipUpdated = (updated: Character) => {
    setCharacters((prev) => prev.map((c) => (c.id === updated.id ? updated : c)))
    setViewingCharacter(updated)
  }

  return (
    <div className="min-h-screen bg-background">
      {/* Header */}
      <header className="border-b bg-card sticky top-0 z-10">
        <div className="max-w-7xl mx-auto px-4 py-4 flex items-center justify-between gap-4">
          <div className="flex items-center gap-2">
            <BookOpen className="h-6 w-6 text-primary" />
            <h1 className="text-xl font-bold tracking-tight">Story Helper</h1>
            <span className="text-muted-foreground text-sm hidden sm:inline">· Story Bible</span>
          </div>
          <Button onClick={() => { setEditingCharacter(undefined); setShowForm(true) }}>
            <Plus className="h-4 w-4 mr-1" />
            New Character
          </Button>
        </div>
      </header>

      <main className="max-w-7xl mx-auto px-4 py-6 space-y-6">
        {/* Stats + Search bar */}
        <div className="flex flex-col sm:flex-row gap-3 items-start sm:items-center justify-between">
          <div className="flex items-center gap-2 text-muted-foreground">
            <Users className="h-4 w-4" />
            <span className="text-sm">{characters.length} character{characters.length !== 1 ? 's' : ''}</span>
          </div>
          <div className="relative w-full sm:w-72">
            <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
            <Input
              placeholder="Search by name..."
              className="pl-9"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </div>
        </div>

        {/* Character Grid */}
        {isLoading ? (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
            {Array.from({ length: 6 }).map((_, i) => (
              <div key={i} className="h-48 rounded-lg bg-muted animate-pulse" />
            ))}
          </div>
        ) : characters.length === 0 ? (
          <div className="flex flex-col items-center justify-center py-20 text-muted-foreground gap-3">
            <Users className="h-12 w-12 opacity-30" />
            <p className="text-lg font-medium">
              {search ? 'No characters match your search' : 'No characters yet'}
            </p>
            {!search && (
              <Button variant="outline" onClick={() => { setEditingCharacter(undefined); setShowForm(true) }}>
                <Plus className="h-4 w-4 mr-1" /> Create your first character
              </Button>
            )}
          </div>
        ) : (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
            {characters.map((character) => (
              <CharacterCard
                key={character.id}
                character={character}
                onEdit={(c) => setEditingCharacter(c)}
                onDelete={(c) => setDeletingCharacter(c)}
                onView={(c) => setViewingCharacter(c)}
              />
            ))}
          </div>
        )}
      </main>

      {/* Create / Edit Dialog */}
      <Dialog open={showForm} onOpenChange={(o) => { if (!o) { setShowForm(false); setEditingCharacter(undefined) } }}>
        <DialogContent className="max-w-2xl max-h-[90vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>{editingCharacter ? 'Edit Character' : 'New Character'}</DialogTitle>
          </DialogHeader>
          <CharacterForm
            seriesOptions={seriesOptions}
            onSubmit={handleCreate}
            onCancel={() => { setShowForm(false) }}
            isLoading={isSaving}
          />
        </DialogContent>
      </Dialog>

      <CharacterEditDialog
        open={!!editingCharacter}
        character={editingCharacter}
        onOpenChange={(open) => {
          if (!open) setEditingCharacter(undefined)
        }}
        onSaved={(updated) => {
          setCharacters((prev) => prev.map((c) => (c.id === updated.id ? updated : c)))
          if (viewingCharacter?.id === updated.id) setViewingCharacter(updated)
        }}
      />

      {/* Character Detail / Relationship Dialog */}
      <Dialog open={!!viewingCharacter} onOpenChange={(o) => { if (!o) setViewingCharacter(undefined) }}>
        <DialogContent className="max-w-2xl max-h-[90vh] overflow-y-auto">
          {viewingCharacter && (
            <>
              <DialogHeader>
                <div className="flex items-start justify-between gap-4 pr-8">
                  <div>
                    <DialogTitle className="text-xl">{buildDisplayName(viewingCharacter)}</DialogTitle>
                    <div className="flex flex-wrap gap-2 mt-1">
                      {viewingCharacter.age !== undefined && (
                        <Badge variant="secondary">Age {viewingCharacter.age}</Badge>
                      )}
                      {viewingCharacter.gender && (
                        <Badge variant="outline">{viewingCharacter.gender}</Badge>
                      )}
                    </div>
                  </div>
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => {
                      setViewingCharacter(undefined)
                      setEditingCharacter(viewingCharacter)
                    }}
                  >
                    Edit
                  </Button>
                </div>
              </DialogHeader>

              <div className="space-y-4 mt-2">
                {/* Physical traits */}
                {(viewingCharacter.height || viewingCharacter.weight || viewingCharacter.eyeColor || viewingCharacter.hairColor) && (
                  <div className="grid grid-cols-2 gap-x-6 gap-y-1 text-sm">
                    {viewingCharacter.height && <div><span className="text-muted-foreground">Height:</span> {viewingCharacter.height}</div>}
                    {viewingCharacter.weight && <div><span className="text-muted-foreground">Weight:</span> {viewingCharacter.weight}</div>}
                    {viewingCharacter.eyeColor && <div><span className="text-muted-foreground">Eyes:</span> {viewingCharacter.eyeColor}</div>}
                    {viewingCharacter.hairColor && <div><span className="text-muted-foreground">Hair:</span> {viewingCharacter.hairColor}</div>}
                  </div>
                )}

                {/* Biography */}
                {viewingCharacter.biography && (
                  <>
                    <Separator />
                    <div>
                      <p className="text-sm font-semibold text-muted-foreground uppercase tracking-wide mb-1">Biography</p>
                      <MentionText
                        text={viewingCharacter.biography}
                        sourceType="CHARACTER"
                        sourceId={viewingCharacter.id}
                        className="text-sm whitespace-pre-wrap"
                      />
                    </div>
                  </>
                )}

                <Separator />

                {/* References */}
                <div>
                  <p className="text-sm font-semibold text-muted-foreground uppercase tracking-wide mb-2">
                    Mentioned In
                  </p>
                  {referenceItems.length === 0 ? (
                    <p className="text-sm text-muted-foreground">No references found.</p>
                  ) : (
                    <div className="space-y-2 text-sm">
                      {Object.entries(
                        referenceItems.reduce<Record<string, CharacterReferenceItem[]>>((acc, item) => {
                          const key = item.sourceType
                          if (!acc[key]) {
                            acc[key] = []
                          }
                          acc[key].push(item)
                          return acc
                        }, {}),
                      ).map(([sourceType, items]) => (
                        <div key={sourceType}>
                          <p className="font-medium">{sourceType}</p>
                          <ul className="list-disc pl-5 text-muted-foreground">
                            {items.map((item) => (
                              <li key={`${sourceType}-${item.sourceId}`}>{item.sourceTitle}</li>
                            ))}
                          </ul>
                        </div>
                      ))}
                    </div>
                  )}
                </div>

                <Separator />

                {/* Relationships */}
                <RelationshipManager
                  character={viewingCharacter}
                  allCharacters={characters}
                  onUpdated={handleRelationshipUpdated}
                />
              </div>
            </>
          )}
        </DialogContent>
      </Dialog>

      {/* Delete Confirmation */}
      <AlertDialog open={!!deletingCharacter} onOpenChange={(o) => { if (!o) setDeletingCharacter(undefined) }}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Delete Character</AlertDialogTitle>
            <AlertDialogDescription>
              Are you sure you want to delete{' '}
              <strong>{deletingCharacter ? buildDisplayName(deletingCharacter) : ''}</strong>? This
              will also remove all their relationships. This action cannot be undone.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction
              className="bg-destructive text-destructive-foreground hover:bg-destructive/90"
              onClick={handleDelete}
            >
              Delete
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}
