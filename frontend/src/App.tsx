import { Route, Routes } from 'react-router'
import { RotaProtegida } from './auth/RotaProtegida'
import { Layout } from './components/Layout'
import { ConfiguracoesPage } from './pages/ConfiguracoesPage'
import { EmpresaPage } from './pages/EmpresaPage'
import { IdentidadeVisualPage } from './pages/IdentidadeVisualPage'
import { InicioPage } from './pages/InicioPage'
import { LoginPage } from './pages/LoginPage'
import { MinhaSenhaPage } from './pages/MinhaSenhaPage'
import { NaoEncontradaPage, SemPermissaoPage } from './pages/PaginasSimples'
import { UsuariosPage } from './pages/usuarios/UsuariosPage'

/**
 * Mapa de rotas. As rotas aninhadas herdam as de fora:
 * RotaProtegida (exige login) → Layout (menu e barra) → RotaProtegida perfil=ADMINISTRADOR → telas de admin.
 */
export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />

      <Route element={<RotaProtegida />}>
        <Route element={<Layout />}>
          <Route path="/" element={<InicioPage />} />
          <Route path="/minha-senha" element={<MinhaSenhaPage />} />
          <Route path="/sem-permissao" element={<SemPermissaoPage />} />

          <Route element={<RotaProtegida perfil="ADMINISTRADOR" />}>
            <Route path="/usuarios" element={<UsuariosPage />} />
            <Route path="/empresa" element={<EmpresaPage />} />
            <Route path="/identidade-visual" element={<IdentidadeVisualPage />} />
            <Route path="/configuracoes" element={<ConfiguracoesPage />} />
          </Route>

          <Route path="*" element={<NaoEncontradaPage />} />
        </Route>
      </Route>
    </Routes>
  )
}
