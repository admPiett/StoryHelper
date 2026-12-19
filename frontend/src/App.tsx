import { BrowserRouter, Routes, Route } from 'react-router-dom'
import { Toaster } from '@/components/ui/sonner'
import { AppLayout } from '@/components/layout/AppLayout'
import { CharactersPage } from '@/pages/CharactersPage'
import { SeriesSelectionPage } from '@/pages/SeriesSelectionPage'
import { SeriesRoutePage } from '@/pages/SeriesRoutePage'
import { LocationPage } from '@/pages/LocationPage'
import { EventPage } from '@/pages/EventPage'
import { ObjectPage } from '@/pages/ObjectPage'
import { OrganizationPage } from '@/pages/OrganizationPage'
import { CalendarPage } from '@/pages/CalendarPage'
import { SeriesAboutPage } from '@/pages/SeriesAboutPage'
import { BookLayout } from '@/pages/book/BookLayout'
import { BookOverviewPage } from '@/pages/book/BookOverviewPage'
import { BookDetailsPage } from '@/pages/book/BookDetailsPage'
import { BookOutlinePage } from '@/pages/book/BookOutlinePage'
import { BookChaptersPage } from '@/pages/book/BookChaptersPage'
import { ChapterLayout } from '@/pages/chapter/ChapterLayout'
import { ChapterOverviewPage } from '@/pages/chapter/ChapterOverviewPage'
import { ChapterDetailsPage } from '@/pages/chapter/ChapterDetailsPage'
import { ChapterOutlinePage } from '@/pages/chapter/ChapterOutlinePage'
import { ChapterWritePage } from '@/pages/chapter/ChapterWritePage'

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<AppLayout />}>
          <Route path="/" element={<SeriesSelectionPage />} />
          <Route path="/series/:seriesId" element={<SeriesRoutePage />} />
          <Route path="/series/:seriesId/calendar" element={<CalendarPage />} />
          <Route path="/series/:seriesId/about" element={<SeriesAboutPage />} />
          <Route path="/book/:bookId" element={<BookLayout />}>
            <Route index element={<BookOverviewPage />} />
            <Route path="details" element={<BookDetailsPage />} />
            <Route path="outline" element={<BookOutlinePage />} />
            <Route path="chapters" element={<BookChaptersPage />} />
          </Route>
          <Route path="/chapter/:chapterId" element={<ChapterLayout />}>
            <Route index element={<ChapterOverviewPage />} />
            <Route path="details" element={<ChapterDetailsPage />} />
            <Route path="outline" element={<ChapterOutlinePage />} />
            <Route path="write" element={<ChapterWritePage />} />
          </Route>
          <Route path="/locations" element={<LocationPage />} />
          <Route path="/events" element={<EventPage />} />
          <Route path="/objects" element={<ObjectPage />} />
          <Route path="/organizations" element={<OrganizationPage />} />
          <Route path="/characters" element={<CharactersPage />} />
          <Route path="/characters/:characterId" element={<CharactersPage />} />
        </Route>
      </Routes>
      <Toaster richColors position="top-right" />
    </BrowserRouter>
  )
}

export default App
