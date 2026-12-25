/** One question to the server. A refusal becomes an Error with the server's own words, its code and its details. */
export async function ask(method, path, body) {
  const response = await fetch(path, {
    method,
    headers: body && { 'Content-Type': 'application/json' },
    body: body && JSON.stringify(body),
  })
  const text = await response.text()
  if (!response.ok) throw await refusal(response.status, text)
  return text ? JSON.parse(text) : null
}

/**
 * One chat turn. The server's answer stays open and grows; every block in it is one event, like
 *   event:text
 *   data:{"text":"Three good ones"}
 */
export async function chat(body, onEvent) {
  const response = await fetch('/api/chat', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  if (!response.ok) throw await refusal(response.status, await response.text())

  const reader = response.body.pipeThrough(new TextDecoderStream()).getReader()
  let waiting = ''
  for (;;) {
    const { done, value } = await reader.read()
    if (done) return
    const blocks = (waiting + value).split('\n\n')
    waiting = blocks.pop() // the last one may still be incomplete
    for (const block of blocks) {
      const lines = block.split('\n')
      const name = lines.find((line) => line.startsWith('event:'))?.slice(6)
      const data = lines.filter((line) => line.startsWith('data:')).map((line) => line.slice(5)).join('\n')
      if (name && data) onEvent(name, JSON.parse(data))
    }
  }
}

async function refusal(status, text) {
  let error = {}
  try {
    error = JSON.parse(text).error ?? {}
  } catch {
    // not our JSON, for example while the free server wakes up
  }
  return Object.assign(new Error(error.message ?? 'The kitchen didn’t answer. Try again in a minute.'), {
    status,
    code: error.code,
  })
}
