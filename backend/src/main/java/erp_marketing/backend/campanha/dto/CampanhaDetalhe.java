package erp_marketing.backend.campanha.dto;

import java.time.LocalDateTime;

import erp_marketing.backend.campanha.entity.CanalAlvo;
import erp_marketing.backend.campanha.entity.FormatoCampanha;
import erp_marketing.backend.campanha.entity.OrigemCampanha;
import erp_marketing.backend.campanha.entity.RedeSocialCampanha;
import erp_marketing.backend.campanha.entity.StatusCampanha;
import erp_marketing.backend.loja.entity.TipoLoja;
import erp_marketing.backend.slm.dto.BriefingSlm;
import erp_marketing.backend.slm.dto.ContextoSlmResumo;

/**
 * Campanha completa (RF57) com o briefing da SLM (RF49) e o envio que o gerou (rastreabilidade).
 *
 * @param briefingEditado o usuário mudou algum texto do briefing devolvido pela IA (o original fica no envio)
 * @param envio o contexto_slm do briefing atual (modelo, duração, tokens, alerta de contexto)
 */
public record CampanhaDetalhe(Long id, LocalDateTime criadaEm, StatusCampanha status, OrigemCampanha origem,
		Long lojaId, String lojaNome, TipoLoja lojaTipo, Long produtoId, String produtoNome, Long categoriaId,
		String categoriaNome, Long dataComemorativaId, String dataComemorativaNome, CanalAlvo canalAlvo,
		RedeSocialCampanha redeSocial, FormatoCampanha formato, boolean baixaConfianca, String criadaPorNome,
		BriefingSlm briefing, boolean briefingEditado, ContextoSlmResumo envio) {
}
