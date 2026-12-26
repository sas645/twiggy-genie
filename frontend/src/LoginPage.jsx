import { useState } from 'react'
import Button from '@mui/material/Button'
import { ask } from './api.js'
import Band from './Band.jsx'
import Field from './Field.jsx'
import { Icon } from './Icons.jsx'
import { Plate } from './Plate.jsx'
import Shell from './Shell.jsx'

export default function LoginPage({ isInvited, onSignedIn }) {
  const [isNew, setIsNew] = useState(true)
  const [form, setForm] = useState({ name: '', email: '', password: '' })
  const [problem, setProblem] = useState('')
  const [busy, setBusy] = useState(false)
  const [shown, setShown] = useState(false)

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
  const eye = (
    <button type="button" className="eye" aria-label={shown ? 'Hide password' : 'Show password'}
      title={shown ? 'Hide password' : 'Show password'} onClick={() => setShown(!shown)}>
      <Icon key={shown} name={shown ? 'eye' : 'eyeShut'} size={24} />
    </button>
  )
  const name = (isNew && form.name.trim()) || 'Hello'
  const plate = (
    <>
      <Plate name={name} />
      <div className="bill">
        <p>At home, your steel plate has your name on it. Here it has your food rules on it too.</p>
      </div>
    </>
  )

  return (
    <Shell page="login" plate={plate} band={<Band plate={{ name }} />}>
      <main>
        <form className="stack narrow" onSubmit={submit}>
          <h1>{isNew ? 'Get your own plate' : 'Welcome back'}</h1>
          <p className="lead">
            {isInvited ? 'A friend is sharing an order with you. The quickest way in: try it as a guest, below.'
              : isNew ? 'Tell Genie what you can’t eat. It never lands on your plate.' : 'Your plate is where you left it.'}
          </p>
          <div className={isNew ? 'who' : undefined}>
            {isNew && <Field label="Name" autoComplete="given-name" required maxLength={60} {...field('name')} />}
            <Field label="Email" type="email" autoComplete="email" required {...field('email')} />
          </div>
          <Field label="Password" type={shown ? 'text' : 'password'} endAdornment={eye} required minLength={isNew ? 8 : undefined}
            autoComplete={isNew ? 'new-password' : 'current-password'} placeholder={isNew ? 'At least 8 characters' : ''}
            {...field('password')} />
          {problem && <p role="alert" className="problem">{problem}</p>}
          <div className="row enter">
            <Button type="submit" variant="contained" size="large" disabled={busy}>{isNew ? 'Create account' : 'Log in'}</Button>
            <p>
              {isNew ? 'Already have a plate? ' : 'New here? '}
              <button type="button" className="link" onClick={() => { setIsNew(!isNew); setProblem(''); setShown(false) }}>
                {isNew ? 'Log in' : 'Create an account'}
              </button>
            </p>
          </div>
          <div className="guest">
            <Button variant="outlined" disabled={busy} onClick={() => enter('/api/auth/guest', undefined, false)}>
              Try it as a guest
            </Button>
            <span className="grey">A fresh plate to play with. No email needed.</span>
          </div>
        </form>
      </main>
    </Shell>
  )
}
