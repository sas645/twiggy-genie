// Letters punched into steel: every stroke becomes a row of dots, the way utensil shops engrave a name.
// Each letter is a list of strokes on a grid 4 wide and 6 high; "|" lifts the punch.
const STROKES = {
  A: '0,0 2,6 4,0|.8,2 3.2,2', B: '0,0 0,6 2.4,6 3.6,5.3 3.6,3.8 2.4,3.1 0,3.1|2.4,3.1 4,2.3 4,.8 2.7,0 0,0', C: '4,4.8 3,6 1.3,6 0,4.6 0,1.4 1.3,0 3,0 4,1.2',
  D: '0,0 0,6 2,6 4,4.4 4,1.6 2,0 0,0', E: '3.7,6 0,6 0,0 3.7,0|0,3.1 3,3.1', F: '3.7,6 0,6 0,0|0,3.1 3,3.1', G: '4,4.8 3,6 1.3,6 0,4.6 0,1.4 1.3,0 3,0 4,1 4,2.8 2.4,2.8',
  H: '0,0 0,6|4,0 4,6|0,3.1 4,3.1', I: '0,0 0,6', J: '3,6 3,1.3 2,0 1,0 0,1.2', K: '0,0 0,6|3.8,6 0,2.6|1.4,3.8 4,0', L: '0,6 0,0 3.5,0', M: '0,0 0,6 2.4,2.2 4.8,6 4.8,0', N: '0,0 0,6 4,0 4,6',
  O: '1.3,0 0,1.4 0,4.6 1.3,6 2.9,6 4.2,4.6 4.2,1.4 2.9,0 1.3,0', P: '0,0 0,6 2.6,6 3.9,5.2 3.9,3.6 2.6,2.8 0,2.8', Q: '1.3,0 0,1.4 0,4.6 1.3,6 2.9,6 4.2,4.6 4.2,1.4 2.9,0 1.3,0|2.6,1.7 4.4,-.4', R: '0,0 0,6 2.6,6 3.9,5.2 3.9,3.6 2.6,2.8 0,2.8|2,2.8 4,0',
  S: '3.8,4.9 2.8,6 1.2,6 .1,5 .1,4 1,3.3 3,2.7 3.9,2 3.9,1 2.8,0 1.1,0 0,1.1', T: '0,6 4,6|2,6 2,0', U: '0,6 0,1.4 1.3,0 2.7,0 4,1.4 4,6', V: '0,6 2,0 4,6', W: '0,6 1.3,0 2.7,4.4 4.1,0 5.4,6', X: '0,0 4,6|0,6 4,0', Y: '0,6 2,3 4,6|2,3 2,0', Z: '0,6 4,6 0,0 4,0',
  0: '1.3,0 0,1.4 0,4.6 1.3,6 2.7,6 4,4.6 4,1.4 2.7,0 1.3,0', 1: '0,4.8 1.6,6 1.6,0', 2: '0,4.8 1.2,6 2.8,6 3.9,4.8 3.9,3.7 0,0 4,0', 3: '0,5 1.2,6 2.8,6 3.8,5 3.8,3.8 2.6,3.1 1.4,3.1|2.6,3.1 4,2.3 4,1 2.8,0 1.2,0 0,1', 4: '3,0 3,6 0,2 4,2', 5: '3.7,6 .4,6 .1,3.4 2.6,3.6 3.9,2.5 3.9,1.2 2.6,0 1.1,0 0,.9',
  6: '3.6,5.2 2.8,6 1.3,6 0,4.4 0,1.3 1.3,0 2.7,0 4,1.2 4,2.3 2.7,3.4 1.3,3.4 0,2.4', 7: '0,6 4,6 1.4,0', 8: '2,3.2 .4,4.2 .4,5.1 1.4,6 2.6,6 3.6,5.1 3.6,4.2 2,3.2 0,2.1 0,1 1.2,0 2.8,0 4,1 4,2.1 2,3.2', 9: '.4,.8 1.2,0 2.7,0 4,1.6 4,4.7 2.7,6 1.3,6 0,4.8 0,3.7 1.3,2.6 2.7,2.6 4,3.6', '-': '.2,3 2.4,3'
};

/**
 * The dots of a text as one SVG path. The plate is 440 wide, its middle is at 220, 220.
 * side: 'top' and 'bottom' run round the rim with this radius, 'line' is straight. only: just these letters, [from, to].
 */
function punch(text, side, radius, height, gap, only) {
  const scale = height / 6
  const dots = []
  let x = 0
  ;[...text.toUpperCase()].forEach((letter, index) => {
    if (letter === ' ') {
      x += 4.2 * scale
      return
    }
    const strokes = STROKES[letter]
    if (!strokes) return
    let width = 0
    for (const stroke of strokes.split('|')) {
      const points = stroke.split(' ').map((point) => point.split(',').map(Number))
      width = Math.max(width, ...points.map((point) => point[0]))
      for (let i = 0; i < points.length - 1; i++) {
        const [a, b] = [points[i], points[i + 1]]
        const count = Math.max(1, Math.round((Math.hypot(b[0] - a[0], b[1] - a[1]) * scale) / gap))
        for (let j = i ? 1 : 0; j <= count; j++) {
          if (only && (index < only[0] || index >= only[1])) continue
          dots.push([x + (a[0] + ((b[0] - a[0]) * j) / count) * scale, (a[1] + ((b[1] - a[1]) * j) / count) * scale])
        }
      }
    }
    x += width * scale + 2.1 * scale
  })
  const middle = (x - 2.1 * scale) / 2
  return dots
    .map(([u, v]) => {
      if (side === 'line') return [220 + u - middle, 220 + height / 2 - v]
      const angle = (u - middle) / radius
      const r = side === 'top' ? radius - height / 2 + v : radius + height / 2 - v
      return [220 + r * Math.sin(angle), 220 + (side === 'top' ? -r : r) * Math.cos(angle)]
    })
    .map(([dotX, dotY]) => `M${dotX.toFixed(1)} ${dotY.toFixed(1)}h0`)
    .join('')
}

/** How wide a text is at this height, to make long texts smaller. */
function widthOf(text, height) {
  let x = 0
  for (const letter of text.toUpperCase()) {
    const strokes = STROKES[letter]
    if (letter === ' ') x += 4.2
    else if (strokes) x += Math.max(...strokes.split(/[ |]/).map((point) => +point.split(',')[0])) + 2.1
  }
  return (x * height) / 6
}

/** The food rules over the top of the rim. With "hit", only that rule, to paint it red. */
export function rimRules(rules, hit) {
  const text = rules.join('  ')
  const height = Math.min(23, (23 * 760) / Math.max(widthOf(text, 23), 1))
  const from = hit ? text.indexOf(hit) : 0
  if (from < 0) return ''
  return punch(text, 'top', 182, height, Math.max(2.5, height * 0.152), hit && [from, from + hit.length])
}

export const rimName = (text) => punch(text, 'bottom', 182, 17, 3.1)

export function bigName(name) {
  const height = Math.min(54, (54 * 262) / Math.max(widthOf(name, 54), 1))
  return punch(name, 'line', 0, height, Math.max(3.4, height * 0.118))
}
