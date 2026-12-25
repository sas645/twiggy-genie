import { pictureOf } from './dishes.js'
import { bigName, rimName, rimRules } from './punch.js'

const DIETS = { veg: 'VEG', jain: 'JAIN', eggetarian: 'EGGETARIAN', nonveg: 'NON-VEG' }

/** The words on the rim: the diet and every allergen, like ["VEG", "NO PEANUT"]. */
export function rulesOf(profile) {
  return [DIETS[profile.diet], ...profile.allergens.map((allergen) => 'NO ' + allergen.replace('_', ' ').toUpperCase())]
}

/** The word on the rim that stopped a dish. The server says "ALLERGEN:peanut" or "DIET:veg". */
export function ruleOf(reason) {
  const [kind, value] = reason.split(':')
  return kind === 'DIET' ? DIETS[value] : 'NO ' + value.replace('_', ' ').toUpperCase()
}

/** A dent in the steel: a dark hole with light on its lower right edge. */
function Dots({ path, width = 2.3 }) {
  return (
    <g fill="none" strokeLinecap="round" strokeWidth={width}>
      <path d={path} stroke="#FFFFFF" strokeOpacity=".9" transform="translate(.9 1.1)" />
      <path d={path} stroke="#3A4048" strokeOpacity=".92" />
    </g>
  )
}

// For each dish: how far from the middle of the plate, in percent. Two lie side by side, three in a triangle, inside the rim.
const PLACES = { 1: [[0, 0]], 2: [[-14, 7], [14, -7]], 3: [[0, -16], [-16, 11], [16, 11]] }

/** Which pictures lie on the plate and where. One dish several times is a stack of up to three. */
function foodOn(items) {
  const pictures =
    items.length === 1
      ? Array(Math.min(items[0].quantity, 3)).fill(pictureOf(items[0].name))
      : items.slice(0, 3).map((item) => pictureOf(item.name))
  const shown = pictures.filter(Boolean)
  const isStack = items.length === 1
  const size = isStack ? (shown.length === 1 ? 1.2 : 1.08) : { 1: 1.2, 2: 0.62, 3: 0.54 }[shown.length]
  return shown.map((picture, i) => {
    const width = Math.min(picture.width * size, 90)
    const step = i - (shown.length - 1) / 2
    const [x, y] = isStack ? [step * 3, step * -13] : PLACES[shown.length][i]
    return {
      src: picture.src,
      style: {
        width: width + '%',
        left: (100 - width) / 2 + x + '%',
        top: (100 - width) / 2 + y + '%',
        rotate: step * 5 + 'deg',
        animationDelay: i * 0.11 + 's',
      },
    }
  })
}

/** The big plate: name, joining date and food rules punched into the rim, the food on top. */
export function Plate({ name, joined, rules = [], items = [], hit }) {
  const first = name.split(' ')[0].slice(0, 14)
  const quantity = items.reduce((sum, item) => sum + item.quantity, 0)
  const label =
    `Your plate. ${items.length ? items.map((item) => `${item.quantity} ${item.name}`).join(', ') + ' on it.' : 'It is empty.'}` +
    (rules.length ? ` Punched on the rim: ${rules.join(', ').toLowerCase()}.` : '')
  return (
    <div className="plate" role="img" aria-label={label}>
      <img src="/img/plate.webp" alt="" />
      <svg viewBox="0 0 440 440" aria-hidden="true">
        {joined && <Dots path={rimName(`${first} ${joined.slice(8)}-${joined.slice(5, 7)}-${joined.slice(2, 4)}`)} />}
        <Dots path={rimRules(rules)} />
        {hit && <path d={rimRules(rules, hit)} fill="none" stroke="#C62828" strokeWidth="4" strokeLinecap="round" />}
        {items.length === 0 && <Dots path={bigName(first)} width={3.6} />}
      </svg>
      {foodOn(items).map((food, i) => (
        <img key={food.src + i} className="food land" src={food.src} alt="" style={food.style} />
      ))}
      {quantity > 1 && <span className="times">×{quantity}</span>}
    </div>
  )
}

/** One dish on a small plate, as in the chat. */
export function SmallPlate({ dish }) {
  const picture = pictureOf(dish)
  const side = picture && (100 - picture.width) / 2 + '%'
  return (
    <span className="plate small" aria-hidden="true">
      <img src="/img/plate.webp" alt="" />
      {picture && <img className="food" src={picture.src} alt="" style={{ width: picture.width + '%', left: side, top: side }} />}
    </span>
  )
}
