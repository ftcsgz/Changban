import { inject, provide, onMounted, onScopeDispose, ref } from 'vue'
import { useRouter } from 'vue-router'
import { readFamilyStream } from '@/utils/familyStream'
import { clearSession } from '@/utils/storagePrefs'
import { message } from '@/utils/feedback'

import { dayKey } from '@/utils/day'

const currentDay = Symbol('current-day')
export function useCurrentDay() {
  return inject(currentDay, () => ref(dayKey()), true)
}

const channel = Symbol('family-events')
const endpoint =
  (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/+$/, '') + '/family/events'

// One authenticated stream per signed-in tab. Views subscribe for their own lifetime.
export function useFamilyEvents(types, handler) {
  const listeners = inject(channel, null)
  if (!listeners) return
  const listen = (event) => {
    if (types.includes(event.type)) return handler(event)
  }
  listeners.add(listen)
  onScopeDispose(() => listeners.delete(listen))
}

export function provideFamilyEvents() {
  const router = useRouter()
  const token = localStorage.getItem('authToken')
  const listeners = new Set()
  provide(channel, listeners)
  const today = ref(dayKey())
  provide(currentDay, today)
  function refreshDate() {
    const date = dayKey()
    if (date === today.value || !current()) return
    today.value = date
    deliver({ type: 'sync', elderId: null, actorId: null, dayChanged: true })
  }
  const state = ref('connecting')
  const started = ref(false)
  let stopped = false,
    paused = false
  let connection = null
  let retry, watchdog, fallback, firstLoad
  let failures = 0
  let lastReceived = 0
  const current = () => !stopped && token && token === localStorage.getItem('authToken')
  function deliver(event) {
    if (!current()) return
    for (const listen of [...listeners]) {
      try {
        Promise.resolve(listen(event)).catch(() => scheduleRecovery())
      } catch {
        scheduleRecovery()
      }
    }
  }
  const sync = () => deliver({ type: 'sync', elderId: null, actorId: null })
  let recoveryTimer,
    lastRecovery = 0,
    recoveryWait = 0
  function scheduleRecovery() {
    if (!current() || recoveryTimer || state.value !== 'live') return
    recoveryWait = Date.now() - lastRecovery < 20000 ? Math.min(30000, recoveryWait * 2) : 3000
    recoveryTimer = setTimeout(() => {
      recoveryTimer = null
      lastRecovery = Date.now()
      if (navigator.onLine && !paused && state.value === 'live') sync()
    }, recoveryWait)
  }
  function close() {
    clearTimeout(retry)
    clearTimeout(watchdog)
    connection?.abort()
    connection = null
  }
  function retryLater() {
    if (!current() || paused) return
    state.value = 'retrying'
    started.value = true
    if (!navigator.onLine) return
    const wait = Math.min(15000, 750 * 2 ** Math.min(failures++, 5))
    retry = setTimeout(connect, wait + Math.random() * 350)
  }
  async function connect() {
    close()
    if (!current() || paused) return
    if (!navigator.onLine) {
      retryLater()
      return
    }
    const controller = new AbortController()
    connection = controller
    const valid = () => connection === controller && current() && !controller.signal.aborted
    let ready = false
    function heartbeat() {
      if (!valid()) return
      lastReceived = Date.now()
      clearTimeout(watchdog)
      watchdog = setTimeout(() => controller.abort(), ready ? 48000 : 10000)
    }
    heartbeat()
    try {
      await readFamilyStream(endpoint, token, controller.signal, {
        heartbeat,
        expired() {
          if (!valid()) return
          close()
          clearSession()
          message.warning('登录已过期，请重新登录')
          router.replace({ path: '/login', query: { expired: '1' } })
        },
        event(event) {
          if (!valid()) return
          if (event.type === 'ready') {
            ready = true
            failures = 0
            heartbeat()
            state.value = 'live'
            // When the original snapshot was fetched before this stream came up,
            // re-read authoritative state to close the disconnect window.
            if (started.value) sync()
            started.value = true
          } else if (ready) deliver(event)
        }
      })
    } catch {
      // EOF, stale sockets and temporary failures use the same recovery path.
    } finally {
      if (connection === controller) {
        close()
        retryLater()
      }
    }
  }
  function offline() {
    close()
    retryLater()
  }
  function online() {
    if (!connection) connect()
  }
  function hide() {
    paused = true
    close()
  }
  function show(event) {
    if (!event.persisted) return
    paused = false
    refreshDate()
    connect()
  }
  function resume() {
    if (document.hidden || paused || !current()) return
    refreshDate()
    if (!connection || Date.now() - lastReceived > 48000) connect()
  }
  onMounted(() => {
    // On a working server start the first reads after "ready" to avoid missing
    // an update between the initial GETs and the subscription. Never block offline.
    firstLoad = setTimeout(() => {
      started.value = true
    }, 950)
    window.addEventListener('focus', refreshDate)
    fallback = setInterval(() => {
      refreshDate()
      if (!document.hidden && !paused && state.value !== 'live' && navigator.onLine) sync()
    }, 12000)
    window.addEventListener('changban:sync-missed', scheduleRecovery)
    window.addEventListener('online', online)
    window.addEventListener('offline', offline)
    window.addEventListener('pagehide', hide)
    window.addEventListener('pageshow', show)
    document.addEventListener('visibilitychange', resume)
    connect()
  })
  onScopeDispose(() => {
    stopped = true
    close()
    clearTimeout(firstLoad)
    clearTimeout(recoveryTimer)
    clearInterval(fallback)
    window.removeEventListener('focus', refreshDate)
    listeners.clear()
    window.removeEventListener('changban:sync-missed', scheduleRecovery)
    window.removeEventListener('online', online)
    window.removeEventListener('offline', offline)
    window.removeEventListener('pagehide', hide)
    window.removeEventListener('pageshow', show)
    document.removeEventListener('visibilitychange', resume)
  })
  return { state, started }
}
