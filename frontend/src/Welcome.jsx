import { useEffect, useState } from 'react'
import Button from '@mui/material/Button'
import { ask } from './api.js'
import { rupees } from './dishes.js'
import { day, dishesOf } from './past.js'
import { SmallPlate } from './Plate.jsx'

const isOver = (order) => ['DELIVERED', 'CANCELLED'].includes(order.status)

/**
 * Genie's first words. She looks up this person's own orders and chats: the last order can come again, and a chat that
 * didn't end in an order can go on. Someone new gets the short introduction (children).
 */
export default function Welcome({ genie, onPast, children }) {
  const [past, setPast] = useState(null) // null: not loaded yet

  useEffect(() => {
    Promise.all([ask('GET', '/api/orders'), ask('GET', '/api/conversations')])
      .then(([orders, chats]) => {
        const order = orders.find((one) => one.status !== 'CANCELLED')
        const chat = chats[0] && !(order && chats[0].started_at <= order.placed_at) ? chats[0] : undefined
        setPast({ order, chat })
        onPast(Boolean(order || chat))
      })
      .catch(() => setPast({}))
  }, [])

  if (!past?.order && !past?.chat) return children
  const { order, chat } = past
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
        {chat && (
          <p>
            {order ? 'After that you left off here: ' : 'Last time you left off here: '}
            <strong>“{chat.title}”</strong>
          </p>
        )}
        <div className="row">
          {order && isOver(order) && (
            <Button variant="contained" disabled={genie.busy} onClick={() => genie.orderAgain(order)}>Order again</Button>
          )}
          {order && !isOver(order) && (
            <Button variant="contained" disabled={genie.busy} onClick={() => genie.press('Where is my food?', { type: 'track' })}>
              Where is my food?
            </Button>
          )}
          {chat && (
            <Button variant={order ? 'outlined' : 'contained'} disabled={genie.busy}
              onClick={() => genie.open(chat.conversation_id).catch(() => {})}>
              Go on with it
            </Button>
          )}
        </div>
      </div>
    </div>
  )
}
