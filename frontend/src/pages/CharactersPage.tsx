import { useEffect, useState, useCallback } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { toast } from 'sonner'
import { Plus, Search, BookOpen, Users } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import {
  Dialog,
  DialogContent,
  DialogDescription,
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
import type { Character, CharacterReferenceItem, CharacterRequest, SeriesNavigationInfo } from '@/lib/api'
import { characterApi, extractApiError, isNotFoundApiError, seriesApi } from '@/lib/api'
import { CharacterCard } from '@/components/CharacterCard'
import { CharacterDetailView, type CharacterDetailStatus } from '@/components/CharacterDetailView'
import { CharacterEditDialog } from '@/components/CharacterEditDialog'
import { CharacterForm } from '@/components/CharacterForm'
import { RelationshipManager } from '@/components/RelationshipManager'
import { buildCharacterDisplayName } from '@/lib/characters'
import { buildCharacterDetailPath, parseCharacterId } from '@/lib/characterRoutes'

export function CharactersPage() {
  const { characterId } = useParams<{ characterId: string }>()
  const navigate = useNavigate()

  const [characters, setCharacters] = useState<Character[]>([])
  const [search, setSearch] = useState('')
  const [isLoading, setIsLoading] = useState(true)
  const [isSaving, setIsSaving] = useState(false)
  const [detailStatus, setDetailStatus] = useState<CharacterDetailStatus>('loading')
  const [detailCharacter, setDetailCharacter] = useState<Character | undefined>()
  const [detailReloadKey, setDetailReloadKey] = useState(0)
  const [referenceItems, setReferenceItems] = useState<CharacterReferenceItem[]>([])
  const [seriesOptions, setSeriesOptions] = useState<SeriesNavigationInfo[]>([])

  // Dialogs
  const [showForm, setShowForm] = useState(false)
  const [editingCharacter, setEditingCharacter] = useState<Character | undefined>()
  const [managingRelationshipsCharacter, setManagingRelationshipsCharacter] = useState<Character | undefined>()
  const [deletingCharacter, setDeletingCharacter] = useState<Character | undefined>()

  const activeCharacterId = parseCharacterId(characterId)
  const showsDetailRoute = characterId !== undefined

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
    if (!showsDetailRoute) {
      setDetailCharacter(undefined)
      setReferenceItems([])
      return
    }

    if (activeCharacterId == null) {
      setDetailCharacter(undefined)
      setReferenceItems([])
      setDetailStatus('not-found')
      return
    }

    let cancelled = false

    const loadDetail = async () => {
      setDetailStatus('loading')

      try {
        const { data } = await characterApi.getById(activeCharacterId)
        if (cancelled) {
          return
        }

        setDetailCharacter(data)
        setDetailStatus('ready')
        setCharacters((prev) => {
          const hasMatch = prev.some((character) => character.id === data.id)
          if (hasMatch) {
            return prev.map((character) => (character.id === data.id ? data : character))
          }
          return prev
        })
      } catch (err) {
        if (cancelled) {
          return
        }

        setDetailCharacter(undefined)
        setReferenceItems([])
        setDetailStatus(isNotFoundApiError(err) ? 'not-found' : 'error')
        if (!isNotFoundApiError(err)) {
          toast.error(extractApiError(err, 'Failed to load character details'))
        }
      }
    }

    void loadDetail()
    return () => {
      cancelled = true
    }
  }, [activeCharacterId, detailReloadKey, showsDetailRoute])

  useEffect(() => {
    if (detailStatus !== 'ready' || !detailCharacter) {
      setReferenceItems([])
      return
    }

    let cancelled = false
    const loadReferences = async () => {
      try {
        const { data } = await characterApi.getCharacterReferences(detailCharacter.id)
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
  }, [detailCharacter, detailStatus])

  const handleCreate = async (data: CharacterRequest) => {
    setIsSaving(true)
    try {
      const { data: created } = await characterApi.create(data)
      setCharacters((prev) => [...prev, created])
      setShowForm(false)
      toast.success(`${buildCharacterDisplayName(created)} created!`)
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
      if (activeCharacterId === deletingCharacter.id) {
        navigate('/characters')
      }
      toast.success(`${buildCharacterDisplayName(deletingCharacter)} deleted`)
    } catch {
      toast.error('Failed to delete character')
    } finally {
      setDeletingCharacter(undefined)
    }
  }

  const handleOpenCharacter = useCallback((character: Character) => {
    navigate(buildCharacterDetailPath(character.id))
  }, [navigate])

  const handleBackToCharacters = useCallback(() => {
    navigate('/characters')
  }, [navigate])

  const handleRetryDetail = useCallback(() => {
    setDetailReloadKey((current) => current + 1)
  }, [])

  const handleSavedCharacter = (updated: Character) => {
    setCharacters((prev) => prev.map((c) => (c.id === updated.id ? updated : c)))
    if (activeCharacterId === updated.id) {
      setDetailCharacter(updated)
      setDetailStatus('ready')
    }
    if (managingRelationshipsCharacter?.id === updated.id) {
      setManagingRelationshipsCharacter(updated)
    }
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
        {showsDetailRoute && (
          <CharacterDetailView
            status={detailStatus}
            character={detailCharacter}
            referenceItems={referenceItems}
            onBackToList={handleBackToCharacters}
            onManageRelationships={detailCharacter ? () => setManagingRelationshipsCharacter(detailCharacter) : undefined}
            onRetry={handleRetryDetail}
          />
        )}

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
                onManageRelationships={(c) => setManagingRelationshipsCharacter(c)}
                onView={handleOpenCharacter}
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
          handleSavedCharacter(updated)
        }}
      />

      <Dialog
        open={!!managingRelationshipsCharacter}
        onOpenChange={(open) => {
          if (!open) {
            setManagingRelationshipsCharacter(undefined)
          }
        }}
      >
        <DialogContent className="max-w-2xl max-h-[90vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>
              {managingRelationshipsCharacter
                ? `Manage Relationships: ${buildCharacterDisplayName(managingRelationshipsCharacter)}`
                : 'Manage Relationships'}
            </DialogTitle>
            <DialogDescription>
              Add or remove relationships for the selected character.
            </DialogDescription>
          </DialogHeader>
          {managingRelationshipsCharacter && (
            <RelationshipManager
              character={managingRelationshipsCharacter}
              allCharacters={characters}
              onUpdated={(updated) => {
                handleSavedCharacter(updated)
              }}
            />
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
              <strong>{deletingCharacter ? buildCharacterDisplayName(deletingCharacter) : ''}</strong>? This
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
