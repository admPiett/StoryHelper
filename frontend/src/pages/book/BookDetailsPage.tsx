import { useState } from 'react'
import { toast } from 'sonner'
import { Plus } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { CharacterForm } from '@/components/CharacterForm'
import { StoryLinkSections } from '@/components/chapter/StoryLinkSections'
import type { CharacterRequest } from '@/lib/api'
import { bookPageApi, characterApi, extractApiError } from '@/lib/api'
import { useBookPage } from '@/pages/book/bookContext'

/** The elements in the book, a section for each kind, and how each one features in it. */
export function BookDetailsPage() {
  const { page, setPage } = useBookPage()
  const bookId = page.book.id
  const [creating, setCreating] = useState(false)
  const [saving, setSaving] = useState(false)
  const [candidatesVersion, setCandidatesVersion] = useState(0)

  const createCharacter = async (request: CharacterRequest) => {
    setSaving(true)
    try {
      const { data: created } = await characterApi.create({ ...request, seriesId: page.book.seriesId })
      setPage((await bookPageApi.saveElement(bookId, created.id, { role: 'MAJOR' })).data)
      setCandidatesVersion((v) => v + 1)
      setCreating(false)
      toast.success('Character created and added to this book')
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't create the character"))
    } finally {
      setSaving(false)
    }
  }

  return (
    <>
      <StoryLinkSections
        parent="book"
        seriesId={page.series.id}
        elements={page.elements}
        onSave={async (id, request) => setPage((await bookPageApi.saveElement(bookId, id, request)).data)}
        onRemove={async (id) => setPage((await bookPageApi.removeElement(bookId, id)).data)}
        extras={{
          CHARACTER: {
            candidatesVersion,
            actions: (
              <Button size="sm" variant="outline" onClick={() => setCreating(true)}>
                <Plus className="mr-1 h-4 w-4" aria-hidden="true" /> New character
              </Button>
            ),
          },
        }}
      />

      <Dialog open={creating} onOpenChange={(open) => !saving && setCreating(open)}>
        <DialogContent className="max-h-[90vh] max-w-2xl overflow-y-auto">
          <DialogHeader>
            <DialogTitle>New character</DialogTitle>
            <DialogDescription>They'll join {page.series.title} and be added to this book.</DialogDescription>
          </DialogHeader>
          {creating && (
            <CharacterForm
              defaultSeriesId={page.book.seriesId}
              isLoading={saving}
              onSubmit={createCharacter}
              onCancel={() => setCreating(false)}
            />
          )}
        </DialogContent>
      </Dialog>
    </>
  )
}
