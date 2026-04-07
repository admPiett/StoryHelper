import { useForm } from 'react-hook-form'
import { useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { CharacterMentionInput } from '@/components/CharacterMentionInput'
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import {
  extractApiError,
  mentionApi,
  type Character,
  type CharacterRequest,
  type SeriesNavigationInfo,
} from '@/lib/api'

// Keep age as a plain string in the form and convert on submit to avoid Zod inference issues
const schema = z
  .object({
    seriesIdStr: z.string().optional(),
    firstName:  z.string().optional(),
    middleName: z.string().optional(),
    lastName:   z.string().optional(),
    title:      z.string().optional(),
    ageStr:     z.string().optional(),
    biography:  z.string().optional(),
    height:     z.string().optional(),
    weight:     z.string().optional(),
    gender:     z.string().optional(),
    eyeColor:   z.string().optional(),
    hairColor:  z.string().optional(),
  })
  .refine(
    (d) => (d.firstName?.trim() ?? '') !== '' || (d.lastName?.trim() ?? '') !== '',
    { message: 'At least a first name or last name is required', path: ['firstName'] },
  )

type FormValues = z.infer<typeof schema>

interface Props {
  character?: Character
  seriesOptions?: SeriesNavigationInfo[]
  defaultSeriesId?: number
  onSubmit: (data: CharacterRequest) => Promise<void> | void
  onCancel: () => void
  isLoading?: boolean
}

export function CharacterForm({
  character,
  seriesOptions = [],
  defaultSeriesId,
  onSubmit,
  onCancel,
  isLoading,
}: Props) {
  const [mentionError, setMentionError] = useState<string | null>(null)

  const {
    register,
    handleSubmit,
    setValue,
    watch,
    formState: { errors },
  } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      seriesIdStr: character?.seriesId != null
        ? String(character.seriesId)
        : defaultSeriesId != null
          ? String(defaultSeriesId)
          : '',
      firstName:  character?.firstName  ?? '',
      middleName: character?.middleName ?? '',
      lastName:   character?.lastName   ?? '',
      title:      character?.title      ?? '',
      ageStr:     character?.age != null ? String(character.age) : '',
      biography:  character?.biography  ?? '',
      height:     character?.height     ?? '',
      weight:     character?.weight     ?? '',
      gender:     character?.gender     ?? '',
      eyeColor:   character?.eyeColor   ?? '',
      hairColor:  character?.hairColor  ?? '',
    },
  })

  const handleFormSubmit = async (values: FormValues) => {
    const ageNum =
      values.ageStr && values.ageStr.trim() !== ''
        ? parseInt(values.ageStr, 10)
        : undefined

    const selectedSeriesId = character?.seriesId
      ?? defaultSeriesId
      ?? (values.seriesIdStr ? Number(values.seriesIdStr) : undefined)

    if (!selectedSeriesId) {
      return
    }

    const normalizedBiography = values.biography?.trim()
    setMentionError(null)

    if (normalizedBiography) {
      try {
        await mentionApi.resolveDescriptionMentions({
          sourceType: 'CHARACTER',
          sourceId: character?.id ?? 0,
          description: normalizedBiography,
        })
      } catch (err) {
        setMentionError(extractApiError(err, 'Biography mentions could not be resolved'))
        return
      }
    }

    await onSubmit({
      seriesId: selectedSeriesId,
      firstName:  values.firstName  || undefined,
      middleName: values.middleName || undefined,
      lastName:   values.lastName   || undefined,
      title:      values.title      || undefined,
      age:        ageNum,
      biography:  normalizedBiography || undefined,
      height:     values.height     || undefined,
      weight:     values.weight     || undefined,
      gender:     values.gender     || undefined,
      eyeColor:   values.eyeColor   || undefined,
      hairColor:  values.hairColor  || undefined,
    })
  }

  return (
    <form onSubmit={handleSubmit(handleFormSubmit)} className="space-y-4">
      {!character && (
        <div className="space-y-1">
          <Label htmlFor="seriesIdStr">Series</Label>
          <Select
            value={watch('seriesIdStr') || ''}
            onValueChange={(v) => setValue('seriesIdStr', v)}
            disabled={defaultSeriesId != null}
          >
            <SelectTrigger id="seriesIdStr">
              <SelectValue placeholder="Select series" />
            </SelectTrigger>
            <SelectContent>
              {seriesOptions.map((s) => (
                <SelectItem key={s.seriesId} value={String(s.seriesId)}>{s.title}</SelectItem>
              ))}
            </SelectContent>
          </Select>
          {!watch('seriesIdStr') && (
            <p className="text-sm text-destructive">Series selection is required</p>
          )}
        </div>
      )}

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div className="space-y-1">
          <Label htmlFor="title">Title</Label>
          <Input id="title" placeholder="e.g. Lord, Lady, Sir" {...register('title')} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="firstName">First Name</Label>
          <Input id="firstName" placeholder="First name" {...register('firstName')} />
          {errors.firstName && (
            <p className="text-sm text-destructive">{errors.firstName.message}</p>
          )}
        </div>
        <div className="space-y-1">
          <Label htmlFor="middleName">Middle Name</Label>
          <Input id="middleName" placeholder="Middle name" {...register('middleName')} />
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div className="space-y-1">
          <Label htmlFor="lastName">Last Name</Label>
          <Input id="lastName" placeholder="Last name" {...register('lastName')} />
        </div>        <div className="space-y-1">
          <Label htmlFor="ageStr">Age</Label>
          <Input id="ageStr" type="number" min={0} placeholder="Age" {...register('ageStr')} />
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div className="space-y-1">
          <Label htmlFor="gender">Gender</Label>
          <Select
            defaultValue={character?.gender ?? ''}
            onValueChange={(v) => setValue('gender', v)}
          >
            <SelectTrigger id="gender">
              <SelectValue placeholder="Select gender" />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="Male">Male</SelectItem>
              <SelectItem value="Female">Female</SelectItem>
              <SelectItem value="Non-binary">Non-binary</SelectItem>
              <SelectItem value="Other">Other</SelectItem>
              <SelectItem value="Unknown">Unknown</SelectItem>
            </SelectContent>
          </Select>
        </div>
        <div className="space-y-1">
          <Label htmlFor="height">Height</Label>
          <Input id="height" placeholder='e.g. 6&apos;2"' {...register('height')} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="weight">Weight</Label>
          <Input id="weight" placeholder="e.g. 180 lbs" {...register('weight')} />
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div className="space-y-1">
          <Label htmlFor="eyeColor">Eye Color</Label>
          <Input id="eyeColor" placeholder="e.g. Blue, Brown" {...register('eyeColor')} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="hairColor">Hair Color</Label>
          <Input id="hairColor" placeholder="e.g. Black, Blonde" {...register('hairColor')} />
        </div>
      </div>

      <div className="space-y-1">
        <Label htmlFor="biography">Biography</Label>
        <CharacterMentionInput
          id="biography"
          value={watch('biography') ?? ''}
          onChange={(next) => setValue('biography', next, { shouldDirty: true })}
          sourceType="CHARACTER"
          sourceId={character?.id}
          placeholder="Character background and history..."
          className="min-h-[120px]"
        />
      </div>

      {mentionError && <p className="text-sm text-destructive">{mentionError}</p>}

      <div className="flex justify-end gap-2 pt-2">
        <Button type="button" variant="outline" onClick={onCancel}>
          Cancel
        </Button>
        <Button type="submit" disabled={isLoading}>
          {isLoading ? 'Saving...' : character ? 'Update Character' : 'Create Character'}
        </Button>
      </div>
    </form>
  )
}
