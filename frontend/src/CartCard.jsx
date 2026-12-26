import Button from '@mui/material/Button'
import { rupees } from './dishes.js'
import Friends from './Friends.jsx'
import { Icon } from './Icons.jsx'

const STATUSES = ['PLACED', 'ACCEPTED', 'PREPARING', 'OUT_FOR_DELIVERY', 'DELIVERED']
const STATUS_WORDS = {
  PLACED: ['Waiting for the restaurant to accept', 'Next: cooking, on the way, delivered'],
  ACCEPTED: ['The restaurant said yes', 'Next: cooking, on the way, delivered'],
  PREPARING: ['Your food is being cooked', 'Next: on the way, delivered'],
  OUT_FOR_DELIVERY: ['Your food is on its way', 'Next: at your door'],
  DELIVERED: ['Delivered. Enjoy your meal', ''],
}

/** Five stops on a dotted line; the ones behind us have a tick. */
function Track({ status }) {
  const now = STATUSES.indexOf(status)
  const x = (stop) => 13 + 84.5 * stop
  const reached = (stop) => stop < now + (status === 'DELIVERED' || status === 'PLACED' ? 1 : 0)
  return (
    <svg viewBox="0 0 364 26" width="100%" role="img" aria-label={`Step ${now + 1} of 5`}>
      <path d="M13 13H351" stroke="#B9C4D1" strokeWidth="3" strokeLinecap="round" strokeDasharray="0 8.45" />
      {now > 0 && <path d={`M13 13H${x(now)}`} stroke="#1D4F91" strokeWidth="3.4" strokeLinecap="round" strokeDasharray="0 8.45" />}
      {STATUSES.map((name, stop) => reached(stop) ? (
        <g key={name}>
          <circle cx={x(stop)} cy="13" r="9" fill="#1D4F91" />
          <path d={`M${x(stop) - 4} 13.2l3 3 5-5.7`} fill="none" stroke="#FFFFFF" strokeWidth="2.2" strokeLinecap="round" />
        </g>
      ) : (
        <circle key={name} cx={x(stop)} cy="13" r="7.5" fill="#FFFFFF" stroke={stop === now ? '#1D4F91' : '#B9C4D1'} strokeWidth="2.5" />
      ))}
    </svg>
  )
}

function OrderCard({ order, onCancel }) {
  if (order.status === 'CANCELLED') {
    return <><h2>Order cancelled</h2><p className="grey">Nothing will be delivered. Your plate is empty again.</p></>
  }
  const [title, next] = STATUS_WORDS[order.status]
  return (
    <>
      <div className="title">
        <h2>{order.status === 'DELIVERED' ? 'Delivered' : `Arriving in ${order.minutes_remaining} min`}</h2>
        <span className="grey">{order.restaurant_name}</span>
      </div>
      <Track status={order.status} />
      <div role="status"><strong>{title}</strong><br /><span className="grey">{next}</span></div>
      <div className="lines">
        {order.items.map((line) => (
          <div className="line" key={line.dish_id}><span>{line.quantity} × {line.name}</span><strong>{rupees(line.line_total)}</strong></div>
        ))}
      </div>
      {order.items.length > 1 && <div className="line"><strong>Total</strong><strong>{rupees(order.total)}</strong></div>}
      <p className="fact"><Icon name="pin" />{order.delivery_address}</p>
      {['PLACED', 'ACCEPTED'].includes(order.status) && (
        <>
          <Button variant="outlined" color="error" onClick={onCancel}>Cancel order</Button>
          <span className="grey small-print">You can cancel until the kitchen starts cooking.</span>
        </>
      )}
    </>
  )
}

/** The white card over the plate's lower edge: the cart, then the question, then the order. */
export default function CartCard({ cart, card, order, address, busy, onQuantity, onReview, onPlace, onBack, onCancel, onFriend }) {
  if (!cart?.items.length) {
    return (
      <section className="bill" aria-label="Your order">
        {order ? <OrderCard order={order} onCancel={onCancel} /> : <><h2>Your cart</h2><p className="grey">Nothing on your plate yet.</p></>}
      </section>
    )
  }
  return (
    <section className="bill" aria-label="Your cart">
      <div className="title"><h2>Your cart</h2><span className="grey">{cart.restaurant_name}</span></div>
      <div className="lines">
        {cart.items.map((line) => (
          <div className="line" key={line.dish_id}>
            <span>{line.name}</span>
            <span className="count">
              <button type="button" aria-label={`One ${line.name} less`} disabled={busy} onClick={() => onQuantity(line, line.quantity - 1)}>−</button>
              {line.quantity}
              <button type="button" aria-label={`One more ${line.name}`} disabled={busy || line.quantity >= 50}
                onClick={() => onQuantity(line, line.quantity + 1)}>+</button>
            </span>
            <strong>{rupees(line.line_total)}</strong>
          </div>
        ))}
      </div>
      {cart.items.length > 1 && <div className="line"><strong>Total</strong><strong>{rupees(cart.total)}</strong></div>}
      <p className="fact"><Icon name="pin" />{card?.delivery_address ?? address}</p>
      <p className="fact"><Icon name="clock" />About {cart.eta_minutes} min</p>
      {cart.warnings.includes('OVER_BUDGET') && <p className="fact warning"><Icon name="warn" />Above your usual {rupees(cart.budget)} budget</p>}
      {cart.warnings.includes('UNVERIFIED_ALLERGENS') && (
        <p className="fact warning"><Icon name="warn" />We have no data on one of your allergies. Ask the restaurant.</p>
      )}
      <Friends onChange={onFriend} />
      {card?.isSecond ? (
        <div className="second">
          <p><strong>Above ₹2,000, so I’m asking again.</strong> Place it for {rupees(card.total)}?</p>
          <div className="row">
            <Button variant="contained" disabled={busy} onClick={onPlace}>Yes, place it</Button>
            <Button variant="outlined" disabled={busy} onClick={onBack}>Go back</Button>
          </div>
        </div>
      ) : card ? (
        <>
          <Button variant="contained" size="large" disabled={busy} onClick={onPlace}>Place order</Button>
          <span className="grey small-print">Or just reply “yes”. Good for 5 minutes.</span>
        </>
      ) : (
        <Button variant="outlined" size="large" disabled={busy} onClick={onReview}>Check the order</Button>
      )}
    </section>
  )
}
