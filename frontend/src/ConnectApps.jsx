import { useState } from 'react'
import Button from '@mui/material/Button'
import { ask } from './api.js'

const address = window.location.origin + '/mcp'

const APPS = {
  'Claude Desktop': ['Open Settings, Developer, Edit config, and paste this:', (key) => JSON.stringify({
    mcpServers: { twiggy: {
      command: 'npx',
      args: ['-y', 'mcp-remote', address, '--no-oauth', '--header', 'Authorization:${AUTH_HEADER}'],
      env: { AUTH_HEADER: 'Bearer ' + key },
    } },
  }, null, 2)],
  Cursor: ['Paste this into .cursor/mcp.json:', (key) => JSON.stringify({
    mcpServers: { twiggy: { url: address, headers: { Authorization: 'Bearer ' + key } } },
  }, null, 2)],
  'Claude Code': ['Run this once in your terminal:', (key) =>
    `claude mcp add --transport http twiggy ${address} --header "Authorization: Bearer ${key}"`],
}

/** A key for Claude, Cursor and other assistants, and the text to paste there. */
export default function ConnectApps() {
  const [key, setKey] = useState('')
  const [app, setApp] = useState('Claude Desktop')
  const [message, setMessage] = useState('')

  async function newKey() {
    try {
      setKey((await ask('POST', '/api/tokens')).token)
      setMessage('Anyone with this key can order as you, so don’t share it. We can’t show it again. An older key has ended.')
    } catch (refusal) {
      setMessage(refusal.message)
    }
  }

  async function copy(text) {
    await navigator.clipboard.writeText(text)
    setMessage('Copied.')
  }

  const [how, code] = APPS[app]
  return (
    <section className="stack connect" aria-labelledby="connect">
      <div>
        <h2 id="connect">Order from Claude or Cursor</h2>
        <p>Connect once, then ask for food right there. Your food rules come along.</p>
      </div>
      <div className="row">
        <Button variant="outlined" onClick={newKey}>{key ? 'Make a new key' : 'Make a key'}</Button>
        {key && <code className="key">{key}</code>}
        {key && <Button variant="outlined" onClick={() => copy(key)}>Copy key</Button>}
      </div>
      <p role="status" className="grey">{message}</p>
      <div role="group" aria-label="Which app?" className="tabs">
        {Object.keys(APPS).map((name) => (
          <button key={name} type="button" aria-pressed={name === app} onClick={() => setApp(name)}>{name}</button>
        ))}
      </div>
      <p>{how}</p>
      <pre>{code(key || 'YOUR_KEY')}</pre>
      <div><Button variant="outlined" onClick={() => copy(code(key || 'YOUR_KEY'))}>Copy</Button></div>
    </section>
  )
}
