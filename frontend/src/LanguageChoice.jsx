import { useState } from 'react'
import { ask } from './api.js'

const LANGUAGES = [
  ['english', 'English', '“Shall I place the order?”'],
  ['hinglish', 'Hinglish', '“Order place kar doon?”'],
]

/** How Genie talks. One tap saves it, and the next answer already uses it. */
export default function LanguageChoice({ language, onChange }) {
  const [message, setMessage] = useState({})

  async function choose(value) {
    try {
      onChange(await ask('PUT', '/api/profile/language', { language: value }))
      setMessage({ good: value === 'hinglish' ? 'Theek hai, ab Genie Hinglish mein baat karegi.' : 'Genie speaks English now.' })
    } catch (refusal) {
      setMessage({ bad: refusal.message })
    }
  }

  return (
    <fieldset>
      <legend>Which language should Genie speak?</legend>
      <div className="two">
        {LANGUAGES.map(([value, name, example]) => (
          <label key={value} className="choice">
            <input type="radio" name="language" checked={language === value} onChange={() => choose(value)} />
            <span><strong>{name}</strong><br /><span className="grey">{example}</span></span>
          </label>
        ))}
      </div>
      <p className="grey" role="status">{message.good ?? 'You can always write in either one. The page itself stays in English.'}</p>
      {message.bad && <p role="alert" className="problem">{message.bad}</p>}
    </fieldset>
  )
}
