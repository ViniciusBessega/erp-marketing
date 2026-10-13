package erp_marketing.backend.analise.service;

import java.sql.Timestamp;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

import erp_marketing.backend.analise.dto.FiltroAnalise;

/**
 * Trechos de SQL repetidos nas análises. Todas as consultas usam o alias "v" para venda, "iv" para item_venda,
 * "c" para cliente e "cat", "cat2", "cat3" para a categoria do produto, o pai e o avô.
 * Os valores do filtro vão sempre como parâmetros (:inicio, :lojaId...), nunca concatenados no SQL.
 */
final class CondicaoVendas {

	/** Receita de um item: quantidade × preço praticado − desconto da linha (mesma conta do venda.total, RF32). */
	static final String RECEITA_ITEM = "(iv.quantidade * iv.preco_unitario - iv.desconto)";

	/** Unidades vendidas em cada venda, para as consultas que agrupam por venda (uso: join lateral ... q on true). */
	static final String QUANTIDADE_DA_VENDA =
			"join lateral (select sum(iq.quantidade) as quantidade from item_venda iq where iq.venda_id = v.id) q on true";

	/** Categoria do produto "p" com o pai e o avô (a árvore tem no máximo 3 níveis, RN08). */
	static final String JOIN_CATEGORIAS = """
			join categoria cat on cat.id = p.categoria_id
			left join categoria cat2 on cat2.id = cat.categoria_pai_id
			left join categoria cat3 on cat3.id = cat2.categoria_pai_id""";

	/** Caminho da categoria, da raiz até a folha: "Vestuário › Feminino › Vestidos". */
	static final String CAMINHO_CATEGORIA = "concat_ws(' › ', cat3.nome, cat2.nome, cat.nome)";

	/** Pessoa física com consentimento LGPD ativo hoje e não anonimizada (RN04, RN05, RN28). */
	static final String PF_IDENTIFICADA = """
			(c.tipo_pessoa = 'FISICA' and not c.anonimizado
			 and exists (select 1 from consentimento_lgpd cl where cl.cliente_id = c.id and cl.data_revogacao is null))""";

	/** Identificada para a análise por cidade: a pessoa física acima ou uma empresa (pessoa jurídica). */
	static final String IDENTIFICADA_CIDADE = "(" + PF_IDENTIFICADA + " or c.tipo_pessoa = 'JURIDICA')";

	private CondicaoVendas() {
	}

	/** Condição das vendas válidas do filtro: concluídas (RN07), no período e, se informados, na loja e no canal. */
	static String where(FiltroAnalise filtro) {
		StringBuilder sql = new StringBuilder("v.status = 'CONCLUIDA' and v.data_hora >= :inicio and v.data_hora < :fim");
		if (filtro.lojaId() != null) {
			sql.append(" and v.loja_id = :lojaId");
		}
		if (filtro.canal() != null) {
			sql.append(" and v.canal = :canal");
		}
		return sql.toString();
	}

	/** Valores dos parâmetros usados em where(). O fim é exclusivo: inclui o último dia inteiro. */
	static MapSqlParameterSource parametros(FiltroAnalise filtro) {
		MapSqlParameterSource parametros = new MapSqlParameterSource()
				.addValue("inicio", Timestamp.valueOf(filtro.inicio()))
				.addValue("fim", Timestamp.valueOf(filtro.fimExclusivo()));
		if (filtro.lojaId() != null) {
			parametros.addValue("lojaId", filtro.lojaId());
		}
		if (filtro.canal() != null) {
			parametros.addValue("canal", filtro.canal().name());
		}
		return parametros;
	}

}
