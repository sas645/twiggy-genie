import { Link } from './router.jsx'

/** The frame of every page: text on the left on white, your plate on the right on a checked cloth. */
export default function Shell({ page, person, onSignOut, plate, bar, open, children }) {
  return (
    <div className={`shell ${page}`}>
      <div className="left">
        <header>
          <Link to="/" className="brand">twiggy</Link>
          {person && (
            <nav aria-label="Main">
              <Link to="/" aria-current={page === 'chat' ? 'page' : undefined}>Chat</Link>
              <Link to="/profile" aria-current={page === 'profile' ? 'page' : undefined}>Your plate</Link>
              <button type="button" className="quiet" onClick={onSignOut}>Log out</button>
            </nav>
          )}
        </header>
        {children}
      </div>
      {bar}
      <aside aria-label="Your plate" className={open ? 'cloth open' : 'cloth'}>{plate}</aside>
    </div>
  )
}
