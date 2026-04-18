import { useCallback, useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { toast } from 'sonner'
import { ArrowLeft, BookOpen, Pencil, Plus, Trash2, Users } from 'lucide-react'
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
import { BookForm } from '@/components/BookForm'
import { CharacterEditDialog } from '@/components/CharacterEditDialog'
import { CharacterSeriesForm } from '@/components/CharacterSeriesForm'
import { MentionText } from '@/components/MentionText'
import { RelationshipManager } from '@/components/RelationshipManager'
import type { Book, BookRequest, Chapter, Character } from '@/lib/api'
import { bookApi, chapterApi, characterApi, extractApiError, seriesApi } from '@/lib/api'
import { buildCharacterDetailPath } from '@/lib/characterRoutes'

export function BookSelectionPage() {
  const navigate = useNavigate()
  const { seriesId } = useParams<{ seriesId: string }>()
  const seriesIdNum = Number(seriesId)

  const [books, setBooks] = useState<Book[]>([])
  const [characters, setCharacters] = useState<Character[]>([])
  const [allChapters, setAllChapters] = useState<Chapter[]>([])
  const [activeTab, setActiveTab] = useState<'books' | 'characters'>('books')
  const [loading, setLoading] = useState(true)
  const [isSaving, setIsSaving] = useState(false)
  const [showBookForm, setShowBookForm] = useState(false)
  const [showCharacterForm, setShowCharacterForm] = useState(false)
  const [editingBook, setEditingBook] = useState<Book | undefined>()
  const [editingCharacter, setEditingCharacter] = useState<Character | undefined>()
  const [managingRelationshipsCharacter, setManagingRelationshipsCharacter] = useState<Character | undefined>()
  const [deletingBook, setDeletingBook] = useState<Book | undefined>()
  const [deletingCharacter, setDeletingCharacter] = useState<Character | undefined>()

  const loadData = useCallback(async () => {
    if (!Number.isFinite(seriesIdNum)) return
    setLoading(true)
    try {
      const [booksRes, charsRes] = await Promise.all([
        bookApi.getBySeriesId(seriesIdNum),
        seriesApi.getCharacters(seriesIdNum),
      ])
      setBooks(booksRes.data)
      setCharacters(charsRes.data)

      const chapterResponses = await Promise.all(
        booksRes.data.map((book) => chapterApi.getByBookId(book.id)),
      )
      setAllChapters(chapterResponses.flatMap((r) => r.data))
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to load series data'))
    } finally {
      setLoading(false)
    }
  }, [seriesIdNum])

  useEffect(() => {
    void loadData()
  }, [loadData])

  const handleCreateBook = async (request: BookRequest) => {
    setIsSaving(true)
    try {
      const { data } = await bookApi.create({ ...request, seriesId: seriesIdNum })
      setBooks((prev) => [...prev, data].sort((a, b) => a.orderNumber - b.orderNumber))
      setShowBookForm(false)
      toast.success('Book created')
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to create book'))
    } finally {
      setIsSaving(false)
    }
  }

  const handleUpdateBook = async (request: BookRequest) => {
    if (!editingBook) return
    setIsSaving(true)
    try {
      const { data } = await bookApi.update(editingBook.id, { ...request, seriesId: seriesIdNum })
      setBooks((prev) => prev.map((b) => (b.id === data.id ? data : b)).sort((a, b) => a.orderNumber - b.orderNumber))
      setEditingBook(undefined)
      setShowBookForm(false)
      toast.success('Book updated')
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to update book'))
    } finally {
      setIsSaving(false)
    }
  }

  const handleDeleteBook = async () => {
    if (!deletingBook) return
    try {
      await bookApi.delete(deletingBook.id)
      setBooks((prev) => prev.filter((b) => b.id !== deletingBook.id))
      toast.success('Book deleted')
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to delete book'))
    } finally {
      setDeletingBook(undefined)
    }
  }

  const handleCreateSeriesCharacter = async (payload: {
    character: { seriesId?: number; firstName?: string; lastName?: string; title?: string; biography?: string }
    selectedBookIds: number[]
    selectedChapterIds: number[]
  }) => {
    setIsSaving(true)
    try {
      const { data: created } = await characterApi.create(payload.character)

      await Promise.all(payload.selectedBookIds.map((bookId) => characterApi.associateToBook(created.id, bookId)))
      await Promise.all(payload.selectedChapterIds.map((chapterId) => characterApi.associateToChapter(created.id, chapterId)))

      const { data: refreshed } = await seriesApi.getCharacters(seriesIdNum)
      setCharacters(refreshed)
      setShowCharacterForm(false)
      toast.success('Character created and associated')
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to create character'))
    } finally {
      setIsSaving(false)
    }
  }

  const handleDeleteCharacter = async () => {
    if (!deletingCharacter) return
    try {
      await characterApi.delete(deletingCharacter.id)
      setCharacters((prev) => prev.filter((c) => c.id !== deletingCharacter.id))
      toast.success('Character removed')
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to remove character'))
    } finally {
      setDeletingCharacter(undefined)
    }
  }

  if (!Number.isFinite(seriesIdNum)) {
    return <div className="p-6 text-destructive">Invalid series id</div>
  }

  return (
    <div className="min-h-screen bg-background">
      <header className="border-b bg-card sticky top-0 z-10">
        <div className="max-w-6xl mx-auto px-4 py-4 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <BookOpen className="h-5 w-5 text-primary" />
            <h1 className="text-lg font-semibold">Series {seriesIdNum}</h1>
          </div>
          <Button variant="outline" onClick={() => navigate('/')}>
            <ArrowLeft className="h-4 w-4 mr-1" /> Back to Series
          </Button>
        </div>
      </header>

      <main className="max-w-6xl mx-auto px-4 py-6 space-y-4">
        <div className="flex gap-2 items-center justify-between">
          <div className="flex gap-2">
            <Button variant={activeTab === 'books' ? 'default' : 'outline'} onClick={() => setActiveTab('books')}>
              <BookOpen className="h-4 w-4 mr-1" /> Books
            </Button>
            <Button variant={activeTab === 'characters' ? 'default' : 'outline'} onClick={() => setActiveTab('characters')}>
              <Users className="h-4 w-4 mr-1" /> Series Characters
            </Button>
          </div>
          {activeTab === 'books' && (
            <Button onClick={() => { setEditingBook(undefined); setShowBookForm(true) }}>
              <Plus className="h-4 w-4 mr-1" /> New Book
            </Button>
          )}
        </div>

        <Separator />

        {loading ? (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {Array.from({ length: 6 }).map((_, i) => (
              <div key={i} className="h-28 rounded-lg bg-muted animate-pulse" />
            ))}
          </div>
        ) : activeTab === 'books' ? (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {books.map((book) => (
              <Card key={book.id} className="p-4 space-y-3">
                <div className="flex items-center justify-between">
                  <h2 className="font-semibold">{book.title}</h2>
                  <Badge variant="secondary">#{book.orderNumber}</Badge>
                </div>
                <MentionText
                  text={book.description}
                  sourceType="BOOK"
                  sourceId={book.id}
                  className="text-sm text-muted-foreground"
                />
                <div className="grid grid-cols-3 gap-2">
                  <Button size="sm" className="col-span-3" onClick={() => navigate(`/book/${book.id}`)}>
                    Open Book
                  </Button>
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => {
                      setEditingBook(book)
                      setShowBookForm(true)
                    }}
                  >
                    <Pencil className="h-3.5 w-3.5 mr-1" /> Edit
                  </Button>
                  <Button
                    size="sm"
                    variant="destructive"
                    className="col-span-2"
                    onClick={() => setDeletingBook(book)}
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
              <Button onClick={() => setShowCharacterForm(true)}>
                <Plus className="h-4 w-4 mr-1" /> Add Character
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
                  <Button
                    size="sm"
                    variant="ghost"
                    onClick={(event) => {
                      event.stopPropagation()
                      setManagingRelationshipsCharacter(c)
                    }}
                  >
                    Relationships
                  </Button>
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={(event) => {
                      event.stopPropagation()
                      setEditingCharacter(c)
                    }}
                  >
                    <Pencil className="h-3.5 w-3.5 mr-1" /> Edit
                  </Button>
                  <Button
                    size="sm"
                    variant="destructive"
                    onClick={(event) => {
                      event.stopPropagation()
                      setDeletingCharacter(c)
                    }}
                  >
                    <Trash2 className="h-3.5 w-3.5 mr-1" /> Remove
                  </Button>
                </div>
              </Card>
            ))}
          </div>
        )}
      </main>

      <Dialog
        open={showBookForm}
        onOpenChange={(open) => {
          if (!open) {
            setShowBookForm(false)
            setEditingBook(undefined)
          }
        }}
      >
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>{editingBook ? 'Edit Book' : 'New Book'}</DialogTitle>
          </DialogHeader>
          <BookForm
            book={editingBook}
            defaultSeriesId={seriesIdNum}
            existingOrderNumbers={books.map((b) => b.orderNumber)}
            isLoading={isSaving}
            onSubmit={editingBook ? handleUpdateBook : handleCreateBook}
            onCancel={() => {
              setShowBookForm(false)
              setEditingBook(undefined)
            }}
          />
        </DialogContent>
      </Dialog>

      <AlertDialog
        open={!!deletingBook}
        onOpenChange={(open) => {
          if (!open) setDeletingBook(undefined)
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Delete Book</AlertDialogTitle>
            <AlertDialogDescription>
              Are you sure you want to delete <strong>{deletingBook?.title}</strong>? This also deletes its chapters.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction
              className="bg-destructive text-destructive-foreground hover:bg-destructive/90"
              onClick={handleDeleteBook}
            >
              Delete
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>

      <Dialog open={showCharacterForm} onOpenChange={setShowCharacterForm}>
        <DialogContent className="max-w-2xl max-h-[90vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>Add Character</DialogTitle>
            <DialogDescription>
              Create a series character and optionally associate them with books and chapters.
            </DialogDescription>
          </DialogHeader>
          <CharacterSeriesForm
            seriesId={seriesIdNum}
            books={books}
            chapters={allChapters}
            isLoading={isSaving}
            onSubmit={handleCreateSeriesCharacter}
            onCancel={() => setShowCharacterForm(false)}
          />
        </DialogContent>
      </Dialog>

      <AlertDialog
        open={!!deletingCharacter}
        onOpenChange={(open) => {
          if (!open) setDeletingCharacter(undefined)
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Remove Character</AlertDialogTitle>
            <AlertDialogDescription>
              Remove <strong>{deletingCharacter ? [deletingCharacter.title, deletingCharacter.firstName, deletingCharacter.middleName, deletingCharacter.lastName].filter(Boolean).join(' ') : ''}</strong> from this series?
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction className="bg-destructive text-destructive-foreground hover:bg-destructive/90" onClick={handleDeleteCharacter}>
              Remove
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
              Add or remove relationships for the selected series character.
            </DialogDescription>
          </DialogHeader>
          {managingRelationshipsCharacter && (
            <RelationshipManager
              character={managingRelationshipsCharacter}
              allCharacters={characters}
              onUpdated={(updated) => {
                setCharacters((prev) => prev.map((c) => (c.id === updated.id ? updated : c)))
                setManagingRelationshipsCharacter(updated)
              }}
            />
          )}
        </DialogContent>
      </Dialog>
    </div>
  )
}
