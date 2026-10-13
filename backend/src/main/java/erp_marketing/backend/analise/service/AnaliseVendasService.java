package erp_marketing.backend.analise.service;

import static erp_marketing.backend.analise.service.CondicaoVendas.CAMINHO_CATEGORIA;
import static erp_marketing.backend.analise.service.CondicaoVendas.JOIN_CATEGORIAS;
import static erp_marketing.backend.analise.service.CondicaoVendas.QUANTIDADE_DA_VENDA;
import static erp_marketing.backend.analise.service.CondicaoVendas.RECEITA_ITEM;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.analise.dto.AnaliseVendasResponse;
import erp_marketing.backend.analise.dto.DesempenhoLojaCanal;
import erp_marketing.backend.analise.dto.FiltroAnalise;
import erp_marketing.backend.analise.dto.Indicador;
import erp_marketing.backend.analise.dto.RankingItem;
import erp_marketing.backend.analise.dto.ResumoVendas;
import erp_marketing.backend.venda.entity.CanalVenda;
import erp_marketing.backend.venda.entity.FormaPagamento;

/**
 * RF37 — análises de "o quê e quando". Usam todas as vendas válidas do período, inclusive as anônimas (RN04),
 * e nunca as canceladas (RN07). São consultas agregadas em SQL sobre venda e item_venda, sem tabela própria.
 */
@Service
public class AnaliseVendasService {

	private static final int LIMITE_RANKING = 10;

	private final NamedParameterJdbcTemplate jdbc;

	public AnaliseVendasService(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** Todas as análises de RF37 de uma vez. */
	@Transactional(readOnly = true)
	public AnaliseVendasResponse analisar(FiltroAnalise filtro) {
		return new AnaliseVendasResponse(filtro.dataInicio(), filtro.dataFim(), resumo(filtro),
				produtosMaisVendidos(filtro, LIMITE_RANKING), categoriasMaisVendidas(filtro, LIMITE_RANKING),
				porMes(filtro), porDiaSemana(filtro), porHora(filtro), porFormaPagamento(filtro),
				porLojaECanal(filtro));
	}

	@Transactional(readOnly = true)
	public ResumoVendas resumo(FiltroAnalise filtro) {
		String sql = """
				select count(*) as vendas, coalesce(sum(q.quantidade), 0) as quantidade,
				       coalesce(sum(v.total), 0) as receita
				from venda v
				%s
				where %s
				""".formatted(QUANTIDADE_DA_VENDA, CondicaoVendas.where(filtro));
		return jdbc.queryForObject(sql, CondicaoVendas.parametros(filtro), (rs, linha) -> {
			long vendas = rs.getLong("vendas");
			BigDecimal receita = rs.getBigDecimal("receita");
			return new ResumoVendas(vendas, rs.getLong("quantidade"), receita, media(receita, vendas));
		});
	}

	/** Produtos com mais unidades vendidas no período (desempate pela receita). */
	@Transactional(readOnly = true)
	public List<RankingItem> produtosMaisVendidos(FiltroAnalise filtro, int limite) {
		return ranking(filtro, "p.id", "p.nome", limite);
	}

	/** Categorias (folhas, com o caminho completo) com mais unidades vendidas no período. */
	@Transactional(readOnly = true)
	public List<RankingItem> categoriasMaisVendidas(FiltroAnalise filtro, int limite) {
		return ranking(filtro, "cat.id", CAMINHO_CATEGORIA, limite);
	}

	/** Sazonalidade: um ponto por mês do período, de "aaaa-mm" do início até o do fim, com zero nos meses sem venda. */
	@Transactional(readOnly = true)
	public List<Indicador> porMes(FiltroAnalise filtro) {
		Map<String, Indicador> encontrados = agruparVendas(filtro, "to_char(v.data_hora, 'YYYY-MM')");
		List<Indicador> meses = new ArrayList<>();
		YearMonth fim = YearMonth.from(filtro.dataFim());
		for (YearMonth mes = YearMonth.from(filtro.dataInicio()); !mes.isAfter(fim); mes = mes.plusMonths(1)) {
			meses.add(comRotulo(encontrados, mes.toString(), Rotulos.mes(mes)));
		}
		return meses;
	}

	/** Dia da semana ISO: chave "1" = segunda ... "7" = domingo. */
	@Transactional(readOnly = true)
	public List<Indicador> porDiaSemana(FiltroAnalise filtro) {
		Map<String, Indicador> encontrados = agruparVendas(filtro, "extract(isodow from v.data_hora)::int");
		List<Indicador> dias = new ArrayList<>();
		for (int dia = 1; dia <= 7; dia++) {
			dias.add(comRotulo(encontrados, String.valueOf(dia), Rotulos.diaSemana(dia)));
		}
		return dias;
	}

	/** Hora do dia (horário local da loja), de "0" a "23". */
	@Transactional(readOnly = true)
	public List<Indicador> porHora(FiltroAnalise filtro) {
		Map<String, Indicador> encontrados = agruparVendas(filtro, "extract(hour from v.data_hora)::int");
		List<Indicador> horas = new ArrayList<>();
		for (int hora = 0; hora <= 23; hora++) {
			horas.add(comRotulo(encontrados, String.valueOf(hora), Rotulos.hora(hora)));
		}
		return horas;
	}

	/** Formas de pagamento na ordem do cadastro de vendas, com zero nas que não foram usadas. */
	@Transactional(readOnly = true)
	public List<Indicador> porFormaPagamento(FiltroAnalise filtro) {
		Map<String, Indicador> encontrados = agruparVendas(filtro, "v.forma_pagamento");
		List<Indicador> formas = new ArrayList<>();
		for (FormaPagamento forma : FormaPagamento.values()) {
			formas.add(comRotulo(encontrados, forma.name(), Rotulos.formaPagamento(forma.name())));
		}
		return formas;
	}

	/** Desempenho por loja e canal, da maior receita para a menor. */
	@Transactional(readOnly = true)
	public List<DesempenhoLojaCanal> porLojaECanal(FiltroAnalise filtro) {
		String sql = """
				select l.id as loja_id, l.nome as loja_nome, v.canal, count(*) as vendas, sum(v.total) as receita
				from venda v
				join loja l on l.id = v.loja_id
				where %s
				group by l.id, l.nome, v.canal
				order by receita desc, l.nome, v.canal
				""".formatted(CondicaoVendas.where(filtro));
		return jdbc.query(sql, CondicaoVendas.parametros(filtro), (rs, linha) -> {
			long vendas = rs.getLong("vendas");
			BigDecimal receita = rs.getBigDecimal("receita");
			return new DesempenhoLojaCanal(rs.getLong("loja_id"), rs.getString("loja_nome"),
					CanalVenda.valueOf(rs.getString("canal")), vendas, receita, media(receita, vendas));
		});
	}

	/** Agrupa as vendas pela expressão SQL "chave" e devolve um mapa chave → indicador (rótulo provisório). */
	private Map<String, Indicador> agruparVendas(FiltroAnalise filtro, String chave) {
		String sql = """
				select (%s)::text as chave, count(*) as vendas, coalesce(sum(q.quantidade), 0) as quantidade,
				       sum(v.total) as receita
				from venda v
				%s
				where %s
				group by 1
				""".formatted(chave, QUANTIDADE_DA_VENDA, CondicaoVendas.where(filtro));
		return jdbc.query(sql, CondicaoVendas.parametros(filtro), (rs, linha) -> new Indicador(rs.getString("chave"),
				rs.getString("chave"), rs.getLong("vendas"), rs.getLong("quantidade"), rs.getBigDecimal("receita")))
				.stream().collect(Collectors.toMap(Indicador::chave, Function.identity()));
	}

	private List<RankingItem> ranking(FiltroAnalise filtro, String id, String nome, int limite) {
		String sql = """
				select %s as id, %s as nome, sum(iv.quantidade) as quantidade, sum(%s) as receita
				from item_venda iv
				join venda v on v.id = iv.venda_id
				join produto p on p.id = iv.produto_id
				%s
				where %s
				group by 1, 2
				order by quantidade desc, receita desc, nome
				limit :limite
				""".formatted(id, nome, RECEITA_ITEM, JOIN_CATEGORIAS, CondicaoVendas.where(filtro));
		MapSqlParameterSource parametros = CondicaoVendas.parametros(filtro).addValue("limite", limite);
		return jdbc.query(sql, parametros, (rs, linha) -> new RankingItem(rs.getLong("id"), rs.getString("nome"),
				rs.getLong("quantidade"), rs.getBigDecimal("receita")));
	}

	/** O indicador da chave com o rótulo definitivo, ou zero se não houve venda nela. */
	private static Indicador comRotulo(Map<String, Indicador> encontrados, String chave, String rotulo) {
		Indicador achado = encontrados.get(chave);
		return achado == null ? Indicador.vazio(chave, rotulo)
				: new Indicador(chave, rotulo, achado.vendas(), achado.quantidade(), achado.receita());
	}

	/** Ticket médio: receita / número de vendas, com 2 casas (zero sem vendas). */
	static BigDecimal media(BigDecimal receita, long vendas) {
		return vendas == 0 ? BigDecimal.ZERO.setScale(2)
				: receita.divide(BigDecimal.valueOf(vendas), 2, RoundingMode.HALF_UP);
	}

}
