import { useEffect, useRef, useState } from 'react'
import Button from '@mui/material/Button'
import { ask } from './api.js'
import Band from './Band.jsx'
import { rupees } from './dishes.js'
import Field from './Field.jsx'
import { Icon, VegMark } from './Icons.jsx'
import { Plate, rulesOf, SmallPlate } from './Plate.jsx'
import { goTo, Link } from './router.jsx'
import Shell from './Shell.jsx'

const NAME = 'twiggy-name'

/** Why this person can't have a dish: their own rules in words, for the host's rules only that there is one. */
function whyNot(dish, host) {
  if (dish.blocked_reasons.length === 0) return dish.fits_host ? '' : `Not for ${host}`
  const [kind, value] = dish.blocked_reasons[0].split(':')
  return kind === 'DIET' ? 'Not your diet' : `Has ${value.replace('_', ' ')}`
}

/** "Ravi 2, Asha 1" */
export const partsOf = (line) =>
  line.parts.map((part) => (part.you ? 'you' : part.person) + (part.quantity > 1 ? ` ${part.quantity}` : '')).join(', ')

function Dish({ dish, host, busy, onWant }) {
  const no = whyNot(dish, host)
  return (
    <li className={no ? 'off' : undefined}>
      <SmallPlate dish={dish.name} />
      <span className="dish-name"><VegMark type={dish.veg_type} />{dish.name}</span>
      <span className="buy">
        <strong>{rupees(dish.price)}</strong>
        {no ? <span className="grey">{no}</span> : dish.yours > 0 ? (
          <span className="count">
            <button type="button" aria-label={`One ${dish.name} less`} disabled={busy} onClick={() => onWant(dish, dish.yours - 1)}>−</button>
            {dish.yours}
            <button type="button" aria-label={`One more ${dish.name}`} disabled={busy} onClick={() => onWant(dish, dish.yours + 1)}>+</button>
          </span>
        ) : (
          <Button variant="outlined" aria-label={'Add ' + dish.name} disabled={busy} onClick={() => onWant(dish, 1)}>Add</Button>
        )}
      </span>
    </li>
  )
}

/** What a friend sees behind the shared link: the menu, and the plate that everyone fills together. */
export default function GroupPage({ person, code, onSignOut }) {
  const [group, setGroup] = useState(null)
  const [name, setName] = useState(() => localStorage.getItem(NAME) ?? (person.kind === 'guest' ? '' : person.name.split(' ')[0]))
  const [problem, setProblem] = useState('')
  const [busy, setBusy] = useState(false)
  const changes = useRef(0) // an answer that was asked for before our own change is out of date
  const path = '/api/group-orders/' + code

  // the others add dishes too, so look again every 5 seconds while the page is in front
  useEffect(() => {
    async function load(isFirst) {
      if (document.hidden && !isFirst) return
      const before = changes.current
      try {
        const now = await ask('GET', path)
        if (changes.current === before) setGroup(now)
      } catch (refusal) {
        if (isFirst) setProblem(refusal.message) // later: the next try comes in 5 seconds
      }
    }
    load(true)
    const timer = setInterval(load, 5000)
    return () => clearInterval(timer)
  }, [path])

  async function want(dish, quantity) {
    if (!name.trim()) {
      setProblem('Type your name first, so everyone knows whose dish it is.')
      document.querySelector('.group .field input')?.focus()
      return
    }
    setBusy(true)
    changes.current++
    setProblem('')
    try {
      setGroup(await ask('PUT', `${path}/dishes/${dish.dish_id}`, { quantity, person: name.trim() }))
    } catch (refusal) {
      setProblem(refusal.message)
    }
    setBusy(false)
  }

  const items = group?.items ?? []
  const isOpen = group?.status === 'OPEN'
  const mine = { name: group?.host ?? 'Hello', items }
  const rules = rulesOf(person.profile).join(', ').toLowerCase()
  const unknown = person.profile.unverified_allergens.join(', ')
  const plate = (
    <>
      <Plate {...mine} />
      <section className="bill" aria-label="Together on the plate">
        <div className="title"><h2>Together on the plate</h2></div>
        {items.length === 0 ? <p className="grey">Nothing on it.</p> : (
          <div className="lines">
            {items.map((line) => (
              <div className="line" key={line.dish_id}>
                <span>{line.quantity} × {line.name}<br /><span className="grey">For {partsOf(line)}</span></span>
                <strong>{rupees(line.line_total)}</strong>
              </div>
            ))}
          </div>
        )}
        {items.length > 1 && <div className="line"><strong>Total</strong><strong>{rupees(group.total)}</strong></div>}
      </section>
    </>
  )

  let content = <p role="status">{problem || 'Opening the group order…'}</p>
  if (group && !isOpen) {
    content = (
      <>
        <h1>{group.status === 'ORDERED' ? `${group.host} has ordered` : 'This link is closed'}</h1>
        <p className="lead">
          {group.status === 'ORDERED' ? `The food from ${group.restaurant_name} goes to ${group.host}.` : `Ask ${group.host} for a new one.`}
        </p>
        <div><Button variant="contained" size="large" onClick={() => goTo('/')}>Order something yourself</Button></div>
      </>
    )
  } else if (group) {
    content = (
      <>
        <div>
          <h1>{group.you_are_host ? 'Your group order' : `Eat with ${group.host}`}</h1>
          <p className="lead">
            Pick from {group.restaurant_name}. {group.you_are_host ? 'You place the order in the chat.' : `${group.host} places the order, for one address.`}
          </p>
        </div>
        {!group.you_are_host && (
          <div className="narrow stack">
            <Field label="Your name" autoComplete="given-name" maxLength={60} value={name}
              onChange={(event) => { setName(event.target.value); localStorage.setItem(NAME, event.target.value) }} />
            <p>Your food rules: {rules}. <Link to="/profile" className="link">Change them</Link></p>
            {unknown && <p className="fact warning"><Icon name="warn" />We have no data on {unknown}. Ask the restaurant.</p>}
          </div>
        )}
        {problem && <p role="alert" className="problem">{problem}</p>}
        <div className="menu">
          <ul className="dishes">
            {group.menu.map((dish) => <Dish key={dish.dish_id} dish={dish} host={group.host} busy={busy} onWant={want} />)}
          </ul>
        </div>
      </>
    )
  }

  return (
    <Shell page="group" person={person} onSignOut={onSignOut} plate={plate}
      band={<Band plate={mine}>{items.length > 0 && <p className="bill"><strong>{rupees(group.total)}</strong><span className="grey">together</span></p>}</Band>}>
      <main className="stack">{content}</main>
    </Shell>
  )
}
