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

describe('mention navigation rendering', () => {
  it('renders character link pointing to characters route context', async () => {
    mentionApiMock.previewDescriptionRender.mockResolvedValue({
      data: [
        { type: 'MENTION_LINK', text: '{{Aria Vale}}', characterId: 42, href: '/characters/42' },
      ],
    })

    render(
      <MemoryRouter>
        <MentionText text="{{Aria Vale}}" sourceType="SERIES" sourceId={1} />
      </MemoryRouter>,
    )

    await waitFor(() => {
      const link = screen.getByRole('link')
      expect(link).toHaveAttribute('href', '/characters/42')
    })
  })
})
