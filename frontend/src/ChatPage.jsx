import { useEffect, useState } from 'react'
import Band from './Band.jsx'
import CartCard from './CartCard.jsx'
import ChatTurn from './ChatTurn.jsx'
import { rupees } from './dishes.js'
import { Icon } from './Icons.jsx'
import { Plate, ruleOf, rulesOf, SmallPlate } from './Plate.jsx'
import Shell from './Shell.jsx'
import { useVoice } from './useVoice.js'
import Welcome from './Welcome.jsx'

const IDEAS = [
  ['Dinner for 4 under ₹1,200, one is Jain', 'Veg Thali'],
  ['Something spicy under ₹300, in 30 minutes', 'Mysore Masala Dosa'],
  ['Kuch meetha chahiye, 150 ke andar', 'Gulab Jamun'],
  ['Dinner for the team: 8 dosas', 'Masala Dosa'],
]
const DIET_WORDS = { veg: 'vegetarian', jain: 'Jain', eggetarian: 'vegetarian with egg', nonveg: 'you eat everything' }

export default function ChatPage({ person, genie, onSignOut }) {
  const { turns, cart, card, order, busy, say, press } = genie
  const [text, setText] = useState('')
  const [cartOpen, setCartOpen] = useState(false) // only matters on a phone
  const [knowsYou, setKnowsYou] = useState(false) // has orders or chats from before
  const voice = useVoice(setText)
  const { profile } = person

  // the food rules may have changed on the other page
  useEffect(() => {
    genie.loadCart()
  }, [])

  function submit(event) {
    event.preventDefault()
    if (!text.trim() || busy) return
    if (voice.listening) voice.toggle()
    say(text.trim())
    setText('')
  }

  const inCart = cart?.items ?? []
  const items = inCart.length ? inCart : order && order.status !== 'CANCELLED' ? order.items : []
  const refused = turns.at(-1)?.steps.find((step) => step.end?.details?.reasons)?.end.details.reasons[0]
  const onPlate = { name: person.name, joined: person.joined, rules: rulesOf(profile), items, hit: refused && ruleOf(refused) }
  const never = profile.allergens.map((allergen) => allergen.replace('_', ' ')).join(' or ')
  const isNew = turns.length === 0

  const plate = (
    <>
      <button type="button" className="back" onClick={() => setCartOpen(false)}>Back to the chat</button>
      <Plate {...onPlate} />
      <CartCard cart={cart} card={card} order={order} address={profile.delivery_address} busy={busy} onCancel={genie.cancelOrder}
        onFriend={() => busy || genie.loadCart()}
        onQuantity={(line, quantity) =>
          press(quantity ? `Make it ${quantity} ${line.name}` : `Take ${line.name} off`,
            { type: 'set_quantity', dish_id: line.dish_id, quantity })}
        onReview={() => press('Check my order', { type: 'review' })}
        onPlace={() => press('Yes, place it', { type: 'confirm', confirmation_id: card.confirmation_id })}
        onBack={() => say('no')} />
    </>
  )
  const band = (
    <Band plate={onPlate}>
      {items.length > 0 ? (
        <button type="button" className="bill" onClick={() => setCartOpen(true)}>
          <strong>{rupees(inCart.length ? cart.total : order.total)}</strong>
          <span className="link">{inCart.length ? 'View cart' : 'View order'}</span>
        </button>
      ) : !isNew && <p className="bill grey">Nothing on it yet</p>}
    </Band>
  )

  return (
    <Shell page="chat" person={person} onSignOut={onSignOut} plate={plate} band={band} open={cartOpen}
      extra={!isNew && <button type="button" onClick={genie.startAgain} disabled={busy}>New chat</button>}>
      <main className="talk" aria-live="polite">
        <div>
          {isNew ? (
            <div className="hello">
              <h1>Hungry, {person.name.split(' ')[0]}?</h1>
              <Welcome genie={genie} onPast={setKnowsYou}>
                <p className="lead">
                  Tell me a dish, a price or how fast you need it. I know the rest: {DIET_WORDS[profile.diet]}
                  {never && `, and never any ${never}`}.
                </p>
              </Welcome>
              <div className="two">
                {IDEAS.slice(0, knowsYou ? 2 : 4).map(([idea, dish]) => (
                  <button key={idea} type="button" className="idea" onClick={() => say(idea)}>
                    {idea}
                    <SmallPlate dish={dish} />
                  </button>
                ))}
              </div>
            </div>
          ) : (
            <div className="turns">
              {turns.map((turn, i) => (
                <ChatTurn key={i} turn={turn} city={profile.city} onPlate={inCart} busy={busy} isLast={i === turns.length - 1}
                  press={press} say={say} />
              ))}
            </div>
          )}
        </div>
      </main>
      <form className="box" onSubmit={submit}>
        <label htmlFor="message" className="hidden">Message</label>
        <input id="message" autoComplete="off" maxLength={500} value={text} onChange={(event) => setText(event.target.value)}
          placeholder={voice.listening ? 'Listening…' : card ? 'Reply yes, or say what to change' : 'What are you in the mood for?'} />
        {voice.canListen && (
          <button type="button" className="mic" aria-label="Speak" aria-pressed={voice.listening} onClick={voice.toggle}>
            <Icon name="mic" size={21} />
          </button>
        )}
        <button type="submit" aria-label="Send" disabled={busy}><Icon name="up" size={21} /></button>
      </form>
    </Shell>
  )
}
