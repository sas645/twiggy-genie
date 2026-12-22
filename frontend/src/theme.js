import { createTheme } from '@mui/material/styles'

// The colours and corners of every screen, set once here
export const theme = createTheme({
  palette: {
    primary: { main: '#1D4F91', dark: '#143A70' },
    error: { main: '#C62828' }, // only for a refusal
    success: { main: '#0F7A38' }, // only for the veg mark and ratings
    text: { primary: '#1C1C1C', secondary: '#565D66' },
    divider: '#DCE1E7',
    background: { default: '#FFFFFF' },
  },
  shape: { borderRadius: 8 },
  typography: {
    fontFamily: 'Figtree, system-ui, sans-serif',
    button: { textTransform: 'none', fontWeight: 600 },
  },
})
