import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { CssBaseline, ThemeProvider, createTheme } from '@mui/material'
import { ptBR as ptBRMaterial } from '@mui/material/locale'
import { ptBR as ptBRDataGrid } from '@mui/x-data-grid/locales'
import { ptBR as ptBRDatas } from '@mui/x-date-pickers/locales'
import { ptBR as ptBRGraficos } from '@mui/x-charts/locales'
import { LocalizationProvider } from '@mui/x-date-pickers/LocalizationProvider'
import { AdapterDayjs } from '@mui/x-date-pickers/AdapterDayjs'
import 'dayjs/locale/pt-br'
import { AuthProvider } from './auth/AuthProvider'
import App from './App.tsx'

// Tema do MUI com textos internos dos componentes (paginação, DataGrid, calendário, gráficos...) em português
const tema = createTheme(
  { palette: { primary: { main: '#1565c0' } } },
  ptBRMaterial,
  ptBRDataGrid,
  ptBRDatas,
  ptBRGraficos,
)

// Cache das consultas ao servidor. retry: 1 = em caso de falha, tenta só mais uma vez.
const queryClient = new QueryClient({
  defaultOptions: { queries: { retry: 1, refetchOnWindowFocus: false } },
})

// Cada "Provider" disponibiliza algo para toda a árvore de componentes abaixo dele.
// LocalizationProvider diz aos DatePickers que as datas são objetos dayjs, no formato brasileiro.
createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <ThemeProvider theme={tema}>
        <LocalizationProvider dateAdapter={AdapterDayjs} adapterLocale="pt-br">
          <CssBaseline />
          <BrowserRouter>
            <AuthProvider>
              <App />
            </AuthProvider>
          </BrowserRouter>
        </LocalizationProvider>
      </ThemeProvider>
    </QueryClientProvider>
  </StrictMode>,
)
