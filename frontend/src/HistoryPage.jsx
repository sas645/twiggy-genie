import { useEffect, useState } from 'react'
import Button from '@mui/material/Button'
import { ask } from './api.js'
import Band from './Band.jsx'
import { Plate, rulesOf } from './Plate.jsx'
import { goTo } from './router.jsx'
import Shell from './Shell.jsx'

const DAY = new Intl.DateTimeFormat('en-IN', { day: 'numeric', month: 'short' })
const TIME = new Intl.DateTimeFormat('en-IN', { hour: 'numeric', minute: '2-digit' })

/** "Today, 9:24 pm" or "24 Dec, 9:24 pm" */
function when(startedAt) {
  const date = new Date(startedAt)
  const isToday = date.toDateString() === new Date().toDateString()
  return `${isToday ? 'Today' : DAY.format(date)}, ${TIME.format(date)}`
}

/** The person's earlier chats. A click opens one, and they can go on where they stopped. */
export default function HistoryPage({ person, genie, onSignOut }) {
  const [chats, setChats] = useState(null) // null: not loaded yet
  const [problem, setProblem] = useState('')

  useEffect(() => {
    ask('GET', '/api/conversations').then(setChats).catch((refusal) => setProblem(refusal.message))
  }, [])

  async function open(id) {
    setProblem('')
    try {
      await genie.open(id)
      goTo('/')
    } catch (refusal) {
      setProblem(refusal.message)
    }
  }

  const mine = { name: person.name, joined: person.joined, rules: rulesOf(person.profile) }
  const plate = (
    <>
      <Plate {...mine} />
      <div className="bill"><p>Prices and times in an old chat are from that day. Genie checks them again before you order.</p></div>
    </>
  )

  return (
    <Shell page="history" person={person} onSignOut={onSignOut} plate={plate} band={<Band plate={mine} />}>
      <main className="stack wide">
        <h1>Your chats</h1>
        {problem && <p role="alert" className="problem">{problem}</p>}
        {!chats && !problem && <p className="grey" role="status">Looking for your chats…</p>}
        {chats?.length === 0 && (
          <>
            <p className="lead">No chats yet. Tell Genie what you’re hungry for, and you’ll find it here again.</p>
            <div><Button variant="contained" onClick={() => goTo('/')}>Start a chat</Button></div>
          </>
        )}
        {chats?.length > 0 && (
          <ul className="chats">
            {chats.map((chat) => (
              <li key={chat.conversation_id}>
                <button type="button" disabled={genie.busy} onClick={() => open(chat.conversation_id)}>
                  <strong>{chat.title}</strong>
                  <span className="grey">{when(chat.started_at)}</span>
                </button>
              </li>
            ))}
          </ul>
        )}
      </main>
    </Shell>
  )
}
