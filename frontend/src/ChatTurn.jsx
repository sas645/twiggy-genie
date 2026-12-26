import { useState } from 'react'
import Button from '@mui/material/Button'
import { rupees } from './dishes.js'
import { Icon, VegMark } from './Icons.jsx'
import { SmallPlate } from './Plate.jsx'

/** What each tool did, in plain words: [while it runs, when it worked]. */
function wordsFor(step, city) {
  const dish = step.end?.dish ?? 'the dish'
  const found = step.end?.found
  switch (step.tool) {
    case 'search_restaurants':
      return [`Searching ${city}`, `Searched ${city}` + (found === undefined ? '' : `: ${found} ${found === 1 ? 'dish fits' : 'dishes fit'}`)]
    case 'get_menu': return ['Opening the menu', 'Opened the menu']
    case 'plan_meal': return ['Planning for everyone', 'Planned a dish for everyone']
    case 'add_to_cart': return ['Checking your food rules', `Added ${dish}, and checked your food rules`]
    case 'update_cart_item': return ['Changing the cart', step.args.quantity === 0 ? `Took ${dish} off` : `${dish}: now ${step.args.quantity}`]
    case 'view_cart': return ['Looking at the cart', 'Looked at the cart']
    case 'preview_order': return ['Working out the total', 'Worked out the total and the time']
    case 'place_order': return ['Placing the order', 'Order placed']
    case 'track_order': return ['Asking the kitchen', 'Asked the kitchen']
    case 'cancel_order': return ['Cancelling the order', 'Order cancelled']
    case 'get_profile': return ['Reading your plate', 'Read your food rules']
    default: return [step.tool, step.tool]
  }
}

/** "Kept 8 with peanut and 3 that aren't veg off your plate" */
function hiddenNote(hidden) {
  const parts = Object.entries(hidden ?? {}).map(([reason, count]) => {
    const [kind, value] = reason.split(':')
    return kind === 'DIET' ? `${count} that ${count === 1 ? 'doesn’t' : 'don’t'} fit your diet` : `${count} with ${value.replace('_', ' ')}`
  })
  return parts.length ? `Kept ${parts.join(' and ')} off your plate` : ''
}

function Step({ step, city }) {
  const [now, done] = wordsFor(step, city)
  const { end } = step
  const isQuestion = end?.code === 'RECONFIRMATION_REQUIRED'
  const icon = !end ? <span className="spinner" /> : end.ok ? <Icon name="tick" color="#1D4F91" />
    : isQuestion ? <Icon name="warn" color="#B45F06" /> : <Icon name="cross" color="#C62828" />
  const words = !end ? now + '…' : end.ok ? done : isQuestion ? 'Not placed yet: it’s above ₹2,000' : end.message
  return (
    <>
      <details className="step">
        <summary>{icon}<span>{words} <code>{step.tool}</code></span></summary>
        <pre>{JSON.stringify(step.args)}{end && `\n${end.ok ? 'ok' : 'refused: ' + end.code}, ${end.ms} ms`}</pre>
      </details>
      {hiddenNote(end?.hidden) && <span className="note">{hiddenNote(end.hidden)}</span>}
    </>
  )
}

function DishCard({ dish, isOnPlate, busy, press }) {
  return (
    <li>
      <SmallPlate dish={dish.name} />
      <span className="dish-name"><VegMark type={dish.veg_type} />{dish.name}</span>
      <span className="facts">
        <span className="rating">{dish.rating.toFixed(1)} ★</span>
        {dish.eta_minutes && dish.eta_minutes + ' min'}
      </span>
      <button type="button" className="link from" disabled={busy} title={'See the menu of ' + dish.restaurant_name}
        onClick={() => press('Menu of ' + dish.restaurant_name, { type: 'menu', restaurant_id: dish.restaurant_id })}>
        {dish.restaurant_name}
      </button>
      <span className="buy">
        <strong>{rupees(dish.price)}</strong>
        {isOnPlate ? <span className="link">On your plate</span> : (
          <Button variant="outlined" aria-label={'Add ' + dish.name} disabled={busy}
            onClick={() => press('Add ' + dish.name, { type: 'add', dish_id: dish.dish_id, quantity: 1 })}>
            Add
          </Button>
        )}
      </span>
    </li>
  )
}

/** The first dishes, and a button for the rest: a whole menu at once would bury the chat. */
function Dishes({ dishes, first, onPlate, ...rest }) {
  const [all, setAll] = useState(false)
  const shown = all ? dishes : dishes.slice(0, first)
  return (
    <>
      <ul className="dishes">
        {shown.map((dish) => (
          <DishCard key={dish.dish_id} dish={dish} isOnPlate={onPlate.some((line) => line.dish_id === dish.dish_id)} {...rest} />
        ))}
      </ul>
      {shown.length < dishes.length && (
        <button type="button" className="link more" onClick={() => setAll(true)}>Show {dishes.length - shown.length} more</button>
      )}
    </>
  )
}

/** A meal for a group: who gets what, and what it costs together. */
function Plan({ plan }) {
  return (
    <section className="plan" aria-label="The plan">
      <div className="title"><h2>For {plan.people}, from {plan.restaurant_name}</h2></div>
      {plan.dishes.map((dish) => (
        <div className="line" key={dish.dish_id}>
          <SmallPlate dish={dish.name} />
          <span>
            {dish.quantity} × {dish.name}
            {dish.picked_for.length > 0 && <span className="grey"><br />Picked for: {dish.picked_for.join(', ')}</span>}
          </span>
          <strong>{rupees(dish.price * dish.quantity)}</strong>
        </div>
      ))}
      <div className="line"><strong>Together, in about {plan.eta_minutes} min</strong><strong>{rupees(plan.total)}</strong></div>
      {plan.unchecked_needs.length > 0 && (
        <p className="fact warning"><Icon name="warn" />We have no data on {plan.unchecked_needs.join(', ')}. Ask the restaurant.</p>
      )}
    </section>
  )
}

/** One message and everything that came back for it. */
export default function ChatTurn({ turn, city, onPlate, busy, isLast, press, say }) {
  const stopped = turn.steps.find((step) => ['ALLERGEN_CONFLICT', 'DIET_CONFLICT'].includes(step.end?.code))
  const dishes = { onPlate, busy, press }
  return (
    <>
      <p className="said">{turn.said}</p>
      <div className="answer">
        <span className="genie" aria-hidden="true">g</span>
        <div className="stack">
          {turn.steps.length > 0 && <div className="steps">{turn.steps.map((step) => <Step key={step.id} step={step} city={city} />)}</div>}
          {stopped && (
            <div className="stopped">
              <SmallPlate dish={stopped.end.dish ?? ''} />
              <div><h2>Not on your plate.</h2><p>{stopped.end.message}</p></div>
            </div>
          )}
          {turn.text && <p className="reply">{turn.text}</p>}
          {!turn.text && !turn.isDone && turn.steps.every((step) => step.end) && <p className="grey">Genie is thinking…</p>}
          {turn.shownBefore?.length > 0 && <ul className="before">{turn.shownBefore.map((dish) => <li key={dish}>{dish}</li>)}</ul>}
          {turn.dishes.length > 0 && <Dishes dishes={turn.dishes} first={3} {...dishes} />}
          {turn.plan && <Plan plan={turn.plan} />}
          {turn.problem && <p role="alert" className="problem">{turn.problem}</p>}
          {isLast && turn.next.length > 0 && (
            <div className="row next">
              {turn.next.map(({ label, message, action }, i) => (
                <Button key={label} variant={i === 0 ? 'contained' : 'outlined'} disabled={busy}
                  onClick={() => (action ? press(label, action) : say(message))}>
                  {label}
                </Button>
              ))}
            </div>
          )}
          {turn.menu && (
            <div className="stack menu">
              <h2>{turn.menu.title}</h2>
              <Dishes dishes={turn.menu.dishes} first={8} {...dishes} />
            </div>
          )}
        </div>
      </div>
    </>
  )
}
