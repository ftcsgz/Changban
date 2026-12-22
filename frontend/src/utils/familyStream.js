const kinds = new Set(['checkin', 'help', 'message', 'reminder', 'binding'])

// The API emits one compact JSON data line per event. HTTP chunks need not end on
// a line boundary, and several notifications can arrive in a single chunk.
export function familyDecoder(receive) {
  const decoder = new TextDecoder()
  let buffer = ''
  let data = []
  let length = 0
  return (bytes) => {
    buffer += decoder.decode(bytes, { stream: true })
    const lines = buffer.split('\n')
    buffer = lines.pop()
    if (buffer.length > 16384) throw new Error('实时事件过长')
    for (const raw of lines) {
      const line = raw.replace(/\r$/, '')
      if (line.startsWith('data:')) {
        length += line.length
        if (length > 16384) throw new Error('实时事件过长')
        data.push(line.slice(5).trimStart())
      } else if (line === '' && data.length) {
        const event = JSON.parse(data.join('\n'))
        data = []
        length = 0
        if (
          event?.type === 'ready' ||
          event?.type === 'inbox' ||
          (kinds.has(event?.type) && Number.isSafeInteger(event.elderId) && event.elderId > 0)
        )
          receive(event)
      }
    }
  }
}

export async function readFamilyStream(url, token, signal, { event, heartbeat, expired }) {
  const response = await fetch(url, {
    method: 'GET',
    headers: { Authorization: 'Bearer ' + token, Accept: 'text/event-stream' },
    signal,
    cache: 'no-store',
    redirect: 'error'
  })
  if (response.status === 401) {
    expired()
    return
  }
  if (
    !response.ok ||
    !response.body ||
    !/^text\/event-stream\b/i.test(response.headers.get('content-type') || '')
  ) {
    throw new Error('实时连接不可用')
  }
  const reader = response.body.getReader()
  const decode = familyDecoder(event)
  try {
    while (!signal.aborted) {
      const { done, value } = await reader.read()
      if (done || signal.aborted) break
      heartbeat()
      decode(value)
    }
  } finally {
    reader.releaseLock()
  }
}
