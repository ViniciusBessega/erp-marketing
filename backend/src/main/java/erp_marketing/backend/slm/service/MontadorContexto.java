package erp_marketing.backend.slm.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
import erp_marketing.backend.slm.service.DadosSlm.Empresa;
import erp_marketing.backend.slm.service.DadosSlm.Exemplo;
import erp_marketing.backend.slm.service.DadosSlm.LojaHistorico;
import erp_marketing.backend.slm.service.DadosSlm.ParaCampanha;
import erp_marketing.backend.slm.service.DadosSlm.ParaCargaInicial;
import erp_marketing.backend.slm.service.DadosSlm.Pedido;
import erp_marketing.backend.slm.service.DadosSlm.Vendas;
import erp_marketing.backend.slm.service.DadosSlm.VariacaoCategoria;

/**
 * Monta os dados que vão para a SLM (RF46–RF51) reaproveitando as análises das etapas anteriores:
 * RF37 (AnaliseVendasService), RF38 e RF39 (AnaliseClientesService), RF45 (oportunidade da data comemorativa).
 * As listas são cortadas e escritas como textos curtos: em CPU, cada token enviado custa tempo de leitura ao
 * modelo (~20 tokens por segundo num processador de 4 núcleos).
 * <p>
 * Nada aqui lê a tabela cliente diretamente nem devolve dado pessoal (RN13): as análises já vêm agregadas.
 */
@Service
public class MontadorContexto {

	private static final int LIMITE_RANKING = 5;
	private static final int LIMITE_HORARIOS = 5;
	private static final int LIMITE_CIDADES = 5;
	private static final int LIMITE_CRUZAMENTOS_POR_PERFIL = 2;
	private static final int LIMITE_CATEGORIAS_DATA = 5;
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
		return paraCampanha(lojaId, pedido, candidatos, oportunidade, null);
	}

	/**
	 * Igual ao anterior, mas sem as campanhas do produto informado entre os exemplos (RF51). A comparação de
	 * modelos usa isto para o modelo não receber pronta a campanha já aprovada do mesmo produto que está sendo
	 * avaliado (ele poderia só copiar a resposta, em vez de produzir uma nova).
	 *
	 * @param produtoForaDosExemplos produto cujas campanhas não entram nos exemplos; nulo = todas entram
	 */
	@Transactional(readOnly = true)
	public ParaCampanha paraCampanha(Long lojaId, Pedido pedido, List<Candidato> candidatos,
			OportunidadeResponse oportunidade, Long produtoForaDosExemplos) {
		FiltroAnalise filtro = new FiltroAnalise(null, null, lojaId, null);
		AnaliseClientesResponse clientes = analiseClientes.analisar(filtro);
		return new ParaCampanha(LocalDate.now(), empresa(), loja(obterLoja(lojaId)), confianca(lojaId),
				vendas(filtro), clientes(clientes), identificacao(clientes), exemplos(produtoForaDosExemplos),
				dataComemorativa(oportunidade), candidatos, pedido);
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
			historicos.add(new LojaHistorico(loja(l), vendas(new FiltroAnalise(inicio, hoje, l.getId(), null))));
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

	/**
	 * Endereço e horário só para loja física ou mista; plataformas só as ativas, para loja online ou mista. Também
	 * usado no prompt da IA externa, para a chamada para ação da legenda (RN02).
	 */
	public static DadosSlm.Loja loja(Loja l) {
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

	/**
	 * RF37 do filtro, em textos curtos. Ficam de fora, para economizar contexto: os meses antes da primeira
	 * venda, as horas e formas de pagamento sem venda e as horas que não estão entre as que mais vendem.
	 */
	private Vendas vendas(FiltroAnalise filtro) {
		ResumoVendas resumo = analiseVendas.resumo(filtro);
		List<Indicador> meses = analiseVendas.porMes(filtro).stream()
				.dropWhile(m -> m.vendas() == 0)
				.toList();
		List<Indicador> horarios = analiseVendas.porHora(filtro).stream()
				.filter(h -> h.vendas() > 0)
				.sorted(Comparator.comparingLong(Indicador::vendas).reversed())
				.limit(LIMITE_HORARIOS)
				.toList();
		return new Vendas(filtro.dataInicio(), filtro.dataFim(), resumo.vendas(), resumo.quantidade(),
				reais(resumo.receita()), resumo.ticketMedio(),
				ranking(analiseVendas.produtosMaisVendidos(filtro, LIMITE_RANKING)),
				ranking(analiseVendas.categoriasMaisVendidas(filtro, LIMITE_RANKING)),
				meses.stream().map(m -> texto(m.rotulo(), m.vendas(), null, m.receita())).toList(),
				analiseVendas.porDiaSemana(filtro).stream()
						.map(d -> texto(d.rotulo(), d.vendas(), null, d.receita())).toList(),
				horarios.stream().map(h -> texto(h.rotulo(), h.vendas(), null, null)).toList(),
				analiseVendas.porFormaPagamento(filtro).stream()
						.filter(f -> f.vendas() > 0)
						.map(f -> texto(f.rotulo(), f.vendas(), null, null)).toList(),
				analiseVendas.porLojaECanal(filtro).stream()
						.map(d -> texto(d.lojaNome() + " – " + rotuloCanal(d.canal().name()), d.vendas(), null,
								d.receita()))
						.toList());
	}

	/** "Mousepad gamer: 9 un., R$ 620". */
	private static List<String> ranking(List<RankingItem> itens) {
		return itens.stream().map(i -> texto(i.nome(), null, i.quantidade(), i.receita())).toList();
	}

	/**
	 * Uma linha de agregado como texto curto: "Sexta: 21 vendas, R$ 39445". A receita vai sem centavos e sem
	 * separador de milhar (o ponto confundiria o modelo com a vírgula decimal).
	 */
	static String texto(String rotulo, Long vendas, Long unidades, BigDecimal receita) {
		List<String> partes = new ArrayList<>();
		if (vendas != null) {
			partes.add(vendas + (vendas == 1 ? " venda" : " vendas"));
		}
		if (unidades != null) {
			partes.add(unidades + " un.");
		}
		if (receita != null) {
			partes.add("R$ " + reais(receita).toPlainString());
		}
		return rotulo + ": " + String.join(", ", partes);
	}

	private static BigDecimal reais(BigDecimal valor) {
		return valor == null ? null : valor.setScale(0, RoundingMode.HALF_UP);
	}

	/** RF38: perfis com venda e as categorias que cada perfil mais compra. */
	private static Clientes clientes(AnaliseClientesResponse c) {
		return new Clientes(c.vendasDemografico(), c.vendasCidade(), perfis(c.generos()),
				perfis(c.faixasEtarias()), perfis(c.cidades()).stream().limit(LIMITE_CIDADES).toList(),
				cruzamentos(c.generoPorCategoria()), cruzamentos(c.faixaPorCategoria()));
	}

	/** "Feminino: 16 vendas" (só os perfis com venda). */
	private static List<String> perfis(List<Indicador> indicadores) {
		return indicadores.stream()
				.filter(i -> i.vendas() > 0)
				.map(i -> texto(i.rotulo(), i.vendas(), null, null))
				.toList();
	}

	/** Um texto por perfil: "45–54: Desktops (12 un.), Periféricos Gamer (8 un.)". */
	private static List<String> cruzamentos(List<CruzamentoPerfil> linhas) {
		Map<String, List<CruzamentoPerfil>> porPerfil = linhas.stream()
				.collect(Collectors.groupingBy(CruzamentoPerfil::perfilRotulo, LinkedHashMap::new,
						Collectors.toList()));
		return porPerfil.entrySet().stream()
				.map(e -> e.getKey() + ": " + e.getValue().stream()
						.limit(LIMITE_CRUZAMENTOS_POR_PERFIL)
						.map(l -> l.itemNome() + " (" + l.quantidade() + " un.)")
						.collect(Collectors.joining(", ")))
				.toList();
	}

	/** RF39: o percentual de vendas identificadas, para a SLM pesar menos o perfil quando ele for pouco confiável. */
	private static List<String> identificacao(AnaliseClientesResponse c) {
		return c.identificacao().stream()
				.map(MontadorContexto::identificacao)
				.toList();
	}

	/** "Loja Centro – Balcão: 120 vendas; 55.8% com gênero e idade; 67.5% com cidade". */
	private static String identificacao(PercentualIdentificadas p) {
		String canal = p.canal() == null ? "todos os canais" : rotuloCanal(p.canal().name());
		return p.lojaNome() + " – " + canal + ": " + p.vendas() + " vendas; " + p.percentualDemografico()
				+ "% com gênero e idade; " + p.percentualCidade() + "% com cidade";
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
	 * editou e o resultado medido (RF60), quando já existir. Com produtoFora, as campanhas desse produto ficam de
	 * fora (comparação de modelos).
	 */
	private List<Exemplo> exemplos(Long produtoFora) {
		String sql = """
				select p.nome as produto, c.rede_social, c.formato, c.canal_alvo,
				       c.briefing ->> 'chamadaParaAcao' as chamada, g.legenda_gerada, c.legenda_final,
				       r.janela_dias, r.qtd_antes, r.qtd_depois, r.receita_antes, r.receita_depois
				from campanha c
				join produto p on p.id = c.produto_id
				left join campanha_geracao g on g.campanha_id = c.id and g.selecionada
				left join resultado_campanha r on r.campanha_id = c.id
				where c.status in ('APROVADA', 'PUBLICADA')
				%s
				order by c.aprovada_em desc
				limit :limite
				""".formatted(produtoFora == null ? "" : "and c.produto_id <> :produtoFora");
		MapSqlParameterSource parametros = new MapSqlParameterSource("limite", LIMITE_EXEMPLOS)
				.addValue("produtoFora", produtoFora);
		return jdbc.query(sql, parametros, (rs, linha) -> {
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
