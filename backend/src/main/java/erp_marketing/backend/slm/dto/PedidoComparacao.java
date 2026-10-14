package erp_marketing.backend.slm.dto;

import erp_marketing.backend.campanha.entity.CanalAlvo;
import erp_marketing.backend.campanha.entity.FormatoCampanha;
import erp_marketing.backend.campanha.entity.RedeSocialCampanha;

/** O pedido de briefing comparado, com os nomes para a tela e para o artigo. Gravado em comparacao_slm.pedido. */
public record PedidoComparacao(Long lojaId, String lojaNome, CanalAlvo canalAlvo, RedeSocialCampanha redeSocial,
		FormatoCampanha formato, Long produtoId, String produtoNome, Long categoriaId, String categoriaNome,
		Long dataComemorativaId, String dataComemorativaNome) {
}
