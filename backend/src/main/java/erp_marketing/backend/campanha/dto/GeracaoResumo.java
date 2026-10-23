package erp_marketing.backend.campanha.dto;

import java.time.LocalDateTime;

import erp_marketing.backend.configuracao.entity.PosicaoLogo;
import erp_marketing.backend.empresa.entity.VarianteLogo;

/**
 * Uma geração da IA externa sem os bytes da imagem (RNF09). A imagem sai em
 * GET /api/campanhas/{id}/geracoes/{geracaoId}/imagem.
 *
 * @param imagemMime      nulo quando a geração tem só a legenda (produto sem foto, RN11)
 * @param logoAjustavel   a geração guardou a imagem sem o logo: dá para trocar posição, tamanho e versão dele
 * @param logoPosicao     como o logo está aplicado agora (nulos sem logo)
 * @param logoTamanho     % do lado menor da imagem
 * @param etiquetaPosicao canto da etiqueta de oferta, que o logo não pode ocupar (nulo sem promoção)
 */
public record GeracaoResumo(Long id, LocalDateTime criadaEm, String promptEnviado, String legendaGerada,
		String imagemMime, boolean selecionada, Long chamadaId, boolean logoAjustavel, PosicaoLogo logoPosicao,
		Short logoTamanho, VarianteLogo logoVariante, PosicaoLogo etiquetaPosicao) {
}
