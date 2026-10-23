package erp_marketing.backend.campanha.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import erp_marketing.backend.campanha.entity.CanalAlvo;
import erp_marketing.backend.campanha.entity.FormatoCampanha;
import erp_marketing.backend.campanha.entity.RedeSocialCampanha;

/**
 * RF61: o resultado de todas as campanhas publicadas já medidas e os totais agrupados por produto, categoria,
 * rede social, formato e canal-alvo.
 *
 * @param aguardando campanhas publicadas (dentro dos filtros) que ainda não têm resultado
 */
public record ComparativoResultados(List<Linha> campanhas, int aguardando, List<Grupo> porProduto,
		List<Grupo> porCategoria, List<Grupo> porRede, List<Grupo> porFormato, List<Grupo> porCanal) {

	/** Uma campanha publicada, com o resultado dela. */
	public record Linha(Long campanhaId, LocalDateTime publicadaEm, String lojaNome, Long produtoId,
			String produtoNome, String categoriaNome, RedeSocialCampanha redeSocial, FormatoCampanha formato,
			CanalAlvo canalAlvo, ResultadoCampanhaResponse resultado) {
	}

	/**
	 * Soma das campanhas de um grupo. Para rede, formato e canal, o nome é o valor do enum (a tela traduz).
	 *
	 * @param campanhasComAviso quantas campanhas do grupo têm algum aviso de RN27
	 */
	public record Grupo(String nome, int campanhas, int qtdAntes, int qtdDepois, BigDecimal receitaAntes,
			BigDecimal receitaDepois, BigDecimal variacaoQuantidade, BigDecimal variacaoReceita,
			int campanhasComAviso) {
	}

}
