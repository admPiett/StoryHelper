import { BrowserRouter, Routes, Route } from 'react-router-dom'
import { Toaster } from '@/components/ui/sonner'
import { CharactersPage } from '@/pages/CharactersPage'
import { SeriesSelectionPage } from '@/pages/SeriesSelectionPage'
import { SeriesRoutePage } from '@/pages/SeriesRoutePage'
import { BookPage } from '@/pages/BookPage'

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<SeriesSelectionPage />} />
        <Route path="/series/:seriesId" element={<SeriesRoutePage />} />
        <Route path="/book/:bookId" element={<BookPage />} />
        <Route path="/characters" element={<CharactersPage />} />
        <Route path="/characters/:characterId" element={<CharactersPage />} />
      </Routes>
      <Toaster richColors position="top-right" />
    </BrowserRouter>
  )
}

export default App
