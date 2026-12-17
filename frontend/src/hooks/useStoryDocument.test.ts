import { act, renderHook, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { AUTOSAVE_DELAY_MS, useStoryDocument } from '@/hooks/useStoryDocument'

const apiMock = vi.hoisted(() => ({
  documentApi: {
    getDraft: vi.fn(),
    saveDraft: vi.fn(),
    getVersions: vi.fn(),
    saveVersion: vi.fn(),
    restoreVersion: vi.fn(),
  },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: (_: unknown, fallback: string) => fallback }))

describe('useStoryDocument', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.documentApi.getDraft.mockResolvedValue({
      data: { kind: 'TEXT', content: '<p>Start</p>', wordCount: 1, updatedAt: '2026-12-17T10:00:00' },
    })
    apiMock.documentApi.getVersions.mockResolvedValue({ data: [] })
    apiMock.documentApi.saveDraft.mockImplementation(async (_owner: string, _id: number, _kind: string, content: string) => ({
      data: { kind: 'TEXT', content, wordCount: 1, updatedAt: '2026-12-17T10:05:00' },
    }))
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('saves the draft a moment after typing stops, without making a version', async () => {
    const { result } = renderHook(() => useStoryDocument('chapters', 7, 'text'))
    await waitFor(() => expect(result.current.status).toBe('saved'))
    expect(result.current.content).toBe('<p>Start</p>')
    expect(result.current.revision).toBe(1)

    vi.useFakeTimers()
    act(() => result.current.setContent('<p>Start again</p>'))
    act(() => result.current.setContent('<p>Start again, slowly</p>'))
    expect(result.current.status).toBe('unsaved')
    expect(apiMock.documentApi.saveDraft).not.toHaveBeenCalled()

    await act(async () => {
      await vi.advanceTimersByTimeAsync(AUTOSAVE_DELAY_MS)
    })
    expect(apiMock.documentApi.saveDraft).toHaveBeenCalledTimes(1)
    expect(apiMock.documentApi.saveDraft).toHaveBeenCalledWith('chapters', 7, 'text', '<p>Start again, slowly</p>')
    expect(result.current.status).toBe('saved')
    expect(apiMock.documentApi.saveVersion).not.toHaveBeenCalled()
    // Typing doesn't remount the editor.
    expect(result.current.revision).toBe(1)
  })

  it('saves a version of the latest content only when asked', async () => {
    apiMock.documentApi.saveVersion.mockResolvedValue({
      data: { id: 3, versionNumber: 1, label: 'First draft', wordCount: 2, createdAt: '2026-12-17T10:06:00' },
    })
    const { result } = renderHook(() => useStoryDocument('chapters', 7, 'text'))
    await waitFor(() => expect(result.current.status).toBe('saved'))

    act(() => result.current.setContent('<p>Draft one</p>'))
    apiMock.documentApi.getVersions.mockResolvedValue({
      data: [{ id: 3, versionNumber: 1, label: 'First draft', wordCount: 2, createdAt: '2026-12-17T10:06:00' }],
    })
    await act(async () => {
      await result.current.saveVersion('  First draft ')
    })

    expect(apiMock.documentApi.saveVersion).toHaveBeenCalledWith('chapters', 7, 'text', '<p>Draft one</p>', 'First draft')
    expect(result.current.versions).toHaveLength(1)
    expect(result.current.status).toBe('saved')
    // The pending autosave was folded into the version.
    expect(apiMock.documentApi.saveDraft).not.toHaveBeenCalled()
  })

  it('restoring a version replaces the draft and remounts the editor', async () => {
    apiMock.documentApi.restoreVersion.mockResolvedValue({
      data: { kind: 'TEXT', content: '<p>Old</p>', wordCount: 1, updatedAt: '2026-12-17T11:00:00' },
    })
    const { result } = renderHook(() => useStoryDocument('chapters', 7, 'text'))
    await waitFor(() => expect(result.current.status).toBe('saved'))

    await act(async () => {
      await result.current.restoreVersion(3)
    })
    expect(apiMock.documentApi.restoreVersion).toHaveBeenCalledWith('chapters', 7, 'text', 3)
    expect(result.current.content).toBe('<p>Old</p>')
    expect(result.current.revision).toBe(2)
  })

  it('reports a failed save and keeps the changes', async () => {
    apiMock.documentApi.saveDraft.mockRejectedValue(new Error('offline'))
    const { result } = renderHook(() => useStoryDocument('chapters', 7, 'text'))
    await waitFor(() => expect(result.current.status).toBe('saved'))

    act(() => result.current.setContent('<p>Unsent</p>'))
    await act(async () => {
      await result.current.save().catch(() => undefined)
    })
    expect(result.current.status).toBe('error')
    expect(result.current.error).toBe("Couldn't save your changes")
    expect(result.current.content).toBe('<p>Unsent</p>')
  })
})
