import type { Character } from '@/lib/api'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardFooter, CardHeader, CardTitle } from '@/components/ui/card'
import { Separator } from '@/components/ui/separator'
import { Pencil, Trash2, User } from 'lucide-react'
import { MentionText } from '@/components/MentionText'
import { buildCharacterDisplayName } from '@/lib/characters'

interface Props {
  character: Character
  onEdit: (character: Character) => void
  onDelete: (character: Character) => void
  onManageRelationships: (character: Character) => void
  onView: (character: Character) => void
}

export function CharacterCard({ character, onEdit, onDelete, onManageRelationships, onView }: Props) {
  const openDetail = () => {
    onView(character)
  }

  return (
    <Card
      className="flex flex-col hover:shadow-md transition-shadow cursor-pointer"
      onClick={openDetail}
    >
      <CardHeader className="pb-2">
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2">
            <div className="h-10 w-10 rounded-full bg-primary/10 flex items-center justify-center shrink-0">
              <User className="h-5 w-5 text-primary" />
            </div>
            <div>
              <CardTitle className="text-base leading-tight">
                {buildCharacterDisplayName(character)}
              </CardTitle>
              {character.age !== undefined && (
                <p className="text-xs text-muted-foreground">Age {character.age}</p>
              )}
            </div>
          </div>
          {character.gender && (
            <Badge variant="secondary" className="shrink-0 text-xs">
              {character.gender}
            </Badge>
          )}
        </div>
      </CardHeader>

      <CardContent className="flex-1 space-y-2 pb-2">
        {(character.eyeColor || character.hairColor) && (
          <div className="flex gap-3 text-xs text-muted-foreground">
            {character.eyeColor && <span>👁 {character.eyeColor}</span>}
            {character.hairColor && <span>💇 {character.hairColor}</span>}
          </div>
        )}
        <MentionText
          text={character.biography}
          sourceType="CHARACTER"
          sourceId={character.id}
          className="text-sm text-muted-foreground line-clamp-2"
        />
        {character.relationships.length > 0 && (
          <div className="flex flex-wrap gap-1 pt-1">
            {character.relationships.slice(0, 3).map((rel) => (
              <Badge key={rel.relationshipId} variant="outline" className="text-xs">
                {rel.relationshipType}: {rel.relatedCharacterName}
              </Badge>
            ))}
            {character.relationships.length > 3 && (
              <Badge variant="outline" className="text-xs">
                +{character.relationships.length - 3} more
              </Badge>
            )}
          </div>
        )}
      </CardContent>

      <Separator />
      <CardFooter className="pt-2 pb-2 flex justify-end gap-1">
        <Button
          variant="ghost"
          size="sm"
          onClick={(e) => {
            e.stopPropagation()
            openDetail()
          }}
        >
          View
        </Button>
        <Button
          variant="ghost"
          size="sm"
          onClick={(e) => {
            e.stopPropagation()
            onManageRelationships(character)
          }}
        >
          Relationships
        </Button>
        <Button
          variant="ghost"
          size="sm"
          onClick={(e) => {
            e.stopPropagation()
            onEdit(character)
          }}
        >
          <Pencil className="h-4 w-4 mr-1" />
          Edit
        </Button>
        <Button
          variant="ghost"
          size="sm"
          className="text-destructive hover:text-destructive"
          onClick={(e) => {
            e.stopPropagation()
            onDelete(character)
          }}
        >
          <Trash2 className="h-4 w-4 mr-1" />
          Delete
        </Button>
      </CardFooter>
    </Card>
  )
}
