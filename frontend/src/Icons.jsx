const PATHS = {
  tick: <path d="M4.5 12.5l5 5 10-11" />,
  cross: <path d="M6 6l12 12M18 6L6 18" />,
  up: <path d="M12 19V5M5.5 11.5L12 5l6.5 6.5" />,
  warn: <path d="M12 4l9 16H3zM12 10v4.5M12 17.2v.01" />,
  mic: <path d="M12 3.5a3 3 0 0 0-3 3v5a3 3 0 0 0 6 0v-5a3 3 0 0 0-3-3zM5.500 11a6.500 6.500 0 0 0 13 0M12 17.500V21" />,
  eye: <path d="M2.5 12S6 5.500 12 5.500 21.500 12 21.500 12 18 18.500 12 18.500 2.500 12 2.500 12zM12 9a3 3 0 1 0 0 6a3 3 0 0 0 0-6z" />,
  eyeShut: <path d="M2.500 10S6 15.500 12 15.500 21.500 10 21.500 10M5 13.300L3 16M9.300 15.200L8.300 18.500M14.700 15.200L15.700 18.500M19 13.300L21 16" />,
  clock: <path d="M12 3.500a8.500 8.500 0 1 0 0 17a8.500 8.500 0 0 0 0-17zM12 7.500V12l3 2" />,
  pin: <path d="M12 21s-7-6.200-7-11.500a7 7 0 0 1 14 0C19 14.800 12 21 12 21zM12 7a2.500 2.500 0 1 0 0 5a2.500 2.500 0 0 0 0-5z" />,
}

export function Icon({ name, size = 17, color = 'currentColor' }) {
  return (
    <svg className="icon" width={size} height={size} viewBox="0 0 24 24" fill="none" stroke={color} strokeWidth="2.2"
      strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      {PATHS[name]}
    </svg>
  )
}

const MARKS = { veg: ['Vegetarian', '#0F7A38'], egg: ['Contains egg', '#8A5A00'], nonveg: ['Not vegetarian', '#7A3B12'] }

/** The mark on every Indian food packet: a dot for vegetarian, a triangle for meat. */
export function VegMark({ type }) {
  const [label, color] = MARKS[type] ?? MARKS.nonveg
  return (
    <svg className="icon" width="16" height="16" viewBox="0 0 16 16" role="img" aria-label={label}>
      <rect x="1" y="1" width="14" height="14" rx="2" fill="#FFFFFF" stroke={color} strokeWidth="1.5" />
      {type === 'nonveg' ? <path d="M8 4l4 7.500H4z" fill={color} /> : <circle cx="8" cy="8" r="3.500" fill={color} />}
    </svg>
  )
}
