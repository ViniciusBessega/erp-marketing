import { useEffect } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle, Stack, Typography } from '@mui/material'
import { CampoTexto } from '../../components/CampoTexto'
import type { EdicaoBriefing } from '../../types/campanha'
import type { Briefing } from '../../types/slm'

// Mesmos limites do back (EdicaoBriefingRequest): campo obrigatório e tamanho máximo
const texto = (nome: string, maximo = 500) =>
  z.string().trim().min(1, `Informe ${nome}.`).max(maximo, `Máximo de ${maximo} caracteres.`)

const esquema = z.object({
  mensagemPrincipal: texto('a mensagem principal'),
  chamadaParaAcao: texto('a chamada para ação'),
  publico: texto('o público'),
  objetivo: texto('o objetivo'),
  tomVoz: texto('o tom de voz'),
  promptImagem: texto('a descrição da imagem', 1000),
  // Opcional: em branco, a imagem sai sem letreiro
  tituloImagem: z.string().trim().max(80, 'Máximo de 80 caracteres.'),
})

interface Props {
  aberto: boolean
  briefing: Briefing
  salvando: boolean
  /** Mensagem de erro do servidor (ex.: termo proibido, promoção fora do período) */
  erro: string | null
  aoFechar: () => void
  aoSalvar: (edicao: EdicaoBriefing) => void
}

/**
 * Corrigir os textos do briefing antes de a campanha ir para a IA externa. Só os textos que vão virar a
 * imagem e a legenda são editáveis; produto, rede e formato não mudam aqui.
 */
export function EdicaoBriefingDialog({ aberto, briefing, salvando, erro, aoFechar, aoSalvar }: Props) {
  const { control, handleSubmit, reset } = useForm<EdicaoBriefing>({ resolver: zodResolver(esquema) })

  // Ao abrir, o formulário começa com o texto atual. O efeito roda de novo se o briefing mudar
  // (ex.: um "gerar de novo" terminou), para não editar em cima de um texto velho.
  useEffect(() => {
    if (aberto) {
      reset({
        mensagemPrincipal: briefing.mensagemPrincipal,
        chamadaParaAcao: briefing.chamadaParaAcao,
        publico: briefing.publico,
        objetivo: briefing.objetivo,
        tomVoz: briefing.tomVoz,
        promptImagem: briefing.promptImagem,
        tituloImagem: briefing.tituloImagem ?? '',
      })
    }
  }, [aberto, briefing, reset])

  return (
    <Dialog open={aberto} onClose={aoFechar} fullWidth maxWidth="md">
      {/* handleSubmit só chama aoSalvar se o Zod aprovar todos os campos */}
      <form onSubmit={handleSubmit(aoSalvar)}>
        <DialogTitle>Editar o briefing</DialogTitle>
        <DialogContent dividers>
          <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
            Ajuste os textos do jeito que você quer: é isto que vai para a IA que cria a imagem e a legenda. O
            texto original da IA continua guardado em "Ver o que foi enviado à IA".
          </Typography>
          <Stack spacing={2}>
            <CampoTexto control={control} name="mensagemPrincipal" label="Mensagem principal" multiline minRows={2} />
            <CampoTexto
              control={control}
              name="tituloImagem"
              label="Letreiro da imagem (opcional)"
              helperText="Frase curta, de 2 a 6 palavras, escrita em destaque na imagem para chamar a atenção. Deixe em branco para a imagem sair sem texto."
            />
            <CampoTexto control={control} name="chamadaParaAcao" label="Chamada para ação" multiline />
            <CampoTexto control={control} name="publico" label="Público" multiline />
            <CampoTexto control={control} name="objetivo" label="Objetivo" multiline />
            <CampoTexto control={control} name="tomVoz" label="Tom de voz" multiline />
            <CampoTexto
              control={control}
              name="promptImagem"
              label="Descrição da imagem (vai para a IA de imagens)"
              helperText="Descreva cenário, luz e composição. Não peça logo nem preço: o logo original e a etiqueta de oferta vão à parte para a IA. O único outro texto da imagem é o letreiro."
              multiline
              minRows={3}
            />
          </Stack>
          {erro && (
            <Alert severity="error" sx={{ mt: 2 }}>
              {erro}
            </Alert>
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={aoFechar} disabled={salvando}>
            Cancelar
          </Button>
          <Button type="submit" variant="contained" disabled={salvando}>
            {salvando ? 'Salvando…' : 'Salvar'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
