/**
 * jsdom lacks a few DOM APIs that Radix Select calls when it opens.
 * Import this from tests that open a Select.
 */
if (!Element.prototype.hasPointerCapture) {
  Element.prototype.hasPointerCapture = () => false
  Element.prototype.releasePointerCapture = () => {}
}
if (!Element.prototype.scrollIntoView) {
  Element.prototype.scrollIntoView = () => {}
}

export {}
