import { buscarLogo } from '../api/empresa'
import { useBlobUrl } from './useBlobUrl'

/** URL local do logo da empresa, para usar no <img src>. Só busca quando a empresa tem logo. */
export function useLogoUrl(possuiLogo: boolean) {
  return useBlobUrl(['empresa', 'logo'], buscarLogo, possuiLogo)
}
