import { useEffect, useState } from 'react'
import Button from '@mui/material/Button'
import Container from '@mui/material/Container'
import Typography from '@mui/material/Typography'

const MESSAGES = {
  checking: 'Checking if the kitchen is awake…',
  awake: 'The kitchen is awake. Ordering opens soon.',
  silent: 'The kitchen didn’t answer. It can take a minute to wake up.',
}

// T00: shows that the page and the Java program reach each other. T11 replaces this with the real screens.
export default function App() {
  const [kitchen, setKitchen] = useState('checking')

  async function check() {
    setKitchen('checking')
    try {
      const answer = await fetch('/api/health')
      setKitchen(answer.ok ? 'awake' : 'silent')
    } catch {
      setKitchen('silent')
    }
  }

  useEffect(() => {
    check()
  }, [])

  return (
    <Container component="main" maxWidth="sm" sx={{ py: 8 }}>
      <Typography component="h1" variant="h3" color="primary">
        twiggy
      </Typography>
      <Typography role="status" sx={{ mt: 2 }}>
        {MESSAGES[kitchen]}
      </Typography>
      {kitchen === 'silent' && (
        <Button variant="contained" onClick={check} sx={{ mt: 3 }}>
          Try again
        </Button>
      )}
    </Container>
  )
}
