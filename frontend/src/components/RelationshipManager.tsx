import { useState } from 'react'
import { toast } from 'sonner'
import { Plus, Trash2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from '@/components/ui/alert-dialog'
import type { Character, RelationshipDetail } from '@/lib/api'
import { characterApi } from '@/lib/api'

const RELATIONSHIP_TYPES = [
  'parent of',
  'child of',
  'father of',
  'mother of',
  'son of',
  'daughter of',
  'sibling of',
  'brother of',
  'sister of',
  'married to',
  'spouse of',
  'partner of',
  'friend of',
  'enemy of',
  'mentor of',
  'apprentice of',
  'employer of',
  'employee of',
  'ally of',
  'rival of',
]

interface Props {
  character: Character
  allCharacters: Character[]
  onUpdated: (updated: Character) => void
}

export function RelationshipManager({ character, allCharacters, onUpdated }: Props) {
  const [targetId, setTargetId] = useState<string>('')
  const [relationshipType, setRelationshipType] = useState<string>('')
  const [customType, setCustomType] = useState<string>('')
  const [isAdding, setIsAdding] = useState(false)

  const availableCharacters = allCharacters.filter((c) => c.id !== character.id)
  const effectiveType = relationshipType === '__custom__' ? customType : relationshipType

  const handleAdd = async () => {
    if (!targetId || !effectiveType.trim()) {
      toast.error('Please select a character and relationship type')
      return
    }
    setIsAdding(true)
    try {
      const { data } = await characterApi.addRelationship(character.id, {
        targetCharacterId: Number(targetId),
        relationshipType: effectiveType.trim(),
      })
      onUpdated(data)
      setTargetId('')
      setRelationshipType('')
      setCustomType('')
      toast.success('Relationship added')
    } catch {
      toast.error('Failed to add relationship')
    } finally {
      setIsAdding(false)
    }
  }

  const handleRemove = async (rel: RelationshipDetail) => {
    try {
      await characterApi.removeRelationship(rel.relationshipId)
      onUpdated({
        ...character,
        relationships: character.relationships.filter(
          (r) => r.relationshipId !== rel.relationshipId,
        ),
      })
      toast.success('Relationship removed')
    } catch {
      toast.error('Failed to remove relationship')
    }
  }

  return (
    <div className="space-y-4">
      <h3 className="text-sm font-semibold text-muted-foreground uppercase tracking-wide">
        Relationships
      </h3>

      {character.relationships.length === 0 ? (
        <p className="text-sm text-muted-foreground italic">No relationships defined yet.</p>
      ) : (
        <div className="flex flex-wrap gap-2">
          {character.relationships.map((rel) => (
            <div
              key={rel.relationshipId}
              className="flex items-center gap-1 bg-secondary rounded-full pl-3 pr-1 py-1"
            >
              <span className="text-sm">
                <span className="text-muted-foreground">{rel.relationshipType}:</span>{' '}
                <span className="font-medium">{rel.relatedCharacterName}</span>
              </span>
              <AlertDialog>
                <AlertDialogTrigger asChild>
                  <Button variant="ghost" size="icon" className="h-5 w-5 rounded-full">
                    <Trash2 className="h-3 w-3 text-muted-foreground" />
                  </Button>
                </AlertDialogTrigger>
                <AlertDialogContent>
                  <AlertDialogHeader>
                    <AlertDialogTitle>Remove Relationship</AlertDialogTitle>
                    <AlertDialogDescription>
                      Remove the "{rel.relationshipType}" relationship with{' '}
                      {rel.relatedCharacterName}?
                    </AlertDialogDescription>
                  </AlertDialogHeader>
                  <AlertDialogFooter>
                    <AlertDialogCancel>Cancel</AlertDialogCancel>
                    <AlertDialogAction onClick={() => handleRemove(rel)}>Remove</AlertDialogAction>
                  </AlertDialogFooter>
                </AlertDialogContent>
              </AlertDialog>
            </div>
          ))}
        </div>
      )}

      <div className="border rounded-lg p-4 space-y-3 bg-muted/30">
        <p className="text-sm font-medium">Add Relationship</p>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
          <div className="space-y-1">
            <Label className="text-xs">Character</Label>
            <Select value={targetId} onValueChange={setTargetId}>
              <SelectTrigger>
                <SelectValue placeholder="Select character..." />
              </SelectTrigger>
              <SelectContent>
                {availableCharacters.map((c) => (
                  <SelectItem key={c.id} value={String(c.id)}>
                    {[c.title, c.firstName, c.middleName, c.lastName]
                      .filter(Boolean)
                      .join(' ')}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          <div className="space-y-1">
            <Label className="text-xs">Relationship Type</Label>
            <Select value={relationshipType} onValueChange={setRelationshipType}>
              <SelectTrigger>
                <SelectValue placeholder="Select type..." />
              </SelectTrigger>
              <SelectContent>
                {RELATIONSHIP_TYPES.map((t) => (
                  <SelectItem key={t} value={t}>
                    {t}
                  </SelectItem>
                ))}
                <SelectItem value="__custom__">Custom...</SelectItem>
              </SelectContent>
            </Select>
          </div>
        </div>
        {relationshipType === '__custom__' && (
          <div className="space-y-1">
            <Label className="text-xs">Custom Type</Label>
            <Input
              placeholder="e.g. guardian of"
              value={customType}
              onChange={(e) => setCustomType(e.target.value)}
            />
          </div>
        )}
        <Button size="sm" onClick={handleAdd} disabled={isAdding} className="w-full md:w-auto">
          <Plus className="h-4 w-4 mr-1" />
          {isAdding ? 'Adding...' : 'Add Relationship'}
        </Button>
      </div>
    </div>
  )
}
