import { render, screen, waitFor } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { MemoryRouter } from 'react-router-dom'
import { MentionText } from '@/components/MentionText'

const mentionApiMock = vi.hoisted(() => ({
  previewDescriptionRender: vi.fn(),
}))

vi.mock('@/lib/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/lib/api')>()
  return {
    ...actual,
    mentionApi: mentionApiMock,
  }
})

describe('mention rename stability rendering', () => {
  it('keeps character target href stable when mention display text changes', async () => {
    mentionApiMock.previewDescriptionRender
      .mockResolvedValueOnce({
        data: [
          { type: 'MENTION_LINK', text: '{{Old Name}}', characterId: 77, href: '/characters/77' },
        ],
      })
      .mockResolvedValueOnce({
        data: [
          { type: 'MENTION_LINK', text: '{{New Identity}}', characterId: 77, href: '/characters/77' },
        ],
      })

    const { rerender } = render(
      <MemoryRouter>
        <MentionText text="{{Old Name}}" sourceType="CHARACTER" sourceId={1} />
      </MemoryRouter>,
    )

    await waitFor(() => {
      expect(screen.getByRole('link')).toHaveAttribute('href', '/characters/77')
      expect(screen.getByRole('link')).toHaveTextContent('{{Old Name}}')
    })

    rerender(
      <MemoryRouter>
        <MentionText text="{{New Identity}}" sourceType="CHARACTER" sourceId={1} />
      </MemoryRouter>,
    )

    await waitFor(() => {
      expect(screen.getByRole('link')).toHaveAttribute('href', '/characters/77')
      expect(screen.getByRole('link')).toHaveTextContent('{{New Identity}}')
    })
  })
})
