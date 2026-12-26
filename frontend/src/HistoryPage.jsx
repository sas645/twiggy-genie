import { useEffect, useState } from 'react'
import Button from '@mui/material/Button'
import Band from './Band.jsx'
import { rupees } from './dishes.js'
import { day, dishesOf, hour, loadPast } from './past.js'
import { Plate, rulesOf, SmallPlate } from './Plate.jsx'
import { goTo } from './router.jsx'
import Shell from './Shell.jsx'

const STATUS_WORDS = { DELIVERED: 'Delivered', CANCELLED: 'Cancelled' }

/** One order as it was, with the chat it came from. An order from another AI app has no chat here. */
function Order({ order, busy, onAgain, onChat }) {
  return (
    <li className="order">
      <SmallPlate dish={order.items[0].name} />
      <div>
        <strong>{dishesOf(order)}</strong>
        <span>{order.restaurant_name}, {rupees(order.total)}</span>
        <span className="grey">
          {STATUS_WORDS[order.status] ?? 'On its way'}, ordered {day(order.placed_at)} at {hour(order.placed_at)}, to {order.delivery_address}
        </span>
      </div>
      <div className="actions">
        <Button variant="outlined" disabled={busy} onClick={onAgain}>Order again</Button>
        {order.chatId && <button type="button" className="link" disabled={busy} onClick={onChat}>See the chat</button>}
      </div>
    </li>
  )
}

/**
 * The person's own past, in three parts: the chat they left off, their orders (each with its chat), and the chats without an
 * order.
 */
export default function HistoryPage({ person, genie, onSignOut }) {
  const [past, setPast] = useState(null) // null: not loaded yet
  const [all, setAll] = useState(false)
  const [problem, setProblem] = useState('')

  useEffect(() => {
    loadPast().then(setPast).catch((refusal) => setProblem(refusal.message))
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

  function again(order) {
    genie.orderAgain(order)
    goTo('/')
  }

  const { orders = [], leftOff, chats = [] } = past ?? {}
  const mine = { name: person.name, joined: person.joined, rules: rulesOf(person.profile) }
  const plate = (
    <>
      <Plate {...mine} />
      <div className="bill"><p>Prices here are from that day. Genie checks today’s prices and your food rules before you order again.</p></div>
    </>
  )

  return (
    <Shell page="history" person={person} onSignOut={onSignOut} plate={plate} band={<Band plate={mine} />}>
      <main className="stack wide">
        <h1>Your orders and chats</h1>
        {problem && <p role="alert" className="problem">{problem}</p>}
        {!past && !problem && <p className="grey" role="status">Looking for your orders…</p>}
        {past && !orders.length && !leftOff && (
          <>
            <p className="lead">Nothing here yet. Tell Genie what you’re hungry for, and you’ll find it here again.</p>
            <div><Button variant="contained" onClick={() => goTo('/')}>Start a chat</Button></div>
          </>
        )}
        {leftOff && (
          <section className="left-off">
            <h2>Continue from where you left off</h2>
            <p><strong>“{leftOff.title}”</strong> <span className="grey">{day(leftOff.last_at)}, {hour(leftOff.last_at)}</span></p>
            {leftOff.last_words && <p className="last-words">{leftOff.last_words}</p>}
            <div><Button variant="contained" disabled={genie.busy} onClick={() => open(leftOff.conversation_id)}>Continue</Button></div>
          </section>
        )}
        {orders.length > 0 && (
          <section>
            <h2>Orders</h2>
            <ul className="chats">
              {orders.slice(0, all ? 20 : 3).map((order) => (
                <Order key={order.order_id} order={order} busy={genie.busy} onAgain={() => again(order)}
                  onChat={() => open(order.chatId)} />
              ))}
            </ul>
            {!all && orders.length > 3 && (
              <button type="button" className="link more" onClick={() => setAll(true)}>Show {orders.length - 3} more</button>
            )}
          </section>
        )}
        {chats.length > 0 && (
          <section>
            <h2>Chats without an order</h2>
            <ul className="chats">
              {chats.map((chat) => (
                <li key={chat.conversation_id}>
                  <button type="button" disabled={genie.busy} onClick={() => open(chat.conversation_id)}>
                    <strong>{chat.title}</strong>
                    <span className="grey">{day(chat.last_at)}, {hour(chat.last_at)}</span>
                  </button>
                </li>
              ))}
            </ul>
          </section>
        )}
      </main>
    </Shell>
  )
}
