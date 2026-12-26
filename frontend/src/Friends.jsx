import { useEffect, useState } from 'react'
import Button from '@mui/material/Button'
import { ask } from './api.js'
import { partsOf } from './GroupPage.jsx'

const mine = '/api/group-orders/mine'

/** Under the cart of the person who orders: make a link for friends, and see who put what on the plate. */
export default function Friends({ onChange }) {
  const [group, setGroup] = useState(null)
  const [message, setMessage] = useState('')
  const code = group?.code

  useEffect(() => {
    ask('GET', mine).then(setGroup).catch(() => {})
  }, [])

  // only while a link is open: friends may add something at any moment
  useEffect(() => {
    if (!code) return
    const timer = setInterval(() => {
      if (document.hidden) return
      ask('GET', mine).then(setGroup).catch(() => {})
      onChange()
    }, 5000)
    return () => clearInterval(timer)
  }, [code])

  async function share() {
    try {
      const made = await ask('POST', '/api/group-orders')
      setGroup(made)
      await copy(made)
    } catch (refusal) {
      setMessage(refusal.message)
    }
  }

  async function copy(shared) {
    const link = `${window.location.origin}/group/${shared.code}`
    try {
      await navigator.clipboard.writeText(link)
      setMessage('Link copied. Send it to your friends.')
    } catch {
      setMessage(link) // the browser didn't let us copy, so show it
    }
  }

  // the note has done its job after a while, then the names have the place for themselves
  useEffect(() => {
    if (!message.startsWith('Link copied')) return
    const timer = setTimeout(() => setMessage(''), 6000)
    return () => clearTimeout(timer)
  }, [message])

  async function stop() {
    await ask('DELETE', mine).catch(() => {})
    setGroup(null)
    setMessage('')
  }

  if (!group) {
    return (
      <div className="friends">
        <button type="button" className="link" onClick={share}>Order with friends</button>
        {message && <p className="problem">{message}</p>}
      </div>
    )
  }
  const shared = group.items.filter((line) => line.parts.some((part) => !part.you))
  return (
    <div className="friends">
      <div className="share">
        <Button variant="outlined" onClick={() => copy(group)}>Copy the link</Button>
        <button type="button" className="link" onClick={stop}>Close it</button>
      </div>
      <p className="grey" role="status">
        {message}
        {shared.map((line) => <span key={line.dish_id}>{line.name}: {partsOf(line)}</span>)}
        {!message && shared.length === 0 && 'Your friends can add dishes with this link.'}
      </p>
    </div>
  )
}
