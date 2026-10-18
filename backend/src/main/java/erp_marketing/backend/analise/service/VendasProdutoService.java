package erp_marketing.backend.analise.service;

import static erp_marketing.backend.analise.service.CondicaoVendas.RECEITA_ITEM;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.acesso.service.EscopoLojaService;
import erp_marketing.backend.analise.dto.FiltroAnalise;
import erp_marketing.backend.analise.dto.Indicador;
import erp_marketing.backend.analise.dto.ItemVendido;
import erp_marketing.backend.analise.dto.VendasProduto;
import erp_marketing.backend.catalogo.entity.Produto;
import erp_marketing.backend.catalogo.repository.ProdutoRepository;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.venda.entity.CanalVenda;
import erp_marketing.backend.venda.entity.StatusVenda;

/**
 * Histórico de vendas de um produto: totais por loja e por mês e a lista das vendas, item a item. Usado na tela
 * do produto e na aba "Por produto" das análises. São consultas agregadas sobre venda e item_venda, como as
 * demais análises. O Operador só vê as lojas vinculadas a ele (RN25).
 */
@Service
public class VendasProdutoService {

	private final NamedParameterJdbcTemplate jdbc;
	private final ProdutoRepository produtoRepository;
	private final EscopoLojaService escopo;

	public VendasProdutoService(NamedParameterJdbcTemplate jdbc, ProdutoRepository produtoRepository,
			EscopoLojaService escopo) {
		this.jdbc = jdbc;
		this.produtoRepository = produtoRepository;
		this.escopo = escopo;
	}

	/** Totais, uma linha por loja e um ponto por mês. Só vendas concluídas (RN07). */
	@Transactional(readOnly = true)
	public VendasProduto resumir(Long produtoId, FiltroAnalise filtro) {
		Produto produto = produtoRepository.findById(produtoId)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Produto " + produtoId + " não encontrado."));
		String where = CondicaoVendas.where(filtro) + " and iv.produto_id = :produtoId" + escopoLojas(filtro);
		MapSqlParameterSource parametros = parametros(produtoId, filtro);

		VendasProduto.Resumo resumo = jdbc.queryForObject("""
				select count(distinct v.id) as vendas, coalesce(sum(iv.quantidade), 0) as quantidade,
				       coalesce(sum(%s), 0) as receita
				from item_venda iv
				join venda v on v.id = iv.venda_id
				where %s
				""".formatted(RECEITA_ITEM, where), parametros, (rs, linha) -> {
			long quantidade = rs.getLong("quantidade");
			BigDecimal receita = rs.getBigDecimal("receita");
			return new VendasProduto.Resumo(rs.getLong("vendas"), quantidade, receita, precoMedio(receita, quantidade));
		});

		// O saldo atual vem do estoque (left join: a loja pode não ter linha de estoque do produto)
		List<VendasProduto.PorLoja> lojas = jdbc.query("""
				select l.id as loja_id, l.nome as loja_nome, count(distinct v.id) as vendas,
				       sum(iv.quantidade) as quantidade, sum(%s) as receita, max(v.data_hora) as ultima_venda,
				       e.quantidade as saldo
				from item_venda iv
				join venda v on v.id = iv.venda_id
				join loja l on l.id = v.loja_id
				left join estoque e on e.produto_id = iv.produto_id and e.loja_id = v.loja_id
				where %s
				group by l.id, l.nome, e.quantidade
				order by receita desc, l.nome
				""".formatted(RECEITA_ITEM, where), parametros, (rs, linha) -> new VendasProduto.PorLoja(
				rs.getLong("loja_id"), rs.getString("loja_nome"), rs.getLong("vendas"), rs.getLong("quantidade"),
				rs.getBigDecimal("receita"), rs.getTimestamp("ultima_venda").toLocalDateTime(),
				rs.getObject("saldo", Integer.class)));

		Map<String, Indicador> porMes = jdbc.query("""
				select to_char(v.data_hora, 'YYYY-MM') as chave, count(distinct v.id) as vendas,
				       sum(iv.quantidade) as quantidade, sum(%s) as receita
				from item_venda iv
				join venda v on v.id = iv.venda_id
				where %s
				group by 1
				""".formatted(RECEITA_ITEM, where), parametros, (rs, linha) -> new Indicador(rs.getString("chave"),
				rs.getString("chave"), rs.getLong("vendas"), rs.getLong("quantidade"), rs.getBigDecimal("receita")))
				.stream().collect(Collectors.toMap(Indicador::chave, Function.identity()));
		// Um ponto por mês do período, com zero nos meses sem venda (como na sazonalidade das análises)
		List<Indicador> meses = new ArrayList<>();
		YearMonth fim = YearMonth.from(filtro.dataFim());
		for (YearMonth mes = YearMonth.from(filtro.dataInicio()); !mes.isAfter(fim); mes = mes.plusMonths(1)) {
			Indicador achado = porMes.get(mes.toString());
			meses.add(achado == null ? Indicador.vazio(mes.toString(), Rotulos.mes(mes))
					: new Indicador(achado.chave(), Rotulos.mes(mes), achado.vendas(), achado.quantidade(),
							achado.receita()));
		}

		return new VendasProduto(produto.getId(), produto.getNome(), filtro.dataInicio(), filtro.dataFim(), resumo,
				lojas, meses);
	}

	/**
	 * As vendas do produto no período, da mais recente para a mais antiga, paginadas. Inclui as canceladas, com o
	 * status, para o histórico ficar completo; elas não entram nos totais de resumir().
	 */
	@Transactional(readOnly = true)
	public Page<ItemVendido> historico(Long produtoId, FiltroAnalise filtro, Pageable pageable) {
		if (!produtoRepository.existsById(produtoId)) {
			throw new RecursoNaoEncontradoException("Produto " + produtoId + " não encontrado.");
		}
		// Diferente de CondicaoVendas.where(): aqui o status não é filtrado
		StringBuilder where = new StringBuilder(
				"iv.produto_id = :produtoId and v.data_hora >= :inicio and v.data_hora < :fim");
		if (filtro.lojaId() != null) {
			where.append(" and v.loja_id = :lojaId");
		}
		if (filtro.canal() != null) {
			where.append(" and v.canal = :canal");
		}
		where.append(escopoLojas(filtro));
		MapSqlParameterSource parametros = parametros(produtoId, filtro)
				.addValue("limite", pageable.getPageSize())
				.addValue("deslocamento", pageable.getOffset());

		Long total = jdbc.queryForObject(
				"select count(*) from item_venda iv join venda v on v.id = iv.venda_id where " + where, parametros,
				Long.class);
		List<ItemVendido> itens = jdbc.query("""
				select iv.id as item_id, v.id as venda_id, v.data_hora, l.id as loja_id, l.nome as loja_nome,
				       v.canal, v.status, iv.quantidade, iv.preco_unitario, iv.desconto, %s as total
				from item_venda iv
				join venda v on v.id = iv.venda_id
				join loja l on l.id = v.loja_id
				where %s
				order by v.data_hora desc, iv.id desc
				limit :limite offset :deslocamento
				""".formatted(RECEITA_ITEM, where), parametros, (rs, linha) -> new ItemVendido(rs.getLong("item_id"),
				rs.getLong("venda_id"), rs.getTimestamp("data_hora").toLocalDateTime(), rs.getLong("loja_id"), rs.getString("loja_nome"),
				CanalVenda.valueOf(rs.getString("canal")), StatusVenda.valueOf(rs.getString("status")),
				rs.getInt("quantidade"), rs.getBigDecimal("preco_unitario"), rs.getBigDecimal("desconto"),
				rs.getBigDecimal("total")));
		return new PageImpl<>(itens, pageable, total == null ? 0 : total);
	}

	/**
	 * RN25: o Operador só vê as lojas vinculadas a ele. Pedindo uma loja fora do escopo, recebe 403; sem escolher
	 * loja, a consulta fica restrita às lojas dele.
	 */
	private String escopoLojas(FiltroAnalise filtro) {
		if (filtro.lojaId() != null) {
			escopo.verificarAcesso(filtro.lojaId());
			return "";
		}
		return escopo.acessaTodasAsLojas() ? "" : " and v.loja_id in (:lojasPermitidas)";
	}

	private MapSqlParameterSource parametros(Long produtoId, FiltroAnalise filtro) {
		MapSqlParameterSource parametros = CondicaoVendas.parametros(filtro).addValue("produtoId", produtoId);
		if (filtro.lojaId() == null && !escopo.acessaTodasAsLojas()) {
			Set<Long> lojas = escopo.lojasDoOperador();
			// Operador sem loja vinculada: -1 não é id de loja nenhuma, então nada aparece
			parametros.addValue("lojasPermitidas", lojas.isEmpty() ? List.of(-1L) : lojas);
		}
		return parametros;
	}

	/** Receita ÷ unidades, com 2 casas (zero sem vendas). */
	private static BigDecimal precoMedio(BigDecimal receita, long quantidade) {
		return quantidade == 0 ? BigDecimal.ZERO.setScale(2)
				: receita.divide(BigDecimal.valueOf(quantidade), 2, RoundingMode.HALF_UP);
	}

}
