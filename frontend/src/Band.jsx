import { Plate } from './Plate.jsx'

/** Only on a phone: your plate looks out of a strip of cloth, so you always see what is on it and which rules it has. */
export default function Band({ plate, children }) {
  return (
    <div className="cloth band">
      <Plate {...plate} />
      {children}
    </div>
  )
}
