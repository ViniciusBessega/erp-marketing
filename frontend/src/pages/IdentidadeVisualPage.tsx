import { useEffect, useState, type ChangeEvent } from 'react'
import { Link as RouterLink } from 'react-router'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Controller, useForm, type Control } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import {
  Alert,
  Box,
  Button,
  Chip,
  CircularProgress,
  Divider,
  Link,
  MenuItem,
  Paper,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import UploadIcon from '@mui/icons-material/Upload'
import DeleteIcon from '@mui/icons-material/Delete'
import AddIcon from '@mui/icons-material/Add'
import {
  adicionarTermoProibido,
  enviarLogo,
  removerLogo,
  removerTermoProibido,
  salvarIdentidadeVisual,
} from '../api/empresa'
import { mensagemDeErro } from '../api/erros'
import { CampoTexto } from '../components/CampoTexto'
import { Mensagem, type TextoMensagem } from '../components/Mensagem'
import { useEmpresa } from '../hooks/useEmpresa'
import { useLogoUrl } from '../hooks/useLogoUrl'
import { atualizarIconesDoSite } from '../hooks/useMarcaNoNavegador'
import { PAPEIS_COR, TONS_VOZ, type PapelCor } from '../types/empresa'

const TAMANHO_MAXIMO_LOGO = 5 * 1024 * 1024

// Cor vazia ('') = papel sem cor definida
const cor = z.string().regex(/^(#[0-9A-Fa-f]{6})?$/, 'Use o formato #RRGGBB.')

const esquema = z.object({
  slogan: z.string().max(150, 'Máximo de 150 caracteres.'),
  tomVoz: z.enum(['', 'FORMAL', 'DESCONTRAIDO', 'JOVEM', 'TECNICO']),
  tomVozDescricao: z.string(),
  cores: z.object({ PRIMARIA: cor, SECUNDARIA: cor, DESTAQUE: cor }),
})
type DadosIdentidade = z.infer<typeof esquema>

/** RF08, RF09, RF10: logo, cores da marca, tom de voz, slogan e termos proibidos. */
export function IdentidadeVisualPage() {
  const queryClient = useQueryClient()
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)
  const [novoTermo, setNovoTermo] = useState('')
  const { data: empresa, isLoading } = useEmpresa()
  const logoUrl = useLogoUrl(empresa?.possuiLogo ?? false)

  const { control, handleSubmit, reset } = useForm<DadosIdentidade>({
    resolver: zodResolver(esquema),
    defaultValues: { slogan: '', tomVoz: '', tomVozDescricao: '', cores: { PRIMARIA: '', SECUNDARIA: '', DESTAQUE: '' } },
  })

  useEffect(() => {
    if (empresa) {
      // Converte a lista de cores do back num objeto { PRIMARIA: '#...', ... } para o formulário
      const corDe = (papel: PapelCor) => empresa.cores.find((c) => c.papel === papel)?.hex ?? ''
      reset({
        slogan: empresa.slogan ?? '',
        tomVoz: empresa.tomVoz ?? '',
        tomVozDescricao: empresa.tomVozDescricao ?? '',
        cores: { PRIMARIA: corDe('PRIMARIA'), SECUNDARIA: corDe('SECUNDARIA'), DESTAQUE: corDe('DESTAQUE') },
      })
    }
  }, [empresa, reset])

  const ok = (texto: string) => setMensagem({ tipo: 'success', texto })
  const falha = (erro: unknown) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) })
  // Recarrega a empresa (e o logo) do servidor depois de uma alteração
  const recarregar = () => queryClient.invalidateQueries({ queryKey: ['empresa'] })

  const salvar = useMutation({
    mutationFn: (dados: DadosIdentidade) =>
      salvarIdentidadeVisual({
        slogan: dados.slogan,
        tomVoz: dados.tomVoz === '' ? null : dados.tomVoz,
        tomVozDescricao: dados.tomVozDescricao,
        cores: PAPEIS_COR.filter((p) => dados.cores[p.valor] !== '').map((p) => ({
          papel: p.valor,
          hex: dados.cores[p.valor],
        })),
      }),
    onSuccess: (salva) => {
      queryClient.setQueryData(['empresa'], salva)
      ok('Identidade visual salva.')
    },
    onError: falha,
  })

  const logo = useMutation({
    mutationFn: enviarLogo,
    onSuccess: () => {
      recarregar()
      atualizarIconesDoSite() // o ícone da aba passa a usar o logo novo
      ok('Logo atualizado.')
    },
    onError: falha,
  })

  const semLogo = useMutation({
    mutationFn: removerLogo,
    onSuccess: () => {
      recarregar()
      atualizarIconesDoSite()
      ok('Logo removido.')
    },
    onError: falha,
  })

  const adicionarTermo = useMutation({
    mutationFn: adicionarTermoProibido,
    onSuccess: () => {
      setNovoTermo('')
      recarregar()
    },
    onError: falha,
  })

  const removerTermo = useMutation({
    mutationFn: removerTermoProibido,
    onSuccess: recarregar,
    onError: falha,
  })

  function escolherArquivo(evento: ChangeEvent<HTMLInputElement>) {
    const arquivo = evento.target.files?.[0]
    evento.target.value = '' // permite escolher o mesmo arquivo de novo
    if (!arquivo) return
    if (arquivo.size > TAMANHO_MAXIMO_LOGO) {
      setMensagem({ tipo: 'error', texto: 'A imagem deve ter no máximo 5 MB.' })
      return
    }
    logo.mutate(arquivo) // o formato real (JPEG, PNG, WebP) é conferido pelo back-end
  }

  if (isLoading) return <CircularProgress />

  // A identidade visual pertence à empresa: sem empresa cadastrada, não há onde gravar
  if (!empresa) {
    return (
      <Alert severity="warning">
        Cadastre primeiro os{' '}
        <Link component={RouterLink} to="/empresa">
          dados da empresa
        </Link>
        . Depois volte aqui para definir logo, cores e tom de voz.
      </Alert>
    )
  }

  return (
    <Paper sx={{ p: 3, maxWidth: 800 }}>
      <Typography variant="h5" gutterBottom>
        Identidade visual
      </Typography>

      {/* ---------- Logo (RF08) ---------- */}
      <Typography variant="h6">Logo</Typography>
      <Stack direction="row" spacing={3} sx={{ alignItems: 'center', my: 2 }}>
        <Box
          sx={{
            width: 160,
            height: 160,
            border: '1px dashed',
            borderColor: 'divider',
            display: 'grid',
            placeItems: 'center',
            bgcolor: 'grey.50',
          }}
        >
          {logoUrl ? (
            <img src={logoUrl} alt="Logo da empresa" style={{ maxWidth: '100%', maxHeight: '100%' }} />
          ) : (
            <Typography color="text.secondary">Sem logo</Typography>
          )}
        </Box>
        <Stack spacing={1}>
          {/* Button com component="label": clicar no botão abre o seletor de arquivo escondido */}
          <Button variant="outlined" component="label" startIcon={<UploadIcon />} disabled={logo.isPending}>
            Enviar logo
            <input hidden type="file" accept="image/png,image/jpeg,image/webp" onChange={escolherArquivo} />
          </Button>
          {empresa.possuiLogo && (
            <Button color="error" startIcon={<DeleteIcon />} onClick={() => semLogo.mutate()}>
              Remover logo
            </Button>
          )}
          <Typography variant="caption" color="text.secondary">
            PNG, JPEG ou WebP, até 5 MB. O sistema aplica o logo sobre as imagens geradas.
          </Typography>
        </Stack>
      </Stack>

      <Divider sx={{ my: 3 }} />

      {/* ---------- Cores, tom de voz e slogan (RF09, RF10) ---------- */}
      <form onSubmit={handleSubmit((dados) => salvar.mutate(dados))} noValidate>
        <Stack spacing={2}>
          <Typography variant="h6">Cores da marca</Typography>
          <Stack direction="row" spacing={2}>
            {PAPEIS_COR.map((p) => (
              <CampoCor key={p.valor} control={control} papel={p.valor} rotulo={p.rotulo} />
            ))}
          </Stack>

          <Typography variant="h6">Tom de voz e slogan</Typography>
          <CampoTexto control={control} name="tomVoz" label="Tom de voz" select>
            <MenuItem value="">Não definido</MenuItem>
            {TONS_VOZ.map((t) => (
              <MenuItem key={t.valor} value={t.valor}>
                {t.rotulo}
              </MenuItem>
            ))}
          </CampoTexto>
          <CampoTexto
            control={control}
            name="tomVozDescricao"
            label="Como a marca fala (descrição livre)"
            multiline
            minRows={2}
            helperText="Ex.: próxima, alegre, sem gírias, trata o cliente por você"
          />
          <CampoTexto control={control} name="slogan" label="Slogan" />

          <Button type="submit" variant="contained" disabled={salvar.isPending} sx={{ alignSelf: 'flex-start' }}>
            Salvar cores, tom de voz e slogan
          </Button>
        </Stack>
      </form>

      <Divider sx={{ my: 3 }} />

      {/* ---------- Termos proibidos (RF10) ---------- */}
      <Typography variant="h6">Termos proibidos</Typography>
      <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
        Palavras que nunca podem aparecer nas legendas das campanhas.
      </Typography>
      <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap', gap: 1, mb: 2 }}>
        {empresa.termosProibidos.length === 0 && <Typography color="text.secondary">Nenhum termo cadastrado.</Typography>}
        {empresa.termosProibidos.map((t) => (
          <Chip key={t.id} label={t.termo} onDelete={() => removerTermo.mutate(t.id)} />
        ))}
      </Stack>
      <Stack
        direction="row"
        spacing={2}
        component="form"
        onSubmit={(e) => {
          e.preventDefault() // evita o recarregamento da página que o navegador faria
          if (novoTermo.trim()) adicionarTermo.mutate(novoTermo.trim())
        }}
      >
        <TextField
          size="small"
          label="Novo termo"
          value={novoTermo}
          onChange={(e) => setNovoTermo(e.target.value)}
          slotProps={{ htmlInput: { maxLength: 100 } }}
        />
        <Button type="submit" startIcon={<AddIcon />} disabled={adicionarTermo.isPending}>
          Adicionar
        </Button>
      </Stack>

      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Paper>
  )
}

interface PropsCampoCor {
  control: Control<DadosIdentidade>
  papel: PapelCor
  rotulo: string
}

/** Seletor de cor nativo do navegador (<input type="color">) + campo de texto com o hexadecimal. */
function CampoCor({ control, papel, rotulo }: PropsCampoCor) {
  return (
    <Controller
      control={control}
      name={`cores.${papel}`}
      render={({ field, fieldState }) => (
        <Stack spacing={1} sx={{ flex: 1 }}>
          <Typography variant="body2">{rotulo}</Typography>
          <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
            <input
              type="color"
              value={field.value || '#ffffff'}
              onChange={(e) => field.onChange(e.target.value.toUpperCase())}
              style={{ width: 48, height: 40, border: 'none', background: 'none', cursor: 'pointer' }}
            />
            <TextField
              size="small"
              placeholder="Sem cor"
              value={field.value}
              onChange={(e) => field.onChange(e.target.value)}
              error={!!fieldState.error}
              helperText={fieldState.error?.message}
            />
          </Stack>
          {field.value && (
            <Button size="small" onClick={() => field.onChange('')} sx={{ alignSelf: 'flex-start' }}>
              Limpar
            </Button>
          )}
        </Stack>
      )}
    />
  )
}
