import { buscarLogo, type VarianteLogo } from '../api/empresa'
import { useBlobUrl } from './useBlobUrl'

/** URL local do logo da empresa, para usar no <img src>. Só busca quando a empresa tem esse logo. */
export function useLogoUrl(possuiLogo: boolean, variante: VarianteLogo = 'PRINCIPAL') {
  // Cada versão tem a sua chave no cache: trocar uma não apaga a outra
  return useBlobUrl(['empresa', 'logo', variante], () => buscarLogo(variante), possuiLogo)
}
