package erp_marketing.backend.campanha.dto;

import java.time.LocalDateTime;

import erp_marketing.backend.campanha.entity.Campanha;
import erp_marketing.backend.campanha.entity.CanalAlvo;
import erp_marketing.backend.campanha.entity.FormatoCampanha;
import erp_marketing.backend.campanha.entity.OrigemCampanha;
import erp_marketing.backend.campanha.entity.RedeSocialCampanha;
import erp_marketing.backend.campanha.entity.StatusCampanha;

/** Campanha na listagem (RF57). */
public record CampanhaResumo(Long id, LocalDateTime criadaEm, StatusCampanha status, OrigemCampanha origem,
		Long lojaId, String lojaNome, Long produtoId, String produtoNome, String dataComemorativaNome,
		CanalAlvo canalAlvo, RedeSocialCampanha redeSocial, FormatoCampanha formato, boolean baixaConfianca,
		LocalDateTime publicadaEm) {

	public static CampanhaResumo de(Campanha c) {
		return new CampanhaResumo(c.getId(), c.getCriadaEm(), c.getStatus(), c.getOrigem(), c.getLoja().getId(),
				c.getLoja().getNome(), c.getProduto().getId(), c.getProduto().getNome(),
				c.getDataComemorativa() == null ? null : c.getDataComemorativa().getNome(), c.getCanalAlvo(),
				c.getRedeSocial(), c.getFormato(), c.isBaixaConfianca(), c.getPublicadaEm());
	}

}
