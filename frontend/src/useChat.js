import { useEffect, useRef, useState } from 'react'
import { ask, chat } from './api.js'
import { dishesOf } from './past.js'

const SAVED_AS = 'twiggy-chat'
const isActive = (order) => !['DELIVERED', 'CANCELLED'].includes(order.status)
/** The saved lines of an old chat as turns: what the person said, and everything Genie answered to it. */
function turnsOf(lines) {
  const turns = []
  for (const line of lines) {
    if (line.role === 'user') turns.push({ ...newTurn(line.text), isDone: true })
    else if (turns.length) Object.assign(turns.at(-1), { text: line.text, shownBefore: line.dishes })
  }
  const last = turns.at(-1)
  if (last?.shownBefore?.length) last.next = [{ label: 'Show the dishes again', message: 'go back' }]
  return turns
}

const newTurn = (said) => ({ said, steps: [], text: '', dishes: [], next: [], problem: '' })

/** The chat of this browser tab, for when the page is loaded again. */
function savedChat() {
  try {
    return JSON.parse(sessionStorage.getItem(SAVED_AS)) ?? {}
  } catch {
    return {}
  }
}

/** Someone else may sign in next: they must not see this chat. */
export const forgetChat = () => sessionStorage.removeItem(SAVED_AS)

/**
 * The whole chat: what was said, the cart, the card and the order. App keeps it, not the chat page, so opening another page
 * loses nothing, even in the middle of an answer.
 */
export function useChat() {
  const [turns, setTurns] = useState(() => savedChat().turns ?? [])
  const [cart, setCart] = useState(null)
  const [card, setCard] = useState(null) // the preview or the second question that waits for a yes
  const [order, setOrder] = useState(null)
  const [busy, setBusy] = useState(false)
  const answering = useRef(false) // the same as busy, but a timer sees today's value and not the one from when it started
  const turnCount = useRef(0)
  const chatId = useRef(savedChat().chatId)

  const shown = useRef('') // the dishes on the page, to notice when a friend adds one
  shown.current = JSON.stringify(cart?.items)

  const loadCart = () => ask('GET', '/api/cart').then(setCart).catch(() => {})

  /** The cart may have changed outside the chat, for example by a friend. Not in the middle of an answer: that brings its own. */
  async function refreshCart() {
    if (answering.current) return
    const turnsBefore = turnCount.current
    const now = await ask('GET', '/api/cart').catch(() => null)
    if (!now || answering.current || turnCount.current !== turnsBefore) return
    if (JSON.stringify(now.items) !== shown.current) setCard(null) // the question was about another cart
    setCart(now)
  }

  // what was on the plate before this page was opened
  useEffect(() => {
    loadCart()
    ask('GET', '/api/orders').then((orders) => setOrder(orders.find(isActive) ?? null)).catch(() => {})
  }, [])

  useEffect(() => {
    if (busy) return
    try {
      sessionStorage.setItem(SAVED_AS, JSON.stringify({ turns, chatId: chatId.current }))
    } catch {
      // the browser keeps nothing for us: then the chat only lives as long as the page
    }
  }, [turns, busy])

  // while food is on its way, ask for its status every 5 seconds
  const following = order && isActive(order) ? order.order_id : null
  useEffect(() => {
    if (!following) return
    const timer = setInterval(() => ask('GET', '/api/orders/' + following).then(setOrder).catch(() => {}), 5000)
    return () => clearInterval(timer)
  }, [following])

  /** Changes the last turn only: everything the server sends belongs to it. */
  const update = (change) => setTurns((all) => [...all.slice(0, -1), change(all.at(-1))])
  const add = (part) => update((turn) => ({ ...turn, ...part }))

  const on = {
    start: (data) => (chatId.current = data.conversation_id),
    tool_start: (data) => update((turn) => ({ ...turn, steps: [...turn.steps, data] })),
    tool_end: (data) =>
      update((turn) => ({ ...turn, steps: turn.steps.map((step) => (step.id === data.id ? { ...step, end: data } : step)) })),
    text: (data) => update((turn) => ({ ...turn, text: turn.text + data.text })),
    restart: () => add({ text: '' }),
    options: (dishes) => add({ dishes }),
    menu: (menu) => add({ menu }),
    plan: (plan) => add({ plan }),
    next: (next) => add({ next }),
    cart: (data) => {
      setCart(data)
      setCard(null)
      setOrder((old) => (old && isActive(old) ? old : null))
    },
    preview: setCard,
    card_closed: () => setCard(null),
    second_yes: (data) => setCard((old) => ({ ...old, ...data, isSecond: true })),
    tracked: (data) => isActive(data) && setOrder(data),
    order: (data) => {
      setOrder(data)
      setCard(null)
      loadCart() // empty after placing, untouched after cancelling
    },
    error: (data) => add({ problem: data.message }),
  }

  async function send(said, request) {
    if (busy) return
    setBusy(true)
    answering.current = true
    turnCount.current++
    setTurns((all) => [...all, newTurn(said)])
    try {
      await chat({ conversation_id: chatId.current, ...request }, (name, data) => on[name]?.(data))
    } catch (refusal) {
      if (refusal.code === 'CONVERSATION_NOT_FOUND') chatId.current = undefined // the next message starts a new one
      add({ problem: refusal.message })
    }
    add({ isDone: true })
    setBusy(false)
    answering.current = false
  }

  async function cancelOrder() {
    try {
      setOrder(await ask('POST', `/api/orders/${order.order_id}/cancel`))
    } catch (refusal) {
      setTurns((all) => [...all, { ...newTurn('Cancel my order'), problem: refusal.message, isDone: true }])
    }
  }

  /** A new talk. What is on the plate stays there. */
  function startAgain() {
    chatId.current = undefined
    setTurns([])
    setCard(null)
  }

  return {
    startAgain,
    turns, cart, card, order, busy, cancelOrder, refreshCart,
    say: (message) => send(message, { message }),
    press: (said, action) => {
      if (action.type === 'confirm') setCard(null) // the answer brings the order, a new card or the second question
      send(said, { action })
    },
    /** An old chat, to read it or to go on with it. The plate stays as it is now. */
    open: async (id) => {
      const lines = await ask('GET', '/api/conversations/' + id)
      chatId.current = id
      setTurns(turnsOf(lines))
      setCard(null)
    },
    /** An old order once more, in a new chat. The server checks today's prices and rules, and it still needs a yes. */
    orderAgain: (old) => {
      startAgain()
      send('Order again: ' + dishesOf(old), { action: { type: 'reorder', order_id: old.order_id } })
    },
  }
}
