import { useId } from 'react'
import OutlinedInput from '@mui/material/OutlinedInput'

/** A label above a box, and a line of help below it. */
export default function Field({ label, help, required, maxLength, minLength, ...input }) {
  const id = useId()
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <OutlinedInput id={id} required={required} fullWidth {...input}
        slotProps={{ input: { maxLength, minLength, 'aria-describedby': help ? id + 'help' : undefined } }} />
      {help && <span id={id + 'help'} className="grey">{help}</span>}
    </div>
  )
}
