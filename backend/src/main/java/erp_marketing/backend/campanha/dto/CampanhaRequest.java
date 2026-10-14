package erp_marketing.backend.campanha.dto;

import erp_marketing.backend.campanha.entity.CanalAlvo;
import erp_marketing.backend.campanha.entity.FormatoCampanha;
import erp_marketing.backend.campanha.entity.OrigemCampanha;
import erp_marketing.backend.campanha.entity.RedeSocialCampanha;
import jakarta.validation.constraints.NotNull;

/**
 * Pedido de campanha (RF50): loja, canal-alvo, rede e formato obrigatórios; produto OU categoria opcionais
 * (com categoria, a SLM escolhe o produto dentro dela; sem nenhum, a SLM escolhe entre os produtos com saldo).
 *
 * @param origem opcional: MANUAL (padrão), SUGESTAO_SLM (veio de uma sugestão) ou DATA_COMEMORATIVA
 */
public record CampanhaRequest(
		@NotNull(message = "Escolha a loja.") Long lojaId,
		@NotNull(message = "Escolha o canal-alvo.") CanalAlvo canalAlvo,
		@NotNull(message = "Escolha a rede social.") RedeSocialCampanha redeSocial,
		@NotNull(message = "Escolha o formato.") FormatoCampanha formato,
		Long produtoId,
		Long categoriaId,
		Long dataComemorativaId,
		OrigemCampanha origem) {
}
