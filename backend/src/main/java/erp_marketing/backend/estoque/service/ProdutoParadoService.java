package erp_marketing.backend.estoque.service;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.acesso.service.EscopoLojaService;
import erp_marketing.backend.configuracao.service.ConfiguracaoService;
import erp_marketing.backend.estoque.dto.ProdutoParadoResponse;

/**
 * Produtos parados (RF26): têm saldo na loja e não vendem há configuracao.dias_produto_parado dias.
 * A data de referência é a última venda válida do produto naquela loja (vendas CANCELADA não contam, RN07)
 * ou, se ele nunca vendeu ali, a primeira movimentação de estoque dele na loja.
 * É uma consulta agregada em SQL, sem tabela própria.
 */
@Service
public class ProdutoParadoService {

	private static final String SQL = """
			with ultima_venda as (
			    select iv.produto_id, v.loja_id, max(v.data_hora) as data_hora
			    from item_venda iv
			    join venda v on v.id = iv.venda_id
			    where v.status <> 'CANCELADA'
			    group by iv.produto_id, v.loja_id
			), primeira_movimentacao as (
			    select produto_id, loja_id, min(data_hora) as data_hora
			    from movimentacao_estoque
			    group by produto_id, loja_id
			)
			select p.id as produto_id, p.nome as produto_nome, l.id as loja_id, l.nome as loja_nome,
			       e.quantidade, uv.data_hora as ultima_venda,
			       coalesce(uv.data_hora, pm.data_hora) as referencia
			from estoque e
			join produto p on p.id = e.produto_id
			join loja l on l.id = e.loja_id
			left join ultima_venda uv on uv.produto_id = e.produto_id and uv.loja_id = e.loja_id
			left join primeira_movimentacao pm on pm.produto_id = e.produto_id and pm.loja_id = e.loja_id
			where e.quantidade > 0
			  and p.ativo and l.ativo
			  and coalesce(uv.data_hora, pm.data_hora) < :limite
			""";

	private final NamedParameterJdbcTemplate jdbc;
	private final ConfiguracaoService configuracaoService;
	private final EscopoLojaService escopo;

	public ProdutoParadoService(NamedParameterJdbcTemplate jdbc, ConfiguracaoService configuracaoService,
			EscopoLojaService escopo) {
		this.jdbc = jdbc;
		this.configuracaoService = configuracaoService;
		this.escopo = escopo;
	}

	/** Lista os produtos parados, do mais antigo para o mais recente. lojaId nulo = todas as lojas. */
	@Transactional(readOnly = true)
	public List<ProdutoParadoResponse> listar(Long lojaId) {
		int dias = configuracaoService.obter().getDiasProdutoParado();
		LocalDateTime agora = LocalDateTime.now();
		MapSqlParameterSource parametros = new MapSqlParameterSource("limite", Timestamp.valueOf(agora.minusDays(dias)));

		StringBuilder sql = new StringBuilder(SQL);
		if (lojaId != null) {
			escopo.verificarAcesso(lojaId);
			sql.append(" and e.loja_id = :lojaId");
			parametros.addValue("lojaId", lojaId);
		}
		sql.append(" order by referencia, p.nome");

		return jdbc.query(sql.toString(), parametros, (rs, linha) -> {
			Timestamp ultimaVenda = rs.getTimestamp("ultima_venda");
			LocalDateTime referencia = rs.getTimestamp("referencia").toLocalDateTime();
			return new ProdutoParadoResponse(rs.getLong("produto_id"), rs.getString("produto_nome"),
					rs.getLong("loja_id"), rs.getString("loja_nome"), rs.getInt("quantidade"),
					ultimaVenda == null ? null : ultimaVenda.toLocalDateTime(),
					Duration.between(referencia, agora).toDays());
		});
	}

}
