import { useCallback, useEffect, useRef, useState } from 'react'
import type { DocumentKind, DocumentOwner, DocumentVersionSummary } from '@/lib/api'
import { documentApi, extractApiError } from '@/lib/api'

export type SaveStatus = 'loading' | 'saved' | 'unsaved' | 'saving' | 'error'

export const AUTOSAVE_DELAY_MS = 1200

/**
 * A chapter's outline or text, or a book's outline: the working draft, saved automatically a moment after each change,
 * and its versions, which are only created by saveVersion.
 *
 * `revision` changes whenever the draft is replaced from outside the editor (first load, restore), so
 * editors can remount with the new content instead of syncing every keystroke back in.
 */
export function useStoryDocument(owner: DocumentOwner, ownerId: number, kind: DocumentKind) {
  const [content, setContentState] = useState<string | null>(null)
  const [status, setStatus] = useState<SaveStatus>('loading')
  const [error, setError] = useState<string | null>(null)
  const [savedAt, setSavedAt] = useState<string | null>(null)
  const [revision, setRevision] = useState(0)
  const [versions, setVersions] = useState<DocumentVersionSummary[]>([])

  const latest = useRef<string | null>(null)
  const saved = useRef<string | null>(null)
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null)
  const inFlight = useRef<Promise<void> | null>(null)

  const loadVersions = useCallback(async () => {
    const { data } = await documentApi
.getVersions(owner, ownerId, kind)
    setVersions(data)
  }, [owner, ownerId, kind])

  useEffect(() => {
    let cancelled = false
    Promise.all([documentApi
.getDraft(owner, ownerId, kind), documentApi
.getVersions(owner, ownerId, kind)])
      .then(([draft, list]) => {
        if (cancelled) return
        latest.current = draft.data.content
        saved.current = draft.data.content
        setContentState(draft.data.content)
        setSavedAt(draft.data.updatedAt ?? null)
        setVersions(list.data)
        setStatus('saved')
        setRevision((r) => r + 1)
      })
      .catch((err) => {
        if (cancelled) return
        setError(extractApiError(err, `Couldn't load this ${owner === 'books' ? 'book' : 'chapter'}'s ${kind}`))
        setStatus('error')
      })
    return () => {
      cancelled = true
    }
  }, [owner, ownerId, kind])

  /** Save the latest content if it differs from what the server has; resolves when done. */
  const save = useCallback(async (): Promise<void> => {
    if (timer.current) {
      clearTimeout(timer.current)
      timer.current = null
    }
    if (inFlight.current) await inFlight.current
    const toSave = latest.current
    if (toSave === null || toSave === saved.current) return

    setStatus('saving')
    const request = documentApi
.saveDraft(owner, ownerId, kind, toSave)
      .then(({ data }) => {
        saved.current = toSave
        setSavedAt(data.updatedAt ?? null)
        setError(null)
        setStatus(latest.current === toSave ? 'saved' : 'unsaved')
      })
      .catch((err) => {
        setError(extractApiError(err, "Couldn't save your changes"))
        setStatus('error')
        throw err
      })
      .finally(() => {
        inFlight.current = null
      })
    inFlight.current = request.catch(() => undefined)
    await request
    // Changes typed while that save was running get their own save.
    if (latest.current !== saved.current) scheduleSave()
    // eslint-disable-next-line react-hooks/exhaustive-deps -- scheduleSave is stable and declared below
  }, [owner, ownerId, kind])

  const scheduleSave = useCallback(() => {
    if (timer.current) clearTimeout(timer.current)
    timer.current = setTimeout(() => {
      void save().catch(() => undefined)
    }, AUTOSAVE_DELAY_MS)
  }, [save])

  const setContent = useCallback(
    (value: string) => {
      latest.current = value
      setContentState(value)
      if (value === saved.current) {
        setStatus('saved')
        return
      }
      setStatus('unsaved')
      scheduleSave()
    },
    [scheduleSave],
  )

  /** Saves the current content as the draft and as a new version. */
  const saveVersion = useCallback(
    async (label?: string) => {
      if (timer.current) {
        clearTimeout(timer.current)
        timer.current = null
      }
      if (inFlight.current) await inFlight.current
      const toSave = latest.current ?? ''
      setStatus('saving')
      try {
        const { data } = await documentApi
.saveVersion(owner, ownerId, kind, toSave, label?.trim() || undefined)
        saved.current = toSave
        setSavedAt(data.createdAt)
        setStatus(latest.current === toSave ? 'saved' : 'unsaved')
        await loadVersions()
        return data
      } catch (err) {
        setStatus(latest.current === saved.current ? 'saved' : 'unsaved')
        throw err
      }
    },
    [owner, ownerId, kind, loadVersions],
  )

  /** Replaces the draft with a saved version. */
  const restoreVersion = useCallback(
    async (versionId: number) => {
      if (timer.current) {
        clearTimeout(timer.current)
        timer.current = null
      }
      if (inFlight.current) await inFlight.current
      const { data } = await documentApi
.restoreVersion(owner, ownerId, kind, versionId)
      latest.current = data.content
      saved.current = data.content
      setContentState(data.content)
      setSavedAt(data.updatedAt ?? null)
      setStatus('saved')
      setRevision((r) => r + 1)
    },
    [owner, ownerId, kind],
  )

  // Leaving the page: save anything pending, and warn before closing the tab with unsaved changes.
  useEffect(() => {
    const warn = (event: BeforeUnloadEvent) => {
      if (latest.current !== saved.current) {
        event.preventDefault()
      }
    }
    window.addEventListener('beforeunload', warn)
    return () => {
      window.removeEventListener('beforeunload', warn)
      if (latest.current !== null && latest.current !== saved.current) {
        void save().catch(() => undefined)
      }
    }
  }, [save])

  /** Reads one saved version in full. */
  const getVersion = useCallback(
    async (versionId: number) => (await documentApi.getVersion(owner, ownerId, kind, versionId)).data,
    [owner, ownerId, kind],
  )

  return {
    kind,
    content,
    setContent,
    status,
    error,
    savedAt,
    revision,
    versions,
    save,
    saveVersion,
    restoreVersion,
    getVersion,
  }
}

export type StoryDocumentState = ReturnType<typeof useStoryDocument>
