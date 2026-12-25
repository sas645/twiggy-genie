import { useEffect, useState } from 'react'
import Button from '@mui/material/Button'
import { ask } from './api.js'
import ChatPage from './ChatPage.jsx'
import LoginPage from './LoginPage.jsx'
import ProfilePage from './ProfilePage.jsx'
import { goTo, usePath } from './router.jsx'

/** Asks who is signed in, then shows one of the three pages. */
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
    setPerson(newPerson)
    goTo(isFirstTime ? '/profile' : '/')
  }

  async function signOut() {
    await ask('POST', '/api/auth/logout').catch(() => {})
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
  if (!person) return <LoginPage onSignedIn={signedIn} />
  if (path === '/profile') return <ProfilePage person={person} onChange={setPerson} onSignOut={signOut} />
  return <ChatPage person={person} onSignOut={signOut} />
}
