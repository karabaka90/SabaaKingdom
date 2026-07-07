import { createTheme } from '@mui/material/styles';

const yomnaTheme = createTheme({
  palette: {
    mode: 'light',
    primary: {
      main: '#0F6B5A',
      light: '#13856F',
      dark: '#0A5245',
      contrastText: '#FFFFFF',
    },
    secondary: {
      main: '#C89B3C',
      light: '#D4AD5A',
      dark: '#A67E2E',
      contrastText: '#FFFFFF',
    },
    success: {
      main: '#0F6B5A',
      light: '#E8F5F1',
    },
    warning: {
      main: '#C89B3C',
      light: '#FFF8EB',
    },
    error: {
      main: '#C0392B',
      light: '#FDEEEE',
    },
    background: {
      default: '#FAF8F2',
      paper: '#FFFDF8',
    },
    text: {
      primary: '#1A1612',
      secondary: '#5C5348',
    },
    divider: 'rgba(15, 107, 90, 0.12)',
  },
  typography: {
    fontFamily: '"Inter", "Segoe UI", sans-serif',
    h1: { fontFamily: '"Playfair Display", Georgia, serif', fontWeight: 600, letterSpacing: '-0.02em' },
    h2: { fontFamily: '"Playfair Display", Georgia, serif', fontWeight: 600 },
    h3: { fontFamily: '"Playfair Display", Georgia, serif', fontWeight: 600 },
    h4: { fontFamily: '"Playfair Display", Georgia, serif', fontWeight: 600 },
    h5: { fontFamily: '"Playfair Display", Georgia, serif', fontWeight: 600 },
    h6: { fontFamily: '"Playfair Display", Georgia, serif', fontWeight: 600 },
    subtitle2: { letterSpacing: '0.12em', textTransform: 'uppercase', fontSize: '0.6875rem', fontWeight: 600 },
    button: { textTransform: 'none', fontWeight: 500 },
  },
  shape: {
    borderRadius: 20,
  },
  components: {
    MuiCssBaseline: {
      styleOverrides: {
        '.yomna-luxury-page': {
          fontFamily: '"Inter", "Segoe UI", sans-serif',
        },
      },
    },
    MuiPaper: {
      styleOverrides: {
        root: {
          backgroundImage: 'none',
        },
      },
    },
    MuiOutlinedInput: {
      styleOverrides: {
        root: {
          borderRadius: 16,
          backgroundColor: '#FFFFFF',
        },
      },
    },
    MuiFormLabel: {
      styleOverrides: {
        root: {
          fontSize: '0.8125rem',
          fontWeight: 500,
        },
      },
    },
    MuiCheckbox: {
      styleOverrides: {
        root: {
          color: '#C89B3C',
          '&.Mui-checked': { color: '#0F6B5A' },
        },
      },
    },
  },
});

export default yomnaTheme;
