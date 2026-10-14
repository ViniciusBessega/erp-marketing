package erp_marketing.backend.slm.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.analise.dto.AnaliseClientesResponse;
import erp_marketing.backend.analise.dto.ComparativoCategoria;
import erp_marketing.backend.analise.dto.CruzamentoPerfil;
import erp_marketing.backend.analise.dto.FiltroAnalise;
import erp_marketing.backend.analise.dto.Indicador;
import erp_marketing.backend.analise.dto.PercentualIdentificadas;
import erp_marketing.backend.analise.dto.RankingItem;
import erp_marketing.backend.analise.dto.ResumoVendas;
import erp_marketing.backend.analise.service.AnaliseClientesService;
import erp_marketing.backend.analise.service.AnaliseVendasService;
import erp_marketing.backend.calendario.dto.OportunidadeResponse;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.configuracao.service.ConfiguracaoService;
import erp_marketing.backend.empresa.dto.EmpresaResponse;
import erp_marketing.backend.empresa.dto.TermoProibidoResponse;
import erp_marketing.backend.empresa.service.EmpresaService;
import erp_marketing.backend.loja.entity.Loja;
import erp_marketing.backend.loja.entity.PlataformaOnline;
import erp_marketing.backend.loja.repository.LojaRepository;
import erp_marketing.backend.slm.service.DadosSlm.Candidato;
import erp_marketing.backend.slm.service.DadosSlm.Clientes;
import erp_marketing.backend.slm.service.DadosSlm.Confianca;
import erp_marketing.backend.slm.service.DadosSlm.Cruzamento;
import erp_marketing.backend.slm.service.DadosSlm.Empresa;
import erp_marketing.backend.slm.service.DadosSlm.Exemplo;
import erp_marketing.backend.slm.service.DadosSlm.Identificacao;
import erp_marketing.backend.slm.service.DadosSlm.Linha;
import erp_marketing.backend.slm.service.DadosSlm.LojaHistorico;
import erp_marketing.backend.slm.service.DadosSlm.ParaCampanha;
import erp_marketing.backend.slm.service.DadosSlm.ParaCargaInicial;
import erp_marketing.backend.slm.service.DadosSlm.Pedido;
import erp_marketing.backend.slm.service.DadosSlm.Vendas;
import erp_marketing.backend.slm.service.DadosSlm.VariacaoCategoria;

/**
 * Monta os dados que vão para a SLM (RF46–RF51) reaproveitando as análises das etapas anteriores:
 * RF37 (AnaliseVendasService), RF38 e RF39 (AnaliseClientesService), RF45 (oportunidade da data comemorativa).
 * As listas são cortadas para caber na janela de contexto do modelo.
 * <p>
 * Nada aqui lê a tabela cliente diretamente nem devolve dado pessoal (RN13): as análises já vêm agregadas.
 */
@Service
public class MontadorContexto {

	private static final int LIMITE_RANKING = 10;
	private static final int LIMITE_RANKING_CARGA = 5;
	private static final int LIMITE_CRUZAMENTOS_POR_PERFIL = 3;
	private static final int LIMITE_CATEGORIAS_DATA = 10;
	private static final int LIMITE_EXEMPLOS = 3;
	/** A carga inicial olha até 24 meses para trás (o "histórico completo", sem estourar o contexto). */
	private static final int MESES_CARGA_INICIAL = 24;

	private final EmpresaService empresaService;
	private final LojaRepository lojaRepository;
	private final AnaliseVendasService analiseVendas;
	private final AnaliseClientesService analiseClientes;
	private final ConfiguracaoService configuracaoService;
	private final NamedParameterJdbcTemplate jdbc;

	public MontadorContexto(EmpresaService empresaService, LojaRepository lojaRepository,
			AnaliseVendasService analiseVendas, AnaliseClientesService analiseClientes,
			ConfiguracaoService configuracaoService, NamedParameterJdbcTemplate jdbc) {
		this.empresaService = empresaService;
		this.lojaRepository = lojaRepository;
		this.analiseVendas = analiseVendas;
		this.analiseClientes = analiseClientes;
		this.configuracaoService = configuracaoService;
		this.jdbc = jdbc;
	}

	/**
	 * Dados para sugestões (RF48) ou briefing (RF49) de uma loja: últimos 12 meses da loja, os candidatos e,
	 * se houver, a data comemorativa com o comparativo do ano anterior (RF45).
	 */
	@Transactional(readOnly = true)
	public ParaCampanha paraCampanha(Long lojaId, Pedido pedido, List<Candidato> candidatos,
			OportunidadeResponse oportunidade) {
		FiltroAnalise filtro = new FiltroAnalise(null, null, lojaId, null);
		AnaliseClientesResponse clientes = analiseClientes.analisar(filtro);
		return new ParaCampanha(LocalDate.now(), empresa(), loja(obterLoja(lojaId)), pedido, confianca(lojaId),
				vendas(filtro, LIMITE_RANKING), clientes(clientes), identificacao(clientes), candidatos,
				dataComemorativa(oportunidade), exemplos());
	}

	/**
	 * Dados da carga inicial (RF46): os últimos 24 meses de cada loja ativa e o perfil geral dos clientes.
	 * aoTerminarLoja recebe quantas lojas já foram calculadas, para a barra de progresso.
	 */
	@Transactional(readOnly = true)
	public ParaCargaInicial paraCargaInicial(IntConsumer aoTerminarLoja) {
		LocalDate hoje = LocalDate.now();
		LocalDate inicio = inicioCargaInicial(hoje);
		List<Loja> lojas = lojaRepository.findByAtivoTrueOrderByNome();
		List<LojaHistorico> historicos = new ArrayList<>();
		for (Loja l : lojas) {
			historicos.add(new LojaHistorico(loja(l),
					vendas(new FiltroAnalise(inicio, hoje, l.getId(), null), LIMITE_RANKING_CARGA)));
			aoTerminarLoja.accept(historicos.size());
		}
		AnaliseClientesResponse clientes = analiseClientes.analisar(new FiltroAnalise(inicio, hoje, null, null));
		return new ParaCargaInicial(hoje, empresa(), historicos, clientes(clientes), identificacao(clientes));
	}

	public static LocalDate inicioCargaInicial(LocalDate hoje) {
		return hoje.minusMonths(MESES_CARGA_INICIAL - 1L).withDayOfMonth(1);
	}

	/** Quantas lojas ativas a carga inicial vai percorrer. */
	@Transactional(readOnly = true)
	public int quantidadeLojasAtivas() {
		return lojaRepository.findByAtivoTrueOrderByNome().size();
	}

	/** RN15: vendas válidas da loja nos últimos 12 meses comparadas com o mínimo configurado. */
	@Transactional(readOnly = true)
	public Confianca confianca(Long lojaId) {
		long vendas = analiseVendas.resumo(new FiltroAnalise(null, null, lojaId, null)).vendas();
		int minimo = configuracaoService.obter().getMinimoVendasAnalise();
		return new Confianca(vendas, minimo, vendas < minimo);
	}

	/** Termos proibidos da marca (RF10), usados no prompt e na validação da resposta (RN21). */
	@Transactional(readOnly = true)
	public List<String> termosProibidos() {
		return empresaService.consultar()
				.map(e -> e.termosProibidos().stream().map(TermoProibidoResponse::termo).toList())
				.orElse(List.of());
	}

	private Loja obterLoja(Long lojaId) {
		return lojaRepository.findById(lojaId)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Loja não encontrada."));
	}

	private Empresa empresa() {
		return empresaService.consultar().map(MontadorContexto::empresa)
				.orElse(new Empresa("(dados da empresa ainda não cadastrados)", null, null, null, null, null, null,
						List.of(), List.of(), List.of()));
	}

	private static Empresa empresa(EmpresaResponse e) {
		return new Empresa(e.nome(), e.segmento(), e.descricao(), e.publicoAlvo(), e.slogan(),
				e.tomVoz() == null ? null : e.tomVoz().name(), e.tomVozDescricao(),
				e.cores().stream().map(c -> c.papel().name() + " " + c.hex()).toList(),
				e.redesSociais().stream().map(r -> r.rede().name() + " " + r.link()).toList(),
				e.termosProibidos().stream().map(TermoProibidoResponse::termo).toList());
	}

	/** Endereço e horário só para loja física ou mista; plataformas só as ativas, para loja online ou mista. */
	private static DadosSlm.Loja loja(Loja l) {
		String endereco = null;
		if (l.getTipo().temEnderecoFisico()) {
			endereco = l.getLogradouro() + ", " + l.getNumero()
					+ (l.getComplemento() != null ? " " + l.getComplemento() : "")
					+ (l.getBairro() != null ? " – " + l.getBairro() : "")
					+ " – " + l.getCidade() + "/" + l.getUf();
		}
		List<String> plataformas = l.getPlataformas().stream()
				.filter(PlataformaOnline::isAtivo)
				.map(p -> p.getNome() + ": " + p.getLink())
				.toList();
		return new DadosSlm.Loja(l.getNome(), l.getTipo().name(), endereco,
				l.getTipo().temEnderecoFisico() ? l.getHorarioFuncionamento() : null, plataformas);
	}

	/** RF37 do filtro. Horas e formas de pagamento sem venda ficam de fora, para economizar contexto. */
	private Vendas vendas(FiltroAnalise filtro, int limiteRanking) {
		ResumoVendas resumo = analiseVendas.resumo(filtro);
		return new Vendas(filtro.dataInicio(), filtro.dataFim(), resumo.vendas(), resumo.quantidade(),
				resumo.receita(), resumo.ticketMedio(),
				ranking(analiseVendas.produtosMaisVendidos(filtro, limiteRanking)),
				ranking(analiseVendas.categoriasMaisVendidas(filtro, limiteRanking)),
				linhas(analiseVendas.porMes(filtro), false),
				linhas(analiseVendas.porDiaSemana(filtro), false),
				linhas(analiseVendas.porHora(filtro), true),
				linhas(analiseVendas.porFormaPagamento(filtro), true),
				analiseVendas.porLojaECanal(filtro).stream()
						.map(d -> new Linha(d.lojaNome() + " – " + rotuloCanal(d.canal().name()), d.vendas(), null,
								d.receita()))
						.toList());
	}

	private static List<Linha> ranking(List<RankingItem> itens) {
		return itens.stream().map(i -> new Linha(i.nome(), null, i.quantidade(), i.receita())).toList();
	}

	private static List<Linha> linhas(List<Indicador> indicadores, boolean soComVenda) {
		return indicadores.stream()
				.filter(i -> !soComVenda || i.vendas() > 0)
				.map(i -> new Linha(i.rotulo(), i.vendas(), i.quantidade(), i.receita()))
				.toList();
	}

	/** RF38: perfis com venda e os cruzamentos com categoria (os 3 itens mais vendidos de cada perfil). */
	private static Clientes clientes(AnaliseClientesResponse c) {
		return new Clientes(c.vendasDemografico(), c.vendasCidade(), linhas(c.generos(), true),
				linhas(c.faixasEtarias(), true), linhas(c.cidades(), true),
				cruzamentos(c.generoPorCategoria()), cruzamentos(c.faixaPorCategoria()));
	}

	private static List<Cruzamento> cruzamentos(List<CruzamentoPerfil> linhas) {
		Map<String, List<CruzamentoPerfil>> porPerfil = linhas.stream()
				.collect(Collectors.groupingBy(CruzamentoPerfil::perfilRotulo, LinkedHashMap::new,
						Collectors.toList()));
		return porPerfil.values().stream()
				.flatMap(itens -> itens.stream().limit(LIMITE_CRUZAMENTOS_POR_PERFIL))
				.map(l -> new Cruzamento(l.perfilRotulo(), l.itemNome(), l.quantidade()))
				.toList();
	}

	/** RF39: o percentual de vendas identificadas, para a SLM pesar menos o perfil quando ele for pouco confiável. */
	private static List<Identificacao> identificacao(AnaliseClientesResponse c) {
		return c.identificacao().stream()
				.map(MontadorContexto::identificacao)
				.toList();
	}

	private static Identificacao identificacao(PercentualIdentificadas p) {
		return new Identificacao(p.lojaNome(), rotuloCanal(p.canal().name()), p.vendas(),
				p.percentualDemografico(), p.percentualCidade());
	}

	/** RF45: a data e as categorias que mais venderam na mesma data do ano anterior. */
	private static DadosSlm.DataComemorativa dataComemorativa(OportunidadeResponse o) {
		if (o == null) {
			return null;
		}
		List<VariacaoCategoria> categorias = o.comparativo().categorias().stream()
				.sorted(Comparator.comparingLong(
						ComparativoCategoria::quantidadeJanela).reversed())
				.limit(LIMITE_CATEGORIAS_DATA)
				.map(c -> new VariacaoCategoria(c.categoria(), c.quantidadeJanela(), c.quantidadeEsperada(),
						c.variacaoQuantidade()))
				.toList();
		return new DadosSlm.DataComemorativa(o.ocorrencia().nome(), o.ocorrencia().data(), o.ocorrencia().diasAte(),
				o.comparativo().semHistorico(), categorias);
	}

	/**
	 * RF51: as últimas campanhas aprovadas ou publicadas, com a legenda que a IA gerou, a legenda que o usuário
	 * editou e o resultado medido (RF60), quando já existirem. Até a etapa 8 a lista vem vazia.
	 */
	private List<Exemplo> exemplos() {
		String sql = """
				select p.nome as produto, c.rede_social, c.formato, c.canal_alvo,
				       c.briefing ->> 'chamadaParaAcao' as chamada, g.legenda_gerada, c.legenda_final,
				       r.janela_dias, r.qtd_antes, r.qtd_depois, r.receita_antes, r.receita_depois
				from campanha c
				join produto p on p.id = c.produto_id
				left join campanha_geracao g on g.campanha_id = c.id and g.selecionada
				left join resultado_campanha r on r.campanha_id = c.id
				where c.status in ('APROVADA', 'PUBLICADA')
				order by c.aprovada_em desc
				limit :limite
				""";
		return jdbc.query(sql, new MapSqlParameterSource("limite", LIMITE_EXEMPLOS), (rs, linha) -> {
			String resultado = null;
			if (rs.getObject("janela_dias") != null) {
				resultado = "Unidades vendidas: %d nos %d dias antes da publicação e %d nos %d dias depois; receita: R$ %s → R$ %s"
						.formatted(rs.getInt("qtd_antes"), rs.getInt("janela_dias"), rs.getInt("qtd_depois"),
								rs.getInt("janela_dias"), rs.getBigDecimal("receita_antes"),
								rs.getBigDecimal("receita_depois"));
			}
			String gerada = rs.getString("legenda_gerada");
			String editada = rs.getString("legenda_final");
			return new Exemplo(rs.getString("produto"), rs.getString("rede_social"), rs.getString("formato"),
					rs.getString("canal_alvo"), rs.getString("chamada"), gerada,
					editada != null && !editada.equals(gerada) ? editada : null, resultado);
		});
	}

	private static String rotuloCanal(String canal) {
		return switch (canal) {
			case "BALCAO" -> "Balcão";
			case "ONLINE" -> "Online";
			default -> "Balcão e online";
		};
	}

}
