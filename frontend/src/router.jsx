import { useEffect, useState } from 'react'

/** Three pages need no library: remember the address, and change it without loading the page again. */
export function goTo(path) {
  window.history.pushState(null, '', path)
  window.dispatchEvent(new PopStateEvent('popstate'))
}

export function usePath() {
  const [path, setPath] = useState(window.location.pathname)
  useEffect(() => {
    const update = () => setPath(window.location.pathname)
    window.addEventListener('popstate', update)
    return () => window.removeEventListener('popstate', update)
  }, [])
  return path
}

export function Link({ to, children, ...rest }) {
  function follow(event) {
    if (event.ctrlKey || event.metaKey || event.shiftKey) return // the person wants a new tab
    event.preventDefault()
    goTo(to)
  }
  return <a href={to} onClick={follow} {...rest}>{children}</a>
}
