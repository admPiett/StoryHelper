import { BrowserRouter, Routes, Route } from 'react-router-dom'
import { Toaster } from '@/components/ui/sonner'
import { AppLayout } from '@/components/layout/AppLayout'
import { CharactersPage } from '@/pages/CharactersPage'
import { SeriesSelectionPage } from '@/pages/SeriesSelectionPage'
import { SeriesRoutePage } from '@/pages/SeriesRoutePage'
import { BookPage } from '@/pages/BookPage'
import { LocationPage } from '@/pages/LocationPage'
import { EventPage } from '@/pages/EventPage'

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<AppLayout />}>
          <Route path="/" element={<SeriesSelectionPage />} />
          <Route path="/series/:seriesId" element={<SeriesRoutePage />} />
          <Route path="/book/:bookId" element={<BookPage />} />
          <Route path="/locations" element={<LocationPage />} />
          <Route path="/events" element={<EventPage />} />
          <Route path="/characters" element={<CharactersPage />} />
          <Route path="/characters/:characterId" element={<CharactersPage />} />
        </Route>
      </Routes>
      <Toaster richColors position="top-right" />
    </BrowserRouter>
  )
}

export default App
