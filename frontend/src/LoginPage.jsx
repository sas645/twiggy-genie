import { useState } from 'react'
import Button from '@mui/material/Button'
import { ask } from './api.js'
import Field from './Field.jsx'
import { Plate } from './Plate.jsx'
import Shell from './Shell.jsx'

export default function LoginPage({ onSignedIn }) {
  const [isNew, setIsNew] = useState(true)
  const [form, setForm] = useState({ name: '', email: '', password: '' })
  const [problem, setProblem] = useState('')
  const [busy, setBusy] = useState(false)

  async function enter(path, body, isFirstTime) {
    setBusy(true)
    setProblem('')
    try {
      onSignedIn(await ask('POST', path, body), isFirstTime)
    } catch (refusal) {
      setProblem(refusal.message)
      setBusy(false)
    }
  }

  function submit(event) {
    event.preventDefault()
    const { name, email, password } = form
    if (isNew) enter('/api/auth/signup', { name, email, password }, true)
    else enter('/api/auth/login', { email, password }, false)
  }

  const field = (key) => ({ value: form[key], onChange: (event) => setForm({ ...form, [key]: event.target.value }) })
  const plate = (
    <>
      <Plate name={(isNew && form.name.trim()) || 'Hello'} />
      <div className="bill">
        <p>At home, your steel plate has your name on it. Here it has your food rules on it too.</p>
      </div>
    </>
  )

  return (
    <Shell page="login" plate={plate}>
      <main>
        <form className="stack narrow" onSubmit={submit}>
          <h1>{isNew ? 'Get your own plate' : 'Welcome back'}</h1>
          <p className="lead">
            {isNew ? 'Tell Genie what you can’t eat. It never lands on your plate.' : 'Your plate is where you left it.'}
          </p>
          {isNew && <Field label="Name" autoComplete="given-name" required maxLength={60} {...field('name')} />}
          <Field label="Email" type="email" autoComplete="email" required {...field('email')} />
          <Field label="Password" type="password" required minLength={isNew ? 8 : undefined}
            autoComplete={isNew ? 'new-password' : 'current-password'} help={isNew ? 'At least 8 characters' : ''}
            {...field('password')} />
          {problem && <p role="alert" className="problem">{problem}</p>}
          <Button type="submit" variant="contained" size="large" disabled={busy}>{isNew ? 'Create account' : 'Log in'}</Button>
          <p>
            {isNew ? 'Already have a plate? ' : 'New here? '}
            <button type="button" className="link" onClick={() => { setIsNew(!isNew); setProblem('') }}>
              {isNew ? 'Log in' : 'Create an account'}
            </button>
          </p>
          <div className="guest">
            <Button variant="outlined" disabled={busy} onClick={() => enter('/api/auth/guest', undefined, false)}>
              Try it as a guest
            </Button>
            <span className="grey">You get a fresh plate to play with. No email needed.</span>
          </div>
        </form>
      </main>
    </Shell>
  )
}
