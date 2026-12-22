// Match the homepage key only after the corresponding row has rendered.
function focusTask(row, { value, oldValue }) {
  if (value === oldValue) return
  if (!value || row.dataset.task !== value) {
    row.removeAttribute('aria-current')
    return
  }
  row.setAttribute('aria-current', 'true')
  requestAnimationFrame(() => {
    if (!row.isConnected || !row.hasAttribute('aria-current')) return
    row.focus({ preventScroll: true })
    row.scrollIntoView({ block: 'center' })
  })
}

export const vFocusTask = { mounted: focusTask, updated: focusTask }
