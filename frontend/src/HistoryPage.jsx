import { useEffect, useState } from 'react'
import Button from '@mui/material/Button'
import { ask } from './api.js'
import Band from './Band.jsx'
import { rupees } from './dishes.js'
import { day, dishesOf, hour } from './past.js'
import { Plate, rulesOf, SmallPlate } from './Plate.jsx'
import { goTo } from './router.jsx'
import Shell from './Shell.jsx'

const STATUS_WORDS = { DELIVERED: 'Delivered', CANCELLED: 'Cancelled' }

/** One order as it was: dishes, restaurant, price, address. */
function Order({ order, busy, onAgain }) {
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
      <Button variant="outlined" disabled={busy} onClick={onAgain}>Order again</Button>
    </li>
  )
}

/** The person's own orders and chats. An order can come again, and a chat can go on where it stopped. */
export default function HistoryPage({ person, genie, onSignOut }) {
  const [past, setPast] = useState(null) // null: not loaded yet
  const [all, setAll] = useState(false)
  const [problem, setProblem] = useState('')

  useEffect(() => {
    Promise.all([ask('GET', '/api/orders'), ask('GET', '/api/conversations')])
      .then(([orders, chats]) => setPast({ orders, chats })).catch((refusal) => setProblem(refusal.message))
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

  const { orders = [], chats = [] } = past ?? {}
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
        {past && !orders.length && !chats.length && (
          <>
            <p className="lead">Nothing here yet. Tell Genie what you’re hungry for, and you’ll find it here again.</p>
            <div><Button variant="contained" onClick={() => goTo('/')}>Start a chat</Button></div>
          </>
        )}
        {orders.length > 0 && (
          <section>
            <h2>Orders</h2>
            <ul className="chats">
              {orders.slice(0, all ? 20 : 3).map((order) => (
                <Order key={order.order_id} order={order} busy={genie.busy} onAgain={() => again(order)} />
              ))}
            </ul>
            {!all && orders.length > 3 && (
              <button type="button" className="link more" onClick={() => setAll(true)}>Show {orders.length - 3} more</button>
            )}
          </section>
        )}
        {chats.length > 0 && (
          <section>
            <h2>Chats</h2>
          <ul className="chats">
            {chats.map((chat) => (
              <li key={chat.conversation_id}>
                <button type="button" disabled={genie.busy} onClick={() => open(chat.conversation_id)}>
                  <strong>{chat.title}</strong>
                  <span className="grey">{day(chat.started_at)}, {hour(chat.started_at)}</span>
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
