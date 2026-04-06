import { useState } from 'react'
import { toast } from 'sonner'
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import { CharacterForm } from '@/components/CharacterForm'
import type { Character, CharacterRequest } from '@/lib/api'
import { characterApi, extractApiError } from '@/lib/api'

interface CharacterEditDialogProps {
  open: boolean
  character?: Character
  onOpenChange: (open: boolean) => void
  onSaved: (updated: Character) => void
}

export function CharacterEditDialog({
  open,
  character,
  onOpenChange,
  onSaved,
}: CharacterEditDialogProps) {
  const [isSaving, setIsSaving] = useState(false)

  const handleSubmit = async (request: CharacterRequest) => {
    if (!character) return
    setIsSaving(true)
    try {
      const { data: updated } = await characterApi.update(character.id, {
        ...request,
        seriesId: character.seriesId,
      })
      onSaved(updated)
      onOpenChange(false)
      toast.success('Character updated')
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to update character'))
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-2xl max-h-[90vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle>Edit Character</DialogTitle>
        </DialogHeader>
        {character && (
          <CharacterForm
            character={character}
            isLoading={isSaving}
            onSubmit={handleSubmit}
            onCancel={() => onOpenChange(false)}
          />
        )}
      </DialogContent>
    </Dialog>
  )
}
