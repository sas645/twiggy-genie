import { useEffect, useState } from 'react'
import Button from '@mui/material/Button'
import { rupees } from './dishes.js'
import { day, dishesOf, loadPast } from './past.js'
import { SmallPlate } from './Plate.jsx'

const isOver = (order) => ['DELIVERED', 'CANCELLED'].includes(order.status)

/**
 * Genie's first words. She looks up this person's own orders and chats: the last order can come again, and a chat that
 * was left without an order can go on. Someone new gets the short introduction (children).
 */
export default function Welcome({ genie, onPast, children }) {
  const [past, setPast] = useState(null) // null: not loaded yet

  useEffect(() => {
    loadPast()
      .then(({ orders, leftOff }) => {
        const order = orders.find((one) => one.status !== 'CANCELLED')
        setPast({ order, leftOff })
        onPast(Boolean(order || leftOff))
      })
      .catch(() => setPast({}))
  }, [])

  if (!past?.order && !past?.leftOff) return children
  const { order, leftOff } = past
  const open = (id) => genie.open(id).catch(() => {})
  return (
    <div className="answer">
      <span className="genie" aria-hidden="true">g</span>
      <div className="stack">
        {order && (
          <div className="last">
            <SmallPlate dish={order.items[0].name} />
            <p>
              {isOver(order) ? `Last time, ${day(order.placed_at)}, you had ` : 'On its way to you: '}
              <strong>{dishesOf(order)}</strong> from {order.restaurant_name}, {rupees(order.total)}.
            </p>
          </div>
        )}
        {leftOff && <p>Continue from where you left off: <strong>“{leftOff.title}”</strong></p>}
        <div className="row">
          {order && isOver(order) && (
            <Button variant="contained" disabled={genie.busy} onClick={() => genie.orderAgain(order)}>Order again</Button>
          )}
          {order && !isOver(order) && (
            <Button variant="contained" disabled={genie.busy} onClick={() => genie.press('Where is my food?', { type: 'track' })}>
              Where is my food?
            </Button>
          )}
          {leftOff && (
            <Button variant={order ? 'outlined' : 'contained'} disabled={genie.busy} onClick={() => open(leftOff.conversation_id)}>
              Continue
            </Button>
          )}
          {order?.chatId && !leftOff && (
            <button type="button" className="link" disabled={genie.busy} onClick={() => open(order.chatId)}>See the chat</button>
          )}
        </div>
      </div>
    </div>
  )
}
