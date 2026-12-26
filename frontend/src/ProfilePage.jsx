import { useState } from 'react'
import Button from '@mui/material/Button'
import { ask } from './api.js'
import Band from './Band.jsx'
import ConnectApps from './ConnectApps.jsx'
import Field from './Field.jsx'
import LanguageChoice from './LanguageChoice.jsx'
import { Plate, rulesOf } from './Plate.jsx'
import { Link } from './router.jsx'
import Shell from './Shell.jsx'

const DIETS = [
  ['veg', 'Vegetarian', 'No meat, fish or egg'],
  ['eggetarian', 'Eggetarian', 'Vegetarian, and egg is fine'],
  ['jain', 'Jain', 'No onion, garlic or root vegetables'],
  ['nonveg', 'Non-veg', 'I eat everything'],
]
const ALLERGENS = [['peanut', 'Peanut'], ['tree_nut', 'Tree nuts'], ['dairy', 'Dairy'], ['gluten', 'Gluten'], ['egg', 'Egg'],
  ['soy', 'Soy'], ['shellfish', 'Shellfish']]
const CITIES = ['Bengaluru', 'Chennai', 'Delhi', 'Hyderabad', 'Mumbai', 'Pune']

/** The form keeps "something else" as text; the server gets one list of allergens. */
const toForm = (profile) => ({ ...profile, other: profile.unverified_allergens.join(', '), budget: String(profile.budget) })

export default function ProfilePage({ person, back, onChange, onSignOut }) {
  const [form, setForm] = useState(() => toForm(person.profile))
  const [message, setMessage] = useState({})

  const change = (values) => {
    setForm({ ...form, ...values })
    setMessage({})
  }
  const toggle = (allergen) =>
    change({
      allergens: form.allergens.includes(allergen)
        ? form.allergens.filter((one) => one !== allergen)
        : [...form.allergens, allergen],
    })

  async function save(event) {
    event.preventDefault()
    try {
      const saved = await ask('PUT', '/api/profile', {
        diet: form.diet,
        allergens: [...form.allergens, ...form.other.split(',')],
        city: form.city,
        budget: Number(form.budget),
        address: form.delivery_address,
      })
      onChange(saved)
      setForm(toForm(saved.profile))
      setMessage({ good: 'Saved. Your plate is up to date.' })
    } catch (refusal) {
      setMessage({ bad: refusal.message })
    }
  }

  const mine = { name: person.name, joined: person.joined, rules: rulesOf(form) }
  const plate = (
    <>
      <Plate {...mine} />
      <div className="bill"><p>These rules hold in this chat and in every app you connect.</p></div>
    </>
  )

  return (
    <Shell page="profile" person={person} onSignOut={onSignOut} plate={plate} band={<Band plate={mine} />}>
      <main className="stack wide">
        <div>
          <h1>What goes on your plate?</h1>
          <p className="lead">Whatever you pick here gets punched into the rim, and every dish is checked against it.</p>
        </div>
        <form className="stack roomy" onSubmit={save}>
          <fieldset>
            <legend>What do you eat?</legend>
            <div className="two">
              {DIETS.map(([value, name, note]) => (
                <label key={value} className="choice">
                  <input type="radio" name="diet" checked={form.diet === value} onChange={() => change({ diet: value })} />
                  <span><strong>{name}</strong><br /><span className="grey">{note}</span></span>
                </label>
              ))}
            </div>
          </fieldset>
          <fieldset>
            <legend>Any food allergies?</legend>
            <div className="row">
              {ALLERGENS.map(([value, name]) => (
                <button key={value} type="button" className="allergen" aria-pressed={form.allergens.includes(value)}
                  onClick={() => toggle(value)}>
                  {form.allergens.includes(value) ? 'No ' + name.toLowerCase() : name}
                </button>
              ))}
            </div>
            <Field label="Something else" placeholder="For example, mustard" value={form.other}
              onChange={(event) => change({ other: event.target.value })}
              help="Restaurants don’t list this one, so we’ll remind you to ask them." />
          </fieldset>
          <fieldset>
            <legend>Where should we deliver?</legend>
            <div className="address">
              <div className="field">
                <label htmlFor="city">City</label>
                <select id="city" value={form.city} onChange={(event) => change({ city: event.target.value, delivery_address: '' })}>
                  {CITIES.map((city) => <option key={city}>{city}</option>)}
                </select>
              </div>
              <Field label="Address" maxLength={300} value={form.delivery_address} placeholder={'City centre, ' + form.city}
                onChange={(event) => change({ delivery_address: event.target.value })} />
            </div>
            <div className="budget">
              <Field label="Usual budget for one order, in rupees" type="number" value={form.budget} minLength={1} required
                onChange={(event) => change({ budget: event.target.value })}
                help="We’ll tell you when an order goes above this." />
            </div>
          </fieldset>
          <div className="row">
            <Button type="submit" variant="contained" size="large">Save</Button>
            <span role="status">{message.good}</span>
            {back && <Link to={back} className="link">Back to the group order</Link>}
            {message.bad && <span role="alert" className="problem">{message.bad}</span>}
          </div>
        </form>
        <LanguageChoice language={person.language} onChange={onChange} />
        <ConnectApps />
      </main>
    </Shell>
  )
}
