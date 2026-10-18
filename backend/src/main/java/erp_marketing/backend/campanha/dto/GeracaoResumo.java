package erp_marketing.backend.campanha.dto;

import java.time.LocalDateTime;

/**
 * Uma geração da IA externa sem os bytes da imagem (RNF09). A imagem sai em
 * GET /api/campanhas/{id}/geracoes/{geracaoId}/imagem.
 *
 * @param imagemMime nulo quando a geração tem só a legenda (produto sem foto, RN11)
 */
public record GeracaoResumo(Long id, LocalDateTime criadaEm, String promptEnviado, String legendaGerada,
		String imagemMime, boolean selecionada, Long chamadaId) {
}
