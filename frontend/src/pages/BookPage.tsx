import { useCallback, useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { toast } from 'sonner'
import { BookOpen, CalendarRange, ListTree, MapPinned, Pencil, Plus, Trash2, Users } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Badge } from '@/components/ui/badge'
import { Separator } from '@/components/ui/separator'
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
import { ChapterForm } from '@/components/ChapterForm'
import { CharacterEditDialog } from '@/components/CharacterEditDialog'
import { CharacterForm } from '@/components/CharacterForm'
import { MentionText } from '@/components/MentionText'
import { RelationshipManager } from '@/components/RelationshipManager'
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import type { Book, Chapter, ChapterRequest, Character, CharacterRequest } from '@/lib/api'
import { bookApi, chapterApi, characterApi, extractApiError } from '@/lib/api'
import { buildCharacterDetailPath } from '@/lib/characterRoutes'

export function BookPage() {
  const navigate = useNavigate()
  const { bookId } = useParams<{ bookId: string }>()
  const bookIdNum = Number(bookId)

  const [book, setBook] = useState<Book | null>(null)
  const [chapters, setChapters] = useState<Chapter[]>([])
  const [characters, setCharacters] = useState<Character[]>([])
  const [seriesCharacters, setSeriesCharacters] = useState<Character[]>([])
  const [activeTab, setActiveTab] = useState<'chapters' | 'characters'>('chapters')
  const [loading, setLoading] = useState(true)
  const [isSaving, setIsSaving] = useState(false)
  const [showChapterForm, setShowChapterForm] = useState(false)
  const [showCreateCharacterForm, setShowCreateCharacterForm] = useState(false)
  const [selectedCharacterId, setSelectedCharacterId] = useState<number | undefined>()
  const [editingCharacter, setEditingCharacter] = useState<Character | undefined>()
  const [managingRelationshipsCharacter, setManagingRelationshipsCharacter] = useState<Character | undefined>()
  const [editingChapter, setEditingChapter] = useState<Chapter | undefined>()
  const [deletingChapter, setDeletingChapter] = useState<Chapter | undefined>()

  const loadData = useCallback(async () => {
    if (!Number.isFinite(bookIdNum)) return
    setLoading(true)
    try {
      const bookRes = await bookApi.getById(bookIdNum)
      setBook(bookRes.data)

      const [chaptersRes, charsRes] = await Promise.all([
        chapterApi.getByBookId(bookIdNum),
        characterApi.getByBookId(bookIdNum),
      ])

      setChapters(chaptersRes.data)
      setCharacters(charsRes.data)

      const { data: seriesChars } = await characterApi.getAll(undefined, bookRes.data.seriesId)
      setSeriesCharacters(seriesChars)
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to load book data'))
    } finally {
      setLoading(false)
    }
  }, [bookIdNum])

  useEffect(() => {
    void loadData()
  }, [loadData])

  // Creating, moving or deleting a chapter renumbers its siblings on the server, so reload the list.
  const refreshChapters = async () => {
    const { data } = await chapterApi.getByBookId(bookIdNum)
    setChapters(data)
  }

  const handleCreateChapter = async (request: ChapterRequest) => {
    setIsSaving(true)
    try {
      await chapterApi.create({ ...request, bookId: bookIdNum })
      await refreshChapters()
      setShowChapterForm(false)
      toast.success('Chapter created')
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to create chapter'))
    } finally {
      setIsSaving(false)
    }
  }

  const handleUpdateChapter = async (request: ChapterRequest) => {
    if (!editingChapter) return
    setIsSaving(true)
    try {
      await chapterApi.update(editingChapter.id, { ...request, bookId: bookIdNum })
      await refreshChapters()
      setEditingChapter(undefined)
      setShowChapterForm(false)
      toast.success('Chapter updated')
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to update chapter'))
    } finally {
      setIsSaving(false)
    }
  }

  const handleDeleteChapter = async () => {
    if (!deletingChapter) return
    try {
      await chapterApi.delete(deletingChapter.id)
      await refreshChapters()
      toast.success('Chapter deleted')
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to delete chapter'))
    } finally {
      setDeletingChapter(undefined)
    }
  }

  const handleAssignCharacterToBook = async () => {
    if (!selectedCharacterId) return
    if (!book) return
    try {
      await characterApi.associateToBook(selectedCharacterId, book.id)
      const { data } = await characterApi.getByBookId(book.id)
      setCharacters(data)
      setSelectedCharacterId(undefined)
      toast.success('Character assigned to book')
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to assign character to book'))
    }
  }

  const handleRemoveCharacterFromBook = async (characterId: number) => {
    if (!book) return
    try {
      await characterApi.removeFromBook(characterId, book.id)
      setCharacters((prev) => prev.filter((c) => c.id !== characterId))
      toast.success('Character removed from book')
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to remove character from book'))
    }
  }

  const handleCreateCharacter = async (request: CharacterRequest) => {
    if (!book) return
    setIsSaving(true)
    try {
      const { data: created } = await characterApi.create({
        ...request,
        seriesId: book.seriesId,
      })
      await characterApi.associateToBook(created.id, book.id)

      const [bookCharsRes, seriesCharsRes] = await Promise.all([
        characterApi.getByBookId(book.id),
        characterApi.getAll(undefined, book.seriesId),
      ])

      setCharacters(bookCharsRes.data)
      setSeriesCharacters(seriesCharsRes.data)
      setShowCreateCharacterForm(false)
      toast.success('Character created and added to book')
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to create character'))
    } finally {
      setIsSaving(false)
    }
  }

  if (!Number.isFinite(bookIdNum)) {
    return <div className="p-6 text-destructive">Invalid book id</div>
  }

  return (
    <div className="min-h-screen bg-background">
      <header className="border-b bg-card sticky top-0 z-10">
        <div className="max-w-6xl mx-auto px-4 py-4 flex items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <BookOpen className="h-5 w-5 text-primary" />
            <h1 className="text-lg font-semibold">{book?.title ?? 'Book'}</h1>
            {book && <Badge variant="secondary">#{book.orderNumber}</Badge>}
          </div>
          <div className="flex items-center gap-2">
            <Button variant="outline" onClick={() => navigate(book ? `/locations?bookId=${book.id}` : '/locations')} disabled={!book}>
              <MapPinned className="h-4 w-4 mr-1" /> Locations
            </Button>
            <Button variant="outline" onClick={() => navigate(book ? `/events?bookId=${book.id}` : '/events')} disabled={!book}>
              <CalendarRange className="h-4 w-4 mr-1" /> Events
            </Button>
          </div>
        </div>
      </header>

      <main className="max-w-6xl mx-auto px-4 py-6 space-y-4">
        <div className="flex gap-2 items-center justify-between">
          <div className="flex gap-2">
          <Button variant={activeTab === 'chapters' ? 'default' : 'outline'} onClick={() => setActiveTab('chapters')}>
            <ListTree className="h-4 w-4 mr-1" /> Chapters
          </Button>
          <Button variant={activeTab === 'characters' ? 'default' : 'outline'} onClick={() => setActiveTab('characters')}>
            <Users className="h-4 w-4 mr-1" /> Book Characters
          </Button>
          </div>
          {activeTab === 'chapters' && (
            <Button onClick={() => { setEditingChapter(undefined); setShowChapterForm(true) }}>
              <Plus className="h-4 w-4 mr-1" /> New Chapter
            </Button>
          )}
        </div>

        <Separator />

        {loading ? (
          <div className="space-y-3">
            {Array.from({ length: 6 }).map((_, i) => (
              <div key={i} className="h-16 rounded-lg bg-muted animate-pulse" />
            ))}
          </div>
        ) : activeTab === 'chapters' ? (
          <div className="space-y-3">
            {chapters.map((chapter) => (
              <Card key={chapter.id} className="p-4">
                <div className="flex items-center justify-between gap-3">
                  <h2 className="font-medium">{chapter.title}</h2>
                  <Badge variant="outline">#{chapter.orderNumber}</Badge>
                </div>
                <MentionText
                  text={chapter.description}
                  sourceType="CHAPTER"
                  sourceId={chapter.id}
                  className="text-sm text-muted-foreground mt-2"
                />
                <div className="flex gap-2 mt-3">
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => {
                      setEditingChapter(chapter)
                      setShowChapterForm(true)
                    }}
                  >
                    <Pencil className="h-3.5 w-3.5 mr-1" /> Edit
                  </Button>
                  <Button
                    size="sm"
                    variant="destructive"
                    onClick={() => setDeletingChapter(chapter)}
                  >
                    <Trash2 className="h-3.5 w-3.5 mr-1" /> Delete
                  </Button>
                </div>
              </Card>
            ))}
          </div>
        ) : (
          <div className="space-y-3">
            <div className="flex items-center gap-2">
              <Button size="sm" onClick={() => setShowCreateCharacterForm(true)}>
                <Plus className="h-4 w-4 mr-1" /> Add Character
              </Button>
              <Select
                value={selectedCharacterId ? String(selectedCharacterId) : ''}
                onValueChange={(value) => setSelectedCharacterId(Number(value))}
              >
                <SelectTrigger className="max-w-xs">
                  <SelectValue placeholder="Assign from series" />
                </SelectTrigger>
                <SelectContent>
                  {seriesCharacters.map((c) => (
                    <SelectItem key={c.id} value={String(c.id)}>
                      {[c.title, c.firstName, c.middleName, c.lastName].filter(Boolean).join(' ')}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
              <Button size="sm" onClick={handleAssignCharacterToBook} disabled={!selectedCharacterId}>
                <Plus className="h-4 w-4 mr-1" /> Assign
              </Button>
            </div>
            {characters.map((c) => (
              <Card
                key={c.id}
                className="p-4 flex items-center justify-between gap-3 cursor-pointer hover:shadow-md transition-shadow"
                onClick={() => navigate(buildCharacterDetailPath(c.id))}
              >
                <p className="font-medium">{[c.title, c.firstName, c.middleName, c.lastName].filter(Boolean).join(' ')}</p>
                <div className="flex gap-2">
                  <Button size="sm" variant="ghost" onClick={(event) => {
                    event.stopPropagation()
                    setManagingRelationshipsCharacter(c)
                  }}>
                    Relationships
                  </Button>
                  <Button size="sm" variant="outline" onClick={(event) => {
                    event.stopPropagation()
                    setEditingCharacter(c)
                  }}>
                    <Pencil className="h-3.5 w-3.5 mr-1" /> Edit
                  </Button>
                  <Button size="sm" variant="destructive" onClick={(event) => {
                    event.stopPropagation()
                    void handleRemoveCharacterFromBook(c.id)
                  }}>
                    <Trash2 className="h-3.5 w-3.5 mr-1" /> Remove
                  </Button>
                </div>
              </Card>
            ))}
          </div>
        )}
      </main>

      <Dialog
        open={showChapterForm}
        onOpenChange={(open) => {
          if (!open) {
            setShowChapterForm(false)
            setEditingChapter(undefined)
          }
        }}
      >
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>{editingChapter ? 'Edit Chapter' : 'New Chapter'}</DialogTitle>
          </DialogHeader>
          <ChapterForm
            chapter={editingChapter}
            bookId={bookIdNum}
            chapterCount={chapters.length}
            isLoading={isSaving}
            onSubmit={editingChapter ? handleUpdateChapter : handleCreateChapter}
            onCancel={() => {
              setShowChapterForm(false)
              setEditingChapter(undefined)
            }}
          />
        </DialogContent>
      </Dialog>

      <Dialog
        open={showCreateCharacterForm}
        onOpenChange={(open) => {
          if (!open) setShowCreateCharacterForm(false)
        }}
      >
        <DialogContent className="max-w-2xl max-h-[90vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>Add Character</DialogTitle>
          </DialogHeader>
          <CharacterForm
            defaultSeriesId={book?.seriesId}
            isLoading={isSaving}
            onSubmit={handleCreateCharacter}
            onCancel={() => setShowCreateCharacterForm(false)}
          />
        </DialogContent>
      </Dialog>

      <AlertDialog
        open={!!deletingChapter}
        onOpenChange={(open) => {
          if (!open) setDeletingChapter(undefined)
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Delete Chapter</AlertDialogTitle>
            <AlertDialogDescription>
              Are you sure you want to delete <strong>{deletingChapter?.title}</strong>?
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction
              className="bg-destructive text-destructive-foreground hover:bg-destructive/90"
              onClick={handleDeleteChapter}
            >
              Delete
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>

      <CharacterEditDialog
        open={!!editingCharacter}
        character={editingCharacter}
        onOpenChange={(open) => {
          if (!open) setEditingCharacter(undefined)
        }}
        onSaved={(updated) => {
          setCharacters((prev) => prev.map((c) => (c.id === updated.id ? updated : c)))
          setSeriesCharacters((prev) => prev.map((c) => (c.id === updated.id ? updated : c)))
        }}
      />

      <Dialog
        open={!!managingRelationshipsCharacter}
        onOpenChange={(open) => {
          if (!open) setManagingRelationshipsCharacter(undefined)
        }}
      >
        <DialogContent className="max-w-2xl max-h-[90vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>
              {managingRelationshipsCharacter
                ? `Manage Relationships: ${[managingRelationshipsCharacter.title, managingRelationshipsCharacter.firstName, managingRelationshipsCharacter.middleName, managingRelationshipsCharacter.lastName].filter(Boolean).join(' ')}`
                : 'Manage Relationships'}
            </DialogTitle>
            <DialogDescription>
              Add or remove relationships for the selected book character.
            </DialogDescription>
          </DialogHeader>
          {managingRelationshipsCharacter && (
            <RelationshipManager
              character={managingRelationshipsCharacter}
              allCharacters={seriesCharacters}
              onUpdated={(updated) => {
                setCharacters((prev) => prev.map((c) => (c.id === updated.id ? updated : c)))
                setSeriesCharacters((prev) => prev.map((c) => (c.id === updated.id ? updated : c)))
                setManagingRelationshipsCharacter(updated)
              }}
            />
          )}
        </DialogContent>
      </Dialog>
    </div>
  )
}
