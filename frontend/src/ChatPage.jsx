import { useEffect, useRef, useState } from 'react'
import { ask, chat } from './api.js'
import CartCard from './CartCard.jsx'
import ChatTurn from './ChatTurn.jsx'
import { rupees } from './dishes.js'
import { Icon } from './Icons.jsx'
import { Plate, ruleOf, rulesOf, SmallPlate } from './Plate.jsx'
import Shell from './Shell.jsx'

const IDEAS = [
  ['Something spicy under ₹300, in 30 minutes', 'Mysore Masala Dosa'],
  ['Kuch meetha chahiye, 150 ke andar', 'Gulab Jamun'],
  ['A light lunch', 'Idli Sambar'],
  ['Dinner for the team: 8 dosas', 'Masala Dosa'],
]
const DIET_WORDS = { veg: 'vegetarian', jain: 'Jain', eggetarian: 'vegetarian with egg', nonveg: 'you eat everything' }
const isActive = (order) => !['DELIVERED', 'CANCELLED'].includes(order.status)

export default function ChatPage({ person, onSignOut }) {
  const [turns, setTurns] = useState([])
  const [cart, setCart] = useState(null)
  const [card, setCard] = useState(null) // the preview or the second question that waits for a yes
  const [order, setOrder] = useState(null)
  const [busy, setBusy] = useState(false)
  const [text, setText] = useState('')
  const [cartOpen, setCartOpen] = useState(false) // only matters on a phone
  const chatId = useRef(undefined)
  const { profile } = person

  // what was on the plate before this page was opened
  useEffect(() => {
    ask('GET', '/api/cart').then(setCart).catch(() => {})
    ask('GET', '/api/orders').then((orders) => setOrder(orders.find(isActive) ?? null)).catch(() => {})
  }, [])

  // while food is on its way, ask for its status every 5 seconds
  const following = order && isActive(order) ? order.order_id : null
  useEffect(() => {
    if (!following) return
    const timer = setInterval(() => ask('GET', '/api/orders/' + following).then(setOrder).catch(() => {}), 5000)
    return () => clearInterval(timer)
  }, [following])

  /** Changes the last turn only: everything the server sends belongs to it. */
  const update = (change) => setTurns((all) => [...all.slice(0, -1), change(all.at(-1))])

  const on = {
    start: (data) => (chatId.current = data.conversation_id),
    tool_start: (data) => update((turn) => ({ ...turn, steps: [...turn.steps, data] })),
    tool_end: (data) =>
      update((turn) => ({ ...turn, steps: turn.steps.map((step) => (step.id === data.id ? { ...step, end: data } : step)) })),
    text: (data) => update((turn) => ({ ...turn, text: turn.text + data.text })),
    restart: () => update((turn) => ({ ...turn, text: '' })),
    options: (dishes) => update((turn) => ({ ...turn, dishes })),
    cart: (data) => {
      setCart(data)
      setCard(null)
      setOrder(null)
    },
    preview: (data) => setCard(data),
    second_yes: (data) => setCard((old) => ({ ...old, ...data, isSecond: true })),
    order: (data) => {
      setOrder(data)
      setCard(null)
      setCart(null)
    },
    error: (data) => update((turn) => ({ ...turn, problem: data.message })),
  }

  async function send(said, request) {
    if (busy) return
    setBusy(true)
    setTurns((all) => [...all, { said, steps: [], text: '', dishes: [], problem: '' }])
    try {
      await chat({ conversation_id: chatId.current, ...request }, (name, data) => on[name]?.(data))
    } catch (refusal) {
      update((turn) => ({ ...turn, problem: refusal.message }))
    }
    update((turn) => ({ ...turn, isDone: true }))
    setBusy(false)
  }

  const say = (message) => send(message, { message })
  const press = (said, action) => send(said, { action })
  const add = (dish) => press('Add ' + dish.name, { type: 'add', dish_id: dish.dish_id, quantity: 1 })

  function submit(event) {
    event.preventDefault()
    if (!text.trim() || busy) return
    say(text.trim())
    setText('')
  }

  async function cancelOrder() {
    try {
      setOrder(await ask('POST', `/api/orders/${order.order_id}/cancel`))
    } catch (refusal) {
      setTurns((all) => [...all, { said: 'Cancel my order', steps: [], text: '', dishes: [], problem: refusal.message, isDone: true }])
    }
  }

  const inCart = cart?.items ?? []
  const items = inCart.length ? inCart : order && order.status !== 'CANCELLED' ? order.items : []
  const refused = turns.at(-1)?.steps.find((step) => step.end?.details?.reasons)?.end.details.reasons[0]
  const total = inCart.length ? cart.total : order?.total

  const plate = (
    <>
      <button type="button" className="back" onClick={() => setCartOpen(false)}>Back to the chat</button>
      <Plate name={person.name} joined={person.joined} rules={rulesOf(profile)} items={items} hit={refused && ruleOf(refused)} />
      <CartCard cart={cart} card={card} order={order} address={profile.delivery_address} busy={busy} onCancel={cancelOrder}
        onQuantity={(line, quantity) =>
          press(quantity ? `Make it ${quantity} ${line.name}` : `Take ${line.name} off`,
            { type: 'set_quantity', dish_id: line.dish_id, quantity })}
        onReview={(line) => press('Check my order', { type: 'set_quantity', dish_id: line.dish_id, quantity: line.quantity })}
        onPlace={() => {
          setCard(null) // the answer brings the order, a new card or the second question
          press('Yes, place it', { type: 'confirm', confirmation_id: card.confirmation_id })
        }}
        onBack={() => {
          setCard(null)
          say('no')
        }} />
    </>
  )
  const bar = items.length > 0 && (
    <button type="button" className="cloth bar" onClick={() => setCartOpen(true)}>
      <SmallPlate dish={items[0].name} />
      <span className="bill"><strong>{rupees(total)}</strong><span className="link">{inCart.length ? 'View cart' : 'View order'}</span></span>
    </button>
  )
  const never = profile.allergens.map((allergen) => allergen.replace('_', ' ')).join(' or ')

  return (
    <Shell page="chat" person={person} onSignOut={onSignOut} plate={plate} bar={bar} open={cartOpen}>
      <main className="talk" aria-live="polite">
        <div>
          {turns.length === 0 ? (
            <div className="hello">
              <h1>Hungry, {person.name.split(' ')[0]}?</h1>
              <p className="lead">
                Tell me a dish, a price or how fast you need it. I know the rest: {DIET_WORDS[profile.diet]}
                {never && `, and never any ${never}`}.
              </p>
              <div className="two">
                {IDEAS.map(([idea, dish]) => (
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
                <ChatTurn key={i} turn={turn} city={profile.city} onPlate={inCart} onAdd={add} busy={busy} />
              ))}
            </div>
          )}
        </div>
      </main>
      <form className="box" onSubmit={submit}>
        <label htmlFor="message" className="hidden">Message</label>
        <input id="message" autoComplete="off" maxLength={500} value={text} onChange={(event) => setText(event.target.value)}
          placeholder={card ? 'Reply yes, or say what to change' : 'What are you in the mood for?'} />
        <button type="submit" aria-label="Send" disabled={busy}><Icon name="up" size={21} /></button>
      </form>
    </Shell>
  )
}
