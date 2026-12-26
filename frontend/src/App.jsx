import { useEffect, useRef, useState } from 'react'
import Button from '@mui/material/Button'
import { ask } from './api.js'
import ChatPage from './ChatPage.jsx'
import GroupPage from './GroupPage.jsx'
import HistoryPage from './HistoryPage.jsx'
import LoginPage from './LoginPage.jsx'
import ProfilePage from './ProfilePage.jsx'
import { goTo, usePath } from './router.jsx'
import { forgetChat, useChat } from './useChat.js'

const GROUP = '/group/' // then comes the code of a shared link

/** Keeps the chat while the person goes from page to page. */
function SignedIn({ person, path, onChange, onSignOut }) {
  const genie = useChat()
  const lastGroup = useRef(null) // the way back for a friend who first sets their food rules
  if (path.startsWith(GROUP)) {
    lastGroup.current = path
    return <GroupPage key={path} person={person} code={path.slice(GROUP.length)} onSignOut={onSignOut} />
  }
  if (path === '/profile') return <ProfilePage person={person} back={lastGroup.current} onChange={onChange} onSignOut={onSignOut} />
  if (path === '/history') return <HistoryPage person={person} genie={genie} onSignOut={onSignOut} />
  return <ChatPage person={person} genie={genie} onSignOut={onSignOut} />
}

/** Asks who is signed in, then shows one of the five pages. */
export default function App() {
  const path = usePath()
  const [person, setPerson] = useState(undefined) // undefined: we don't know yet, null: nobody
  const [asleep, setAsleep] = useState(false)

  async function whoIsThere() {
    setAsleep(false)
    try {
      setPerson(await ask('GET', '/api/profile'))
    } catch (refusal) {
      if (refusal.status === 401) setPerson(null)
      else setAsleep(true)
    }
  }

  useEffect(() => {
    whoIsThere()
  }, [])

  function signedIn(newPerson, isFirstTime) {
    forgetChat()
    setPerson(newPerson)
    if (!path.startsWith(GROUP)) goTo(isFirstTime ? '/profile' : '/')
  }

  async function signOut() {
    await ask('POST', '/api/auth/logout').catch(() => {})
    forgetChat()
    setPerson(null)
    goTo('/login')
  }

  if (person === undefined) {
    return (
      <main className="waiting" role="status">
        <p className="brand">twiggy</p>
        <p>{asleep ? 'The kitchen didn’t answer. It can take a minute to wake up.' : 'Checking if the kitchen is awake…'}</p>
        {asleep && <Button variant="contained" onClick={whoIsThere}>Try again</Button>}
      </main>
    )
  }
  if (!person) return <LoginPage isInvited={path.startsWith(GROUP)} onSignedIn={signedIn} />
  return <SignedIn person={person} path={path} onChange={setPerson} onSignOut={signOut} />
}
