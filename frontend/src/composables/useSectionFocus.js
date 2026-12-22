import { onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'

// Wait for the first data load. A later live refresh must not steal focus.
export function useSectionFocus(ids, ready, fallback) {
  const route = useRoute()
  onMounted(() => {
    let visited = ''
    watch(
      [() => route.hash, ready],
      ([hash, available], previous, onCleanup) => {
        if (previous[0] !== hash) visited = ''
        const id = hash.slice(1)
        if (!available || visited === hash || !ids.includes(id)) return
        const frame = requestAnimationFrame(() => {
          const target =
            document.getElementById(id) || (fallback && document.getElementById(fallback))
          if (!target) return
          visited = hash
          target.focus({ preventScroll: true })
          target.scrollIntoView({ block: 'start' })
        })
        onCleanup(() => cancelAnimationFrame(frame))
      },
      { immediate: true, flush: 'post' }
    )
  })
}
