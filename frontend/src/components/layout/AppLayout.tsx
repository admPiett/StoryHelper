import { useCallback, useEffect, useState } from 'react'
import { Outlet } from 'react-router-dom'
import { AppSidebar } from '@/components/layout/AppSidebar'

export const SIDEBAR_COLLAPSED_KEY = 'storyhelper.sidebarCollapsed'

/** The saved choice if there is one; otherwise start collapsed on narrow screens. */
function readInitialCollapsed(): boolean {
  try {
    const stored = window.localStorage.getItem(SIDEBAR_COLLAPSED_KEY)
    if (stored !== null) return stored === 'true'
  } catch {
    // Storage can be unavailable (private mode, blocked cookies); fall through to the default.
  }
  return typeof window.matchMedia === 'function' && window.matchMedia('(max-width: 767px)').matches
}

/** Shell for every page: the collapsible navigation panel on the left, the page on the right. */
export function AppLayout() {
  const [collapsed, setCollapsed] = useState(readInitialCollapsed)
  const toggle = useCallback(() => setCollapsed((value) => !value), [])

  useEffect(() => {
    try {
      window.localStorage.setItem(SIDEBAR_COLLAPSED_KEY, String(collapsed))
    } catch {
      // Not saving the choice is fine.
    }
  }, [collapsed])

  // Ctrl+B (Cmd+B on macOS) toggles the panel.
  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      if ((event.ctrlKey || event.metaKey) && !event.altKey && !event.shiftKey && event.key.toLowerCase() === 'b') {
        event.preventDefault()
        toggle()
      }
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [toggle])

  return (
    <div className="flex min-h-screen bg-background">
      <AppSidebar collapsed={collapsed} onToggle={toggle} />
      <div className="min-w-0 flex-1">
        <Outlet />
      </div>
    </div>
  )
}
