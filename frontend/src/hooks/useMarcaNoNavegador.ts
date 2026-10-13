import { useEffect } from 'react'
import type { Empresa } from '../types/empresa'
import { corDaMarca, COR_PADRAO } from '../utils/cores'
import { useEmpresa } from './useEmpresa'

/** Troca o atributo de uma tag do <head> (ex.: o href de um <link>), se ela existir no index.html. */
function definirNoHead(seletor: string, atributo: string, valor: string) {
  document.head.querySelector(seletor)?.setAttribute(atributo, valor)
}

/**
 * Aponta os ícones do <head> para uma nova versão ("?v=..."). Um endereço novo obriga o navegador a buscar
 * o ícone de novo, em vez de usar o que ele guardou. Chamado também depois de trocar o logo.
 */
export function atualizarIconesDoSite() {
  const versao = `?v=${Date.now()}`
  definirNoHead('link[rel="icon"][sizes="32x32"]', 'href', `/api/publico/icone-32.png${versao}`)
  definirNoHead('link[rel="icon"][sizes="192x192"]', 'href', `/api/publico/icone-192.png${versao}`)
  definirNoHead('link[rel="apple-touch-icon"]', 'href', `/api/publico/apple-touch-icon.png${versao}`)
  definirNoHead('link[rel="manifest"]', 'href', `/api/publico/manifest.webmanifest${versao}`)
}

function aplicarMarca(empresa: Empresa | null) {
  const nome = empresa?.nome ?? 'ERP Marketing'
  document.title = nome
  definirNoHead('meta[name="apple-mobile-web-app-title"]', 'content', nome)
  definirNoHead('meta[name="theme-color"]', 'content', corDaMarca(empresa, 'PRIMARIA') ?? COR_PADRAO)
  atualizarIconesDoSite()
}

/**
 * Personaliza a aba do navegador com a marca da empresa: título, cor do tema e ícones.
 * É um efeito colateral sem tela: por isso o hook não devolve nada, só usa useEffect.
 * O efeito só roda quando os dados da empresa mudam de verdade: o TanStack Query mantém o mesmo objeto
 * "empresa" se uma nova busca trouxer exatamente os mesmos dados.
 */
export function useMarcaNoNavegador() {
  const { data: empresa, isSuccess } = useEmpresa()

  useEffect(() => {
    if (isSuccess) aplicarMarca(empresa)
  }, [empresa, isSuccess])
}
