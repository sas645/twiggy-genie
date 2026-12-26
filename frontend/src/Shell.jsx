import { Link } from './router.jsx'

/** The frame of every page: text on the left on white, your plate on the right on a checked cloth, or in a band on a phone. */
export default function Shell({ page, person, onSignOut, plate, band, open, extra, children }) {
  return (
    <div className={`shell ${page}`}>
      <div className="left">
        <header>
          <Link to="/" className="brand">twiggy</Link>
          {person && (
            <nav aria-label="Main">
              {extra}
              <Link to="/" aria-current={page === 'chat' ? 'page' : undefined}>Chat</Link>
              <Link to="/history" className="history-link" aria-current={page === 'history' ? 'page' : undefined}>History</Link>
              <Link to="/profile" aria-current={page === 'profile' ? 'page' : undefined}>My plate</Link>
              <button type="button" onClick={onSignOut}>Log out</button>
            </nav>
          )}
        </header>
        {band}
        {children}
      </div>
      <aside aria-label="Your plate" className={open ? 'cloth open' : 'cloth'}>{plate}</aside>
    </div>
  )
}
