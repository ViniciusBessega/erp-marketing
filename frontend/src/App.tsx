import { Route, Routes } from 'react-router'
import { RotaProtegida } from './auth/RotaProtegida'
import { Layout } from './components/Layout'
import { AnalisesPage } from './pages/analises/AnalisesPage'
import { CalendarioPage } from './pages/calendario/CalendarioPage'
import { CampanhaPage } from './pages/campanhas/CampanhaPage'
import { CampanhasPage } from './pages/campanhas/CampanhasPage'
import { NovaCampanhaPage } from './pages/campanhas/NovaCampanhaPage'
import { ResultadosPage } from './pages/campanhas/ResultadosPage'
import { CategoriasPage } from './pages/CategoriasPage'
import { ClientePage } from './pages/clientes/ClientePage'
import { ClientesPage } from './pages/clientes/ClientesPage'
import { ConfiguracoesPage } from './pages/ConfiguracoesPage'
import { EmpresaPage } from './pages/EmpresaPage'
import { EstoquePage } from './pages/estoque/EstoquePage'
import { ProdutosParadosPage } from './pages/estoque/ProdutosParadosPage'
import { ComparacaoPage } from './pages/ia/ComparacaoPage'
import { ImpressaoEnviosPage } from './pages/ia/ImpressaoEnviosPage'
import { InteligenciaArtificialPage } from './pages/ia/InteligenciaArtificialPage'
import { IdentidadeVisualPage } from './pages/IdentidadeVisualPage'
import { ImportacaoPage } from './pages/importacao/ImportacaoPage'
import { ImportacoesPage } from './pages/importacao/ImportacoesPage'
import { NovaImportacaoPage } from './pages/importacao/NovaImportacaoPage'
import { InicioPage } from './pages/InicioPage'
import { LojasPage } from './pages/lojas/LojasPage'
import { LoginPage } from './pages/LoginPage'
import { MinhaSenhaPage } from './pages/MinhaSenhaPage'
import { NaoEncontradaPage, SemPermissaoPage } from './pages/PaginasSimples'
import { ProdutoPage } from './pages/produtos/ProdutoPage'
import { ProdutosPage } from './pages/produtos/ProdutosPage'
import { UsuariosPage } from './pages/usuarios/UsuariosPage'
import { NovaVendaPage } from './pages/vendas/NovaVendaPage'
import { VendaPage } from './pages/vendas/VendaPage'
import { VendasPage } from './pages/vendas/VendasPage'

/**
 * Mapa de rotas. As rotas aninhadas herdam as de fora:
 * RotaProtegida (exige login) → Layout (menu e barra) → RotaProtegida perfil=ADMINISTRADOR → telas de admin.
 */
export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />

      <Route element={<RotaProtegida />}>
        {/* Página de impressão: fica fora do Layout para o menu e a barra de cima não saírem no papel */}
        <Route element={<RotaProtegida perfil="ADMINISTRADOR" />}>
          <Route path="/ia/envios/imprimir" element={<ImpressaoEnviosPage />} />
        </Route>
        <Route element={<Layout />}>
          <Route path="/" element={<InicioPage />} />
          <Route path="/minha-senha" element={<MinhaSenhaPage />} />
          <Route path="/sem-permissao" element={<SemPermissaoPage />} />
          {/* Produtos e estoque: todos consultam; os botões de alteração só aparecem para o Administrador */}
          <Route path="/produtos" element={<ProdutosPage />} />
          <Route path="/produtos/:id" element={<ProdutoPage />} />
          <Route path="/estoque" element={<EstoquePage />} />
          {/* Vendas e clientes: os dois perfis. O back limita o Operador às lojas dele; os botões só do Administrador ficam escondidos */}
          <Route path="/vendas" element={<VendasPage />} />
          <Route path="/vendas/nova" element={<NovaVendaPage />} />
          <Route path="/vendas/:id" element={<VendaPage />} />
          <Route path="/clientes" element={<ClientesPage />} />
          <Route path="/clientes/:id" element={<ClientePage />} />

          <Route element={<RotaProtegida perfil="ADMINISTRADOR" />}>
            <Route path="/produtos/novo" element={<ProdutoPage />} />
            <Route path="/analises" element={<AnalisesPage />} />
            <Route path="/produtos-parados" element={<ProdutosParadosPage />} />
            <Route path="/calendario" element={<CalendarioPage />} />
            {/* Campanhas e IA: só o Administrador gera campanhas (RN14) */}
            <Route path="/campanhas" element={<CampanhasPage />} />
            <Route path="/campanhas/nova" element={<NovaCampanhaPage />} />
            <Route path="/campanhas/resultados" element={<ResultadosPage />} />
            <Route path="/campanhas/:id" element={<CampanhaPage />} />
            <Route path="/ia" element={<InteligenciaArtificialPage />} />
            <Route path="/ia/comparacoes/:id" element={<ComparacaoPage />} />
            <Route path="/categorias" element={<CategoriasPage />} />
            <Route path="/lojas" element={<LojasPage />} />
            <Route path="/importacoes" element={<ImportacoesPage />} />
            <Route path="/importacoes/nova" element={<NovaImportacaoPage />} />
            <Route path="/importacoes/:id" element={<ImportacaoPage />} />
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
