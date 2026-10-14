import type { ReactNode } from 'react'
import { NavLink, Outlet } from 'react-router'
import {
  AppBar,
  Box,
  Button,
  Drawer,
  List,
  ListItemButton,
  ListItemIcon,
  ListItemText,
  Toolbar,
  Typography,
} from '@mui/material'
import HomeIcon from '@mui/icons-material/Home'
import PeopleIcon from '@mui/icons-material/People'
import StoreIcon from '@mui/icons-material/Store'
import PaletteIcon from '@mui/icons-material/Palette'
import SettingsIcon from '@mui/icons-material/Settings'
import KeyIcon from '@mui/icons-material/Key'
import LogoutIcon from '@mui/icons-material/Logout'
import InventoryIcon from '@mui/icons-material/Inventory2'
import WarehouseIcon from '@mui/icons-material/Warehouse'
import HourglassIcon from '@mui/icons-material/HourglassBottom'
import AccountTreeIcon from '@mui/icons-material/AccountTree'
import StorefrontIcon from '@mui/icons-material/Storefront'
import PointOfSaleIcon from '@mui/icons-material/PointOfSale'
import ContactsIcon from '@mui/icons-material/Contacts'
import UploadFileIcon from '@mui/icons-material/UploadFile'
import InsightsIcon from '@mui/icons-material/Insights'
import EventIcon from '@mui/icons-material/Event'
import CampaignIcon from '@mui/icons-material/Campaign'
import PsychologyIcon from '@mui/icons-material/Psychology'
import { useAuth } from '../auth/useAuth'
import { AvisoCargaIa } from './AvisoCargaIa'
import { TarefasIa } from './TarefasIa'
import { useEmpresa } from '../hooks/useEmpresa'
import { useMarcaNoNavegador } from '../hooks/useMarcaNoNavegador'

const LARGURA_MENU = 240

interface ItemMenu {
  rotulo: string
  caminho: string
  icone: ReactNode
  somenteAdmin: boolean
}

const ITENS_MENU: ItemMenu[] = [
  { rotulo: 'Início', caminho: '/', icone: <HomeIcon />, somenteAdmin: false },
  { rotulo: 'Vendas', caminho: '/vendas', icone: <PointOfSaleIcon />, somenteAdmin: false },
  { rotulo: 'Clientes', caminho: '/clientes', icone: <ContactsIcon />, somenteAdmin: false },
  { rotulo: 'Produtos', caminho: '/produtos', icone: <InventoryIcon />, somenteAdmin: false },
  { rotulo: 'Estoque', caminho: '/estoque', icone: <WarehouseIcon />, somenteAdmin: false },
  { rotulo: 'Análises', caminho: '/analises', icone: <InsightsIcon />, somenteAdmin: true },
  { rotulo: 'Produtos parados', caminho: '/produtos-parados', icone: <HourglassIcon />, somenteAdmin: true },
  { rotulo: 'Campanhas', caminho: '/campanhas', icone: <CampaignIcon />, somenteAdmin: true },
  { rotulo: 'Calendário comercial', caminho: '/calendario', icone: <EventIcon />, somenteAdmin: true },
  { rotulo: 'Inteligência artificial', caminho: '/ia', icone: <PsychologyIcon />, somenteAdmin: true },
  { rotulo: 'Categorias', caminho: '/categorias', icone: <AccountTreeIcon />, somenteAdmin: true },
  { rotulo: 'Lojas', caminho: '/lojas', icone: <StorefrontIcon />, somenteAdmin: true },
  { rotulo: 'Importação', caminho: '/importacoes', icone: <UploadFileIcon />, somenteAdmin: true },
  { rotulo: 'Usuários', caminho: '/usuarios', icone: <PeopleIcon />, somenteAdmin: true },
  { rotulo: 'Dados da empresa', caminho: '/empresa', icone: <StoreIcon />, somenteAdmin: true },
  { rotulo: 'Identidade visual', caminho: '/identidade-visual', icone: <PaletteIcon />, somenteAdmin: true },
  { rotulo: 'Configurações', caminho: '/configuracoes', icone: <SettingsIcon />, somenteAdmin: true },
  { rotulo: 'Minha senha', caminho: '/minha-senha', icone: <KeyIcon />, somenteAdmin: false },
]

/** Moldura das telas logadas: barra superior, menu lateral e, no meio, a tela da rota atual. */
export function Layout() {
  const { usuario, ehAdministrador, sair } = useAuth()
  const { data: empresa } = useEmpresa()
  // Título da aba, cor do tema e ícones do site com a marca da empresa
  useMarcaNoNavegador()

  // O Operador só vê os itens liberados para ele (RN29: Configurações só para Administrador)
  const itensVisiveis = ITENS_MENU.filter((item) => ehAdministrador || !item.somenteAdmin)

  return (
    <Box sx={{ display: 'flex' }}>
      <AppBar position="fixed" sx={{ zIndex: (tema) => tema.zIndex.drawer + 1 }}>
        <Toolbar>
          <Typography variant="h6" sx={{ flexGrow: 1 }}>
            {empresa?.nome ?? 'ERP Marketing'}
          </Typography>
          {/* Pedidos à IA em segundo plano: só o Administrador gera campanhas */}
          {ehAdministrador && <TarefasIa />}
          <Typography sx={{ mr: 2 }}>
            {usuario?.nome} ({usuario?.perfil === 'ADMINISTRADOR' ? 'Administrador' : 'Operador'})
          </Typography>
          <Button color="inherit" startIcon={<LogoutIcon />} onClick={sair}>
            Sair
          </Button>
        </Toolbar>
      </AppBar>

      <Drawer
        variant="permanent"
        sx={{
          width: LARGURA_MENU,
          flexShrink: 0,
          '& .MuiDrawer-paper': { width: LARGURA_MENU, boxSizing: 'border-box' },
        }}
      >
        <Toolbar />
        <List>
          {/* .map transforma cada item da lista num componente; "key" ajuda o React a identificá-los */}
          {itensVisiveis.map((item) => (
            <ListItemButton key={item.caminho} component={NavLink} to={item.caminho} end={item.caminho === '/'}>
              <ListItemIcon>{item.icone}</ListItemIcon>
              <ListItemText primary={item.rotulo} />
            </ListItemButton>
          ))}
        </List>
      </Drawer>

      <Box component="main" sx={{ flexGrow: 1, p: 3 }}>
        <Toolbar />
        {/* Só monta para o Administrador: o Operador não tem acesso à IA e a consulta daria 403 */}
        {ehAdministrador && <AvisoCargaIa />}
        <Outlet />
      </Box>
    </Box>
  )
}
