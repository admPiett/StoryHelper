import { act, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { typeInto } from '@/test/editorInput'
import { SeriesAboutPage } from '@/pages/SeriesAboutPage'

vi.mock('sonner', () => ({ toast: { error: vi.fn(), success: vi.fn() } }))

const apiMock = vi.hoisted(() => ({
  seriesApi: { getDetails: vi.fn(), update: vi.fn() },
  mentionApi: { getSuggestions: vi.fn(), resolveDescriptionMentions: vi.fn(), previewRender: vi.fn(), render: vi.fn() },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: (_err: unknown, fallback: string) => fallback }))

// Mentions render as plain text here; MentionText's own tests cover links.
vi.mock('@/components/MentionText', () => ({
  MentionText: ({ text }: { text?: string }) => <p>{text}</p>,
}))

const lotr = {
  id: 1,
  title: 'The Lord of the Rings',
  description: 'An epic fantasy trilogy.',
  setting: null,
  createdAt: '',
  updatedAt: '',
}

function renderPage() {
  render(
    <MemoryRouter initialEntries={['/series/1/about']}>
      <Routes>
        <Route path="/series/:seriesId/about" element={<SeriesAboutPage />} />
      </Routes>
    </MemoryRouter>,
  )
}

describe('SeriesAboutPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.seriesApi.getDetails.mockResolvedValue({ data: lotr })
    apiMock.mentionApi.resolveDescriptionMentions.mockResolvedValue({ data: [] })
    apiMock.mentionApi.getSuggestions.mockResolvedValue({ data: [] })
  })

  it('shows the description and setting, and edits them', async () => {
    const user = userEvent.setup()
    apiMock.seriesApi.update.mockImplementation(async (_id: number, request: object) => ({ data: { ...lotr, ...request } }))
    renderPage()

    expect(await screen.findByRole('heading', { name: 'The Lord of the Rings', level: 1 })).toBeInTheDocument()
    expect(screen.getByText('An epic fantasy trilogy.')).toBeInTheDocument()
    expect(screen.getByText(/No setting yet/)).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Edit' }))
    expect(screen.getByLabelText('Title')).toHaveValue('The Lord of the Rings')
    const settingField = screen.getByLabelText('Setting')
    await user.click(settingField)
    act(() => typeInto(settingField, 'Middle-earth at the end of the Third Age.'))
    await user.click(screen.getByRole('button', { name: 'Save changes' }))

    expect(apiMock.mentionApi.resolveDescriptionMentions).toHaveBeenCalledWith(
      expect.objectContaining({ sourceType: 'SERIES_SETTING', sourceId: 1 }),
    )
    expect(apiMock.seriesApi.update).toHaveBeenCalledWith(1, {
      title: 'The Lord of the Rings',
      description: 'An epic fantasy trilogy.',
      setting: 'Middle-earth at the end of the Third Age.',
    })
    const setting = await screen.findByRole('region', { name: 'Setting' })
    expect(within(setting).getByText('Middle-earth at the end of the Third Age.')).toBeInTheDocument()
  })

  it("keeps the form open when a mention in the setting doesn't match anything", async () => {
    const user = userEvent.setup()
    apiMock.mentionApi.resolveDescriptionMentions.mockImplementation(async ({ sourceType }: { sourceType: string }) => {
      if (sourceType === 'SERIES_SETTING') throw new Error('no match')
      return { data: [] }
    })
    renderPage()

    await user.click(await screen.findByRole('button', { name: 'Edit' }))
    const settingField = screen.getByLabelText('Setting')
    await user.click(settingField)
    act(() => typeInto(settingField, 'Ruled by {{Nobody}}'))
    await user.click(screen.getByRole('button', { name: 'Save changes' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Setting mentions could not be resolved')
    expect(apiMock.seriesApi.update).not.toHaveBeenCalled()
  })
})
