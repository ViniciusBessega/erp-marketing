package erp_marketing.backend.analise.service;

import static erp_marketing.backend.analise.service.CondicaoVendas.CAMINHO_CATEGORIA;
import static erp_marketing.backend.analise.service.CondicaoVendas.IDENTIFICADA_CIDADE;
import static erp_marketing.backend.analise.service.CondicaoVendas.JOIN_CATEGORIAS;
import static erp_marketing.backend.analise.service.CondicaoVendas.PF_IDENTIFICADA;
import static erp_marketing.backend.analise.service.CondicaoVendas.QUANTIDADE_DA_VENDA;
import static erp_marketing.backend.analise.service.CondicaoVendas.RECEITA_ITEM;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.analise.dto.AnaliseClientesResponse;
import erp_marketing.backend.analise.dto.CruzamentoPerfil;
import erp_marketing.backend.analise.dto.FiltroAnalise;
import erp_marketing.backend.analise.dto.Indicador;
import erp_marketing.backend.analise.dto.PercentualIdentificadas;
import erp_marketing.backend.cliente.entity.Genero;
import erp_marketing.backend.venda.entity.CanalVenda;

/**
 * RF38 e RF39 — análises de "quem". Só entram vendas identificadas (RN04, RN05, RN28):
 * <ul>
 * <li>gênero e faixa etária: cliente pessoa física com consentimento LGPD ativo e não anonimizado;</li>
 * <li>cidade: esses mesmos clientes e também os clientes pessoa jurídica (empresa não tem gênero nem idade,
 * mas tem cidade; a LGPD e o consentimento não se aplicam a ela).</li>
 * </ul>
 * A idade é calculada na data da venda (RN06) e só existe dentro da consulta: nunca é gravada.
 */
@Service
public class AnaliseClientesService {

	private static final int LIMITE_CIDADES = 10;
	private static final int LIMITE_ITENS_POR_PERFIL = 10;

	/** Recortes do perfil do cliente: a expressão SQL do valor e quais vendas entram nele. */
	private enum Dimensao {
		GENERO("coalesce(c.genero, 'NAO_INFORMADO')", PF_IDENTIFICADA),
		// Anos completos entre o nascimento e o dia da venda; nulo se o cliente não tem data de nascimento
		IDADE("extract(year from age(v.data_hora::date, c.data_nascimento))::int", PF_IDENTIFICADA),
		CIDADE("coalesce(nullif(trim(c.cidade), '') || coalesce('/' || c.uf, ''), '')", IDENTIFICADA_CIDADE);

		final String expressao;
		final String identificada;

		Dimensao(String expressao, String identificada) {
			this.expressao = expressao;
			this.identificada = identificada;
		}
	}

	/** Perfil já traduzido: para IDADE a chave é a faixa (DE_25_A_34), não a idade. */
	private record Perfil(String chave, String rotulo) {
	}

	private final NamedParameterJdbcTemplate jdbc;

	public AnaliseClientesService(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** Todas as análises de RF38, com os percentuais de RF39. */
	@Transactional(readOnly = true)
	public AnaliseClientesResponse analisar(FiltroAnalise filtro) {
		List<Indicador> generos = porGenero(filtro);
		List<Indicador> cidades = porCidade(filtro);
		Set<String> cidadesListadas = cidades.stream().map(Indicador::chave).collect(Collectors.toSet());
		List<PercentualIdentificadas> identificacao = identificacao(filtro);
		PercentualIdentificadas geral = PercentualIdentificadas.total(identificacao);

		return new AnaliseClientesResponse(filtro.dataInicio(), filtro.dataFim(),
				geral.identificadasDemografico(), geral.identificadasCidade(), generos, porFaixaEtaria(filtro), cidades,
				cruzar(filtro, Dimensao.GENERO, false), cruzar(filtro, Dimensao.GENERO, true),
				cruzar(filtro, Dimensao.IDADE, false), cruzar(filtro, Dimensao.IDADE, true),
				// Cruzamentos por cidade só das 10 cidades listadas, para a tabela não ficar enorme
				soDosPerfis(cruzar(filtro, Dimensao.CIDADE, false), cidadesListadas),
				soDosPerfis(cruzar(filtro, Dimensao.CIDADE, true), cidadesListadas),
				identificacao, geral);
	}

	/** Vendas por gênero, na ordem do cadastro; "não informado" junta o gênero vazio e o NAO_INFORMADO. */
	@Transactional(readOnly = true)
	public List<Indicador> porGenero(FiltroAnalise filtro) {
		Map<String, Indicador> encontrados = agruparVendas(filtro, Dimensao.GENERO);
		List<Indicador> generos = new ArrayList<>();
		for (Genero genero : Genero.values()) {
			String chave = genero.name();
			generos.add(encontrados.getOrDefault(chave, Indicador.vazio(chave, Rotulos.genero(chave))));
		}
		return generos;
	}

	/** Vendas por faixa etária na data da venda, de "Menor de 18" a "Não informada". */
	@Transactional(readOnly = true)
	public List<Indicador> porFaixaEtaria(FiltroAnalise filtro) {
		Map<String, Indicador> encontrados = agruparVendas(filtro, Dimensao.IDADE);
		List<Indicador> faixas = new ArrayList<>();
		for (FaixaEtaria faixa : FaixaEtaria.values()) {
			faixas.add(encontrados.getOrDefault(faixa.name(), Indicador.vazio(faixa.name(), faixa.rotulo())));
		}
		return faixas;
	}

	/** As cidades com mais vendas ("Cidade/UF"), incluindo clientes pessoa jurídica. */
	@Transactional(readOnly = true)
	public List<Indicador> porCidade(FiltroAnalise filtro) {
		return agruparVendas(filtro, Dimensao.CIDADE).values().stream()
				.sorted(Comparator.comparingLong(Indicador::vendas).reversed().thenComparing(Indicador::rotulo))
				.limit(LIMITE_CIDADES)
				.toList();
	}

	/**
	 * RF39: por loja e canal, quantas vendas válidas têm cliente identificado para gênero/idade e para cidade.
	 * Vai junto às análises para a SLM pesar menos o perfil demográfico quando ele for pouco confiável.
	 */
	@Transactional(readOnly = true)
	public List<PercentualIdentificadas> identificacao(FiltroAnalise filtro) {
		String sql = """
				select l.id as loja_id, l.nome as loja_nome, v.canal, count(*) as vendas,
				       count(*) filter (where %s) as demografico,
				       count(*) filter (where %s) as cidade
				from venda v
				join loja l on l.id = v.loja_id
				left join cliente c on c.id = v.cliente_id
				where %s
				group by l.id, l.nome, v.canal
				order by l.nome, v.canal
				""".formatted(PF_IDENTIFICADA, IDENTIFICADA_CIDADE, CondicaoVendas.where(filtro));
		return jdbc.query(sql, CondicaoVendas.parametros(filtro), (rs, linha) -> PercentualIdentificadas.de(
				rs.getLong("loja_id"), rs.getString("loja_nome"), CanalVenda.valueOf(rs.getString("canal")),
				rs.getLong("vendas"), rs.getLong("demografico"), rs.getLong("cidade")));
	}

	/** Agrupa as vendas identificadas pelo perfil e devolve um mapa chave do perfil → indicador. */
	private Map<String, Indicador> agruparVendas(FiltroAnalise filtro, Dimensao dimensao) {
		String sql = """
				select (%s)::text as valor, count(*) as vendas, coalesce(sum(q.quantidade), 0) as quantidade,
				       sum(v.total) as receita
				from venda v
				join cliente c on c.id = v.cliente_id
				%s
				where %s and %s
				group by 1
				""".formatted(dimensao.expressao, QUANTIDADE_DA_VENDA, CondicaoVendas.where(filtro),
				dimensao.identificada);
		Map<String, Indicador> porPerfil = new LinkedHashMap<>();
		jdbc.query(sql, CondicaoVendas.parametros(filtro), rs -> {
			Perfil perfil = perfil(dimensao, rs.getString("valor"));
			Indicador linha = new Indicador(perfil.chave(), perfil.rotulo(), rs.getLong("vendas"),
					rs.getLong("quantidade"), rs.getBigDecimal("receita"));
			porPerfil.merge(perfil.chave(), linha, Indicador::somar); // várias idades caem na mesma faixa
		});
		return porPerfil;
	}

	/**
	 * Cruza o perfil com os produtos (porProduto = true) ou com as categorias. Para cada perfil devolve os
	 * itens com mais unidades vendidas, em ordem decrescente.
	 */
	private List<CruzamentoPerfil> cruzar(FiltroAnalise filtro, Dimensao dimensao, boolean porProduto) {
		String sql = """
				select (%s)::text as valor, %s as item_id, %s as item_nome,
				       sum(iv.quantidade) as quantidade, sum(%s) as receita
				from item_venda iv
				join venda v on v.id = iv.venda_id
				join cliente c on c.id = v.cliente_id
				join produto p on p.id = iv.produto_id
				%s
				where %s and %s
				group by 1, 2, 3
				""".formatted(dimensao.expressao, porProduto ? "p.id" : "cat.id",
				porProduto ? "p.nome" : CAMINHO_CATEGORIA, RECEITA_ITEM, JOIN_CATEGORIAS,
				CondicaoVendas.where(filtro), dimensao.identificada);

		// Chave "perfil|item": idades diferentes da mesma faixa somam no mesmo item
		Map<String, CruzamentoPerfil> somados = new LinkedHashMap<>();
		jdbc.query(sql, CondicaoVendas.parametros(filtro), rs -> {
			Perfil perfil = perfil(dimensao, rs.getString("valor"));
			CruzamentoPerfil linha = new CruzamentoPerfil(perfil.chave(), perfil.rotulo(), rs.getLong("item_id"),
					rs.getString("item_nome"), rs.getLong("quantidade"), rs.getBigDecimal("receita"));
			somados.merge(perfil.chave() + "|" + linha.itemId(), linha, CruzamentoPerfil::somar);
		});

		Map<String, List<CruzamentoPerfil>> porPerfil = somados.values().stream()
				.collect(Collectors.groupingBy(CruzamentoPerfil::perfil, LinkedHashMap::new, Collectors.toList()));
		return porPerfil.values().stream()
				.flatMap(itens -> itens.stream()
						.sorted(Comparator.comparingLong(CruzamentoPerfil::quantidade).reversed()
								.thenComparing(CruzamentoPerfil::itemNome))
						.limit(LIMITE_ITENS_POR_PERFIL))
				.sorted(Comparator.comparing(CruzamentoPerfil::perfilRotulo))
				.toList();
	}

	/** Traduz o valor vindo do SQL para a chave e o rótulo do perfil. */
	private static Perfil perfil(Dimensao dimensao, String valor) {
		return switch (dimensao) {
			case GENERO -> new Perfil(valor, Rotulos.genero(valor));
			case IDADE -> {
				FaixaEtaria faixa = FaixaEtaria.daIdade(valor == null ? null : Integer.valueOf(valor));
				yield new Perfil(faixa.name(), faixa.rotulo());
			}
			case CIDADE -> new Perfil(valor, Rotulos.cidade(valor));
		};
	}

	private static List<CruzamentoPerfil> soDosPerfis(List<CruzamentoPerfil> linhas, Set<String> perfis) {
		return linhas.stream().filter(l -> perfis.contains(l.perfil())).toList();
	}

}
