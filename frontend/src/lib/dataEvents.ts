/**
 * Anything that keeps elements, such as the elements shown mentions link to, needs to know when one
 * may have been deleted. The API layer broadcasts this event after each successful delete.
 */
export const DATA_DELETED = 'storyhelper:data-deleted'

export function notifyDataDeleted(): void {
  window.dispatchEvent(new Event(DATA_DELETED))
}
