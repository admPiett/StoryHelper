/**
 * The navigation panel lists series and books. Pages change those through the API,
 * so the API layer broadcasts this event after each successful series or book write
 * and the panel reloads.
 */
export const NAVIGATION_DATA_CHANGED = 'storyhelper:navigation-data-changed'

export function notifyNavigationDataChanged(): void {
  window.dispatchEvent(new Event(NAVIGATION_DATA_CHANGED))
}

/** True for a non-GET request to the series or books endpoints. */
export function isNavigationWrite(method?: string, url?: string): boolean {
  if (!method || method.toLowerCase() === 'get') {
    return false
  }
  return /^\/(series|books)(\/|\?|$)/.test(url ?? '')
}
