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

const DESCRIPTIONS = {
  characters: 'Who is in the book, and how big a part each plays. Edit a character or their relationships on their own page.',
  events: 'What happens in the book, is remembered, or is set up for later books. Mark key events to show them on the overview.',
  locations: 'Where the book takes place, and places that come up. Mark key locations to show them on the overview.',
  objects: "Things and animals in the book. An object stays here while one of the book's chapters has it. Mark key objects to show them on the overview.",
}

/** The book's characters, events and locations, and how each features in it. */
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
      setPage((await bookPageApi.saveLink(bookId, 'characters', created.id, { role: 'MAJOR' })).data)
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
        parentNoun="book"
        seriesId={page.series.id}
        characters={page.characters}
        events={page.events}
        locations={page.locations}
        objects={page.objects}
        descriptions={DESCRIPTIONS}
        onSave={async (kind, id, request) => setPage((await bookPageApi.saveLink(bookId, kind, id, request)).data)}
        onRemove={async (kind, id) => setPage((await bookPageApi.removeLink(bookId, kind, id)).data)}
        characterCandidatesVersion={candidatesVersion}
        characterActions={
          <Button size="sm" variant="outline" onClick={() => setCreating(true)}>
            <Plus className="mr-1 h-4 w-4" aria-hidden="true" /> New character
          </Button>
        }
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
