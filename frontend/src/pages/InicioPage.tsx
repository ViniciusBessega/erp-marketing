import type { ReactElement, ReactNode } from 'react'
import { Link as RouterLink } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import { Alert, Box, Button, Chip, Grid, Link, Paper, Stack, Typography } from '@mui/material'
import ContactsIcon from '@mui/icons-material/Contacts'
import FacebookIcon from '@mui/icons-material/Facebook'
import InstagramIcon from '@mui/icons-material/Instagram'
import InventoryIcon from '@mui/icons-material/Inventory2'
import LanguageIcon from '@mui/icons-material/Language'
import PointOfSaleIcon from '@mui/icons-material/PointOfSale'
import WarehouseIcon from '@mui/icons-material/Warehouse'
import { buscarAlertasEstoque } from '../api/estoque'
import { useAuth } from '../auth/useAuth'
import { useEmpresa } from '../hooks/useEmpresa'
import { useLogoUrl } from '../hooks/useLogoUrl'
import { PainelIndicadores } from './analises/PainelIndicadores'
import { REDES_SOCIAIS, TONS_VOZ, type Empresa, type RedeSocial } from '../types/empresa'
import { corDaMarca, corDoTextoSobre, COR_PADRAO } from '../utils/cores'

const ICONE_REDE: Record<RedeSocial, ReactElement> = {
  INSTAGRAM: <InstagramIcon />,
  FACEBOOK: <FacebookIcon />,
  TIKTOK: <LanguageIcon />,
  OUTRA: <LanguageIcon />,
}

/** Faixa do topo com a marca: logo, nome, slogan e segmento sobre as cores da empresa. */
function CabecalhoEmpresa({ empresa }: { empresa: Empresa }) {
  const logoUrl = useLogoUrl(empresa.possuiLogo)
  const primaria = corDaMarca(empresa, 'PRIMARIA') ?? COR_PADRAO
  // Degradê da cor primária para a secundária (ou só a primária, se não houver secundária)
  const secundaria = corDaMarca(empresa, 'SECUNDARIA') ?? primaria
  const corTexto = corDoTextoSobre(primaria)

  return (
    <Paper
      sx={{
        p: { xs: 3, md: 4 },
        background: `linear-gradient(135deg, ${primaria} 0%, ${secundaria} 100%)`,
        color: corTexto,
      }}
    >
      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={3} sx={{ alignItems: 'center' }}>
        {logoUrl && (
          // Caixa branca atrás do logo: ele fica visível qualquer que seja a cor da marca
          <Box
            sx={{
              bgcolor: 'white',
              borderRadius: 2,
              p: 1.5,
              width: 120,
              height: 120,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              flexShrink: 0,
              boxShadow: 2,
            }}
          >
            <Box component="img" src={logoUrl} alt={`Logo ${empresa.nome}`} sx={{ maxWidth: '100%', maxHeight: '100%' }} />
          </Box>
        )}
        <Box sx={{ textAlign: { xs: 'center', sm: 'left' } }}>
          <Typography variant="h4" component="h1" sx={{ fontWeight: 700 }}>
            {empresa.nome}
          </Typography>
          {empresa.slogan && (
            <Typography variant="h6" sx={{ fontStyle: 'italic', opacity: 0.9 }}>
              “{empresa.slogan}”
            </Typography>
          )}
          {empresa.segmento && (
            <Chip
              label={empresa.segmento}
              size="small"
              sx={{ mt: 1, color: corTexto, borderColor: corTexto }}
              variant="outlined"
            />
          )}
        </Box>
      </Stack>
    </Paper>
  )
}

/** Bloco de informação da empresa, só mostrado se houver conteúdo. */
function Informacao({ titulo, children }: { titulo: string; children: ReactNode }) {
  return (
    <Grid size={{ xs: 12, md: 6 }}>
      <Typography variant="overline" color="text.secondary">
        {titulo}
      </Typography>
      <Typography component="div" sx={{ whiteSpace: 'pre-line' }}>
        {children}
      </Typography>
    </Grid>
  )
}

/** Tela inicial com a identidade da empresa e, para o Administrador, o painel de indicadores (RF40). */
export function InicioPage() {
  const { usuario, ehAdministrador } = useAuth()
  const { data: empresa, isLoading } = useEmpresa()
  // RF22: alerta de produtos abaixo do estoque mínimo nas lojas que o usuário vê
  const { data: alertas } = useQuery({ queryKey: ['alertas-estoque'], queryFn: buscarAlertasEstoque })

  // Os atalhos usam a cor de destaque da marca (ou a primária)
  const destaque = corDaMarca(empresa, 'DESTAQUE') ?? corDaMarca(empresa, 'PRIMARIA') ?? COR_PADRAO
  const estiloAtalho = {
    bgcolor: destaque,
    color: corDoTextoSobre(destaque),
    '&:hover': { bgcolor: destaque, filter: 'brightness(0.9)' },
  }
  const tomVoz = TONS_VOZ.find((t) => t.valor === empresa?.tomVoz)?.rotulo

  return (
    <Stack spacing={3}>
      {empresa && <CabecalhoEmpresa empresa={empresa} />}

      <Paper sx={{ p: 3 }}>
        <Typography variant="h5" gutterBottom>
          Olá, {usuario?.nome}!
        </Typography>
        <Typography color="text.secondary" sx={{ mb: 2 }}>
          {empresa ? `Bem-vindo ao sistema da ${empresa.nome}.` : 'Bem-vindo ao ERP de marketing.'} O que vamos fazer
          hoje?
        </Typography>
        <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap', rowGap: 1 }}>
          <Button variant="contained" sx={estiloAtalho} startIcon={<PointOfSaleIcon />} component={RouterLink} to="/vendas/nova">
            Nova venda
          </Button>
          <Button variant="outlined" startIcon={<ContactsIcon />} component={RouterLink} to="/clientes">
            Clientes
          </Button>
          <Button variant="outlined" startIcon={<InventoryIcon />} component={RouterLink} to="/produtos">
            Produtos
          </Button>
          <Button variant="outlined" startIcon={<WarehouseIcon />} component={RouterLink} to="/estoque">
            Estoque
          </Button>
        </Stack>

        {/* Renderização condicional: o aviso só aparece se as três condições forem verdadeiras */}
        {ehAdministrador && !isLoading && !empresa && (
          <Alert severity="info" sx={{ mt: 3 }}>
            Primeiro passo: cadastre os{' '}
            <Link component={RouterLink} to="/empresa">
              dados da empresa
            </Link>
            . Depois defina a identidade visual (logo, cores e tom de voz).
          </Alert>
        )}
        {ehAdministrador && empresa && !empresa.possuiLogo && (
          <Alert severity="info" sx={{ mt: 3 }}>
            Envie o logo da empresa em{' '}
            <Link component={RouterLink} to="/identidade-visual">
              Identidade visual
            </Link>
            : ele aparece aqui e vira o ícone do sistema no navegador e no celular.
          </Alert>
        )}

        {!!alertas?.abaixoDoMinimo && (
          <Alert severity="warning" sx={{ mt: 3 }}>
            {alertas.abaixoDoMinimo === 1
              ? '1 produto está abaixo do estoque mínimo. '
              : `${alertas.abaixoDoMinimo} produtos estão abaixo do estoque mínimo. `}
            <Link component={RouterLink} to="/estoque?situacao=ABAIXO_MINIMO">
              Ver no estoque
            </Link>
          </Alert>
        )}
      </Paper>

      {/* RF40: o painel é só do Administrador (as análises servem ao marketing) */}
      {ehAdministrador && <PainelIndicadores />}

      {empresa && (empresa.descricao || empresa.publicoAlvo || tomVoz || empresa.redesSociais.length > 0) && (
        <Paper sx={{ p: 3 }}>
          <Typography variant="h6" gutterBottom>
            Sobre a empresa
          </Typography>
          <Grid container spacing={3}>
            {empresa.descricao && <Informacao titulo="O negócio">{empresa.descricao}</Informacao>}
            {empresa.publicoAlvo && <Informacao titulo="Público-alvo">{empresa.publicoAlvo}</Informacao>}
            {tomVoz && (
              <Informacao titulo="Tom de voz da marca">
                {tomVoz}
                {empresa.tomVozDescricao && ` — ${empresa.tomVozDescricao}`}
              </Informacao>
            )}
            {empresa.redesSociais.length > 0 && (
              <Informacao titulo="Redes sociais">
                <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap', rowGap: 1, mt: 0.5 }}>
                  {empresa.redesSociais.map((r) => (
                    // Chip como link: abre o perfil numa nova aba
                    <Chip
                      key={r.link}
                      icon={ICONE_REDE[r.rede]}
                      label={r.rede === 'OUTRA' ? r.endereco : REDES_SOCIAIS.find((x) => x.valor === r.rede)?.rotulo}
                      component="a"
                      href={r.link}
                      target="_blank"
                      rel="noopener noreferrer"
                      clickable
                      variant="outlined"
                    />
                  ))}
                </Stack>
              </Informacao>
            )}
          </Grid>
        </Paper>
      )}
    </Stack>
  )
}
