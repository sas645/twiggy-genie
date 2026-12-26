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
