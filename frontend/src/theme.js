import { createTheme } from '@mui/material/styles'

// The colours and corners of every screen, set once here
export const theme = createTheme({
  palette: {
    primary: { main: '#1D4F91', dark: '#143A70' },
    error: { main: '#C62828' }, // only for a refusal and for cancelling
    success: { main: '#0F7A38' }, // only for the veg mark and ratings
    text: { primary: '#1C1C1C', secondary: '#565D66' },
    divider: '#DCE1E7',
    background: { default: '#FFFFFF' },
  },
  shape: { borderRadius: 8 },
  typography: {
    fontFamily: "Figtree, 'Segoe UI', system-ui, sans-serif",
    button: { textTransform: 'none', fontWeight: 700, fontSize: 16 },
  },
  components: {
    MuiButton: {
      defaultProps: { disableElevation: true },
      styleOverrides: { root: { minHeight: 44, padding: '4px 18px' }, sizeLarge: { minHeight: 52, fontSize: 18 } },
    },
    MuiOutlinedInput: {
      styleOverrides: { notchedOutline: { borderColor: '#9FB0C4', borderWidth: 1.5 }, input: { height: 'auto', padding: '13px 16px', fontSize: 17 } },
    },
  },
})
