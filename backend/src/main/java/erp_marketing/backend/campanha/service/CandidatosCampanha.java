package erp_marketing.backend.campanha.service;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.configuracao.service.ConfiguracaoService;
import erp_marketing.backend.slm.service.DadosSlm.Candidato;
import erp_marketing.backend.slm.service.DadosSlm.PromocaoAgendada;

/**
 * Produtos que podem entrar numa campanha da loja: ativos e com saldo nela (RN19) e, se a campanha foi pedida
 * por categoria, dentro dela ou de uma subcategoria dela (RN24). Os parados (RF26) vêm primeiro, porque são a
 * prioridade das sugestões (RF48); depois, os que mais venderam nos últimos 90 dias.
 * <p>
 * Não usa o ProdutoParadoService porque também roda na rotina diária, sem usuário logado (sem escopo de loja).
 */
@Component
public class CandidatosCampanha {

	/** Quantos produtos vão para a SLM: mais que isso gasta a janela de contexto do modelo. */
	public static final int LIMITE = 10;
	private static final int TAMANHO_DESCRICAO = 120;

	private static final String SQL = """
			with vendas_loja as (
			    select iv.produto_id, max(v.data_hora) as ultima_venda,
			           coalesce(sum(iv.quantidade) filter (where v.data_hora >= :desde90), 0) as unidades_90
			    from item_venda iv
			    join venda v on v.id = iv.venda_id
			    where v.status = 'CONCLUIDA' and v.loja_id = :lojaId
			    group by iv.produto_id
			), primeira_movimentacao as (
			    select produto_id, min(data_hora) as data_hora
			    from movimentacao_estoque
			    where loja_id = :lojaId
			    group by produto_id
			)
			select p.id, p.nome, p.descricao, p.preco, p.preco_promocional, p.promocao_inicio, p.promocao_fim,
			       concat_ws(' › ', cat3.nome, cat2.nome, cat.nome) as categoria, e.quantidade as saldo,
			       coalesce(vl.unidades_90, 0) as unidades_90,
			       coalesce(vl.ultima_venda, pm.data_hora) as referencia,
			       exists (select 1 from produto_imagem pi where pi.produto_id = p.id and pi.principal) as tem_foto
			from estoque e
			join produto p on p.id = e.produto_id
			join categoria cat on cat.id = p.categoria_id
			left join categoria cat2 on cat2.id = cat.categoria_pai_id
			left join categoria cat3 on cat3.id = cat2.categoria_pai_id
			left join vendas_loja vl on vl.produto_id = p.id
			left join primeira_movimentacao pm on pm.produto_id = p.id
			where e.loja_id = :lojaId and e.quantidade > 0 and p.ativo
			""";

	private final NamedParameterJdbcTemplate jdbc;
	private final ConfiguracaoService configuracaoService;

	public CandidatosCampanha(NamedParameterJdbcTemplate jdbc, ConfiguracaoService configuracaoService) {
		this.jdbc = jdbc;
		this.configuracaoService = configuracaoService;
	}

	/**
	 * @param categoriaId opcional: só produtos desta categoria ou de subcategorias dela
	 * @param produtoId   opcional: só este produto (lista vazia se ele não tiver saldo ou não for da categoria)
	 */
	@Transactional(readOnly = true)
	public List<Candidato> listar(Long lojaId, Long categoriaId, Long produtoId) {
		LocalDateTime agora = LocalDateTime.now();
		LocalDate hoje = agora.toLocalDate();
		int diasParado = configuracaoService.obter().getDiasProdutoParado();

		MapSqlParameterSource parametros = new MapSqlParameterSource()
				.addValue("lojaId", lojaId)
				.addValue("desde90", Timestamp.valueOf(agora.minusDays(90)));
		StringBuilder sql = new StringBuilder(SQL);
		if (categoriaId != null) {
			sql.append(" and :categoriaId in (cat.id, cat2.id, cat3.id)");
			parametros.addValue("categoriaId", categoriaId);
		}
		if (produtoId != null) {
			sql.append(" and p.id = :produtoId");
			parametros.addValue("produtoId", produtoId);
		}

		List<Candidato> todos = jdbc.query(sql.toString(), parametros, (rs, linha) -> {
			Timestamp referencia = rs.getTimestamp("referencia");
			Long diasSemVenda = referencia == null ? null
					: Duration.between(referencia.toLocalDateTime(), agora).toDays();
			// RN12: o preço promocional vai para a SLM se a promoção vale hoje ou se já está agendada (aí a
			// campanha só pode anunciá-la com as datas); promoção vencida não vai
			BigDecimal promocional = rs.getBigDecimal("preco_promocional");
			Date inicio = rs.getDate("promocao_inicio");
			Date fim = rs.getDate("promocao_fim");
			boolean emPromocao = promocional != null && !hoje.isBefore(inicio.toLocalDate())
					&& !hoje.isAfter(fim.toLocalDate());
			boolean agendada = promocional != null && hoje.isBefore(inicio.toLocalDate());
			return new Candidato(rs.getLong("id"), rs.getString("nome"), rs.getString("categoria"),
					resumir(rs.getString("descricao")), rs.getBigDecimal("preco"), emPromocao ? promocional : null,
					emPromocao ? fim.toLocalDate() : null,
					agendada ? new PromocaoAgendada(promocional, inicio.toLocalDate(), fim.toLocalDate()) : null,
					rs.getInt("saldo"), rs.getLong("unidades_90"),
					diasSemVenda, diasSemVenda != null && diasSemVenda >= diasParado, rs.getBoolean("tem_foto"));
		});

		return todos.stream()
				.sorted(Comparator.comparing(Candidato::parado).reversed()
						.thenComparing(Comparator.comparingLong(Candidato::unidadesVendidas90Dias).reversed())
						.thenComparing(Candidato::nome))
				.limit(LIMITE)
				.toList();
	}

	private static String resumir(String descricao) {
		if (descricao == null || descricao.isBlank()) {
			return null;
		}
		String limpa = descricao.strip().replaceAll("\\s+", " ");
		return limpa.length() <= TAMANHO_DESCRICAO ? limpa : limpa.substring(0, TAMANHO_DESCRICAO) + "…";
	}

}
