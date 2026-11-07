package erp_marketing.backend.campanha.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import erp_marketing.backend.campanha.entity.CanalAlvo;
import erp_marketing.backend.campanha.entity.FormatoCampanha;
import erp_marketing.backend.campanha.entity.OrigemCampanha;
import erp_marketing.backend.campanha.entity.RedeSocialCampanha;
import erp_marketing.backend.campanha.entity.StatusCampanha;
import erp_marketing.backend.loja.entity.TipoLoja;
import erp_marketing.backend.slm.dto.BriefingSlm;
import erp_marketing.backend.slm.dto.ContextoSlmResumo;

/**
 * Campanha completa (RF57): o briefing da SLM (RF49) e o envio que o gerou, e o conteúdo da IA externa (RF53,
 * RF54) com as regras da legenda já conferidas para a tela avisar antes da aprovação.
 *
 * @param briefingEditado        o usuário mudou algum texto do briefing devolvido pela IA (o original fica no envio)
 * @param envio                  o contexto_slm do briefing atual (modelo, duração, tokens, alerta de contexto)
 * @param legenda                a legenda que vale: a editada pelo usuário ou, sem edição, a da geração selecionada
 * @param legendaEditada         o usuário mudou a legenda devolvida pela IA externa
 * @param termosNaLegenda        termos proibidos encontrados na legenda (RN21): enquanto houver, não aprova
 * @param promocaoForaDoPeriodo  a legenda cita promoção, mas o produto não está em promoção hoje (RN12)
 * @param geracoes               as versões geradas, da mais nova para a mais antiga, sem os bytes (RNF09)
 * @param produtoTemImagem       o produto tem imagem principal; sem ela a IA gera só a legenda (RN11)
 * @param empresaTemLogo         há logo para a IA compor na imagem (RF11)
 * @param produtoPreco           preço normal do produto (para calcular e conferir a promoção)
 * @param produtoPrecoPromocional promoção gravada hoje no produto (vigente, agendada ou vencida); nulos se não há
 * @param publicadaEm            quando a campanha foi publicada (RF59)
 * @param fimJanela              publicada: a partir de quando o resultado pode ser medido (publicação + N dias)
 * @param resultado              o resultado medido (RF60); nulo enquanto não houver
 */
public record CampanhaDetalhe(Long id, LocalDateTime criadaEm, StatusCampanha status, OrigemCampanha origem,
		Long lojaId, String lojaNome, TipoLoja lojaTipo, Long produtoId, String produtoNome, Long categoriaId,
		String categoriaNome, Long dataComemorativaId, String dataComemorativaNome, CanalAlvo canalAlvo,
		RedeSocialCampanha redeSocial, FormatoCampanha formato, boolean baixaConfianca, String criadaPorNome,
		BriefingSlm briefing, boolean briefingEditado, ContextoSlmResumo envio, String legenda,
		boolean legendaEditada, List<String> termosNaLegenda, boolean promocaoForaDoPeriodo,
		List<GeracaoResumo> geracoes, LocalDateTime aprovadaEm, String aprovadaPorNome, boolean produtoTemImagem,
		boolean empresaTemLogo, BigDecimal produtoPreco, BigDecimal produtoPrecoPromocional,
		LocalDate produtoPromocaoInicio, LocalDate produtoPromocaoFim, LocalDateTime publicadaEm,
		LocalDateTime fimJanela, ResultadoCampanhaResponse resultado) {
}
