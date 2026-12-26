import { ask } from './api.js'

const DAY = new Intl.DateTimeFormat('en-IN', { day: 'numeric', month: 'short' })
const TIME = new Intl.DateTimeFormat('en-IN', { hour: 'numeric', minute: '2-digit' })

/** "today" or "on 24 Dec" */
export function day(time) {
  const date = new Date(time)
  return date.toDateString() === new Date().toDateString() ? 'today' : 'on ' + DAY.format(date)
}

/** "9:24 pm" */
export const hour = (time) => TIME.format(new Date(time))

/** "2 × Mysore Masala Dosa, 1 × Rasmalai" */
export const dishesOf = (order) => order.items.map((line) => `${line.quantity} × ${line.name}`).join(', ')

/**
 * Everything this person did before. A chat with an order belongs to the card of that order. A chat without one stays a chat,
 * and if it was the last thing they did, it is the one they left off (leftOff).
 */
export async function loadPast() {
  const [orders, chats] = await Promise.all([ask('GET', '/api/orders'), ask('GET', '/api/conversations')])
  const chatOf = (order) => chats.find((chat) => chat.order_ids.includes(order.order_id))
  const unordered = chats.filter((chat) => chat.order_ids.length === 0)
  const leftOff = chats.length > 0 && chats[0] === unordered[0] ? unordered[0] : undefined
  return {
    orders: orders.map((order) => ({ ...order, chatId: chatOf(order)?.conversation_id })), // from another AI app: no chat
    leftOff,
    chats: unordered.filter((chat) => chat !== leftOff),
  }
}
