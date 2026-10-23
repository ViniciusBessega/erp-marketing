package erp_marketing.backend.campanha.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import erp_marketing.backend.campanha.dto.ResultadoCampanhaResponse;
import erp_marketing.backend.campanha.dto.ResultadoCampanhaResponse.VendasCanal;
import erp_marketing.backend.campanha.entity.Campanha;
import erp_marketing.backend.campanha.entity.ResultadoCampanha;
import erp_marketing.backend.catalogo.entity.Produto;
import erp_marketing.backend.loja.entity.TipoLoja;
import erp_marketing.backend.venda.entity.CanalVenda;

/**
 * As contas do resultado da campanha (RF60, RN27), em consultas agregadas sobre venda + item_venda (sem
 * vendas canceladas, RN07) e sobre o histórico de estoque. Nada daqui é gravado, a não ser os totais que o
 * ResultadoCampanhaService guarda em resultado_campanha.
 * <p>
 * A janela é pela hora exata da publicação: antes = [publicação − N dias, publicação) e depois =
 * [publicação, publicação + N dias). Conta as vendas de todos os canais da loja-alvo, porque o estoque e o
 * preço são os mesmos em todos eles (RN17, RN26); a divisão por canal mostra de onde a venda veio.
 */
@Component
public class MedidorResultado {

	private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
	private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

	private final NamedParameterJdbcTemplate jdbc;

	public MedidorResultado(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** Os dois períodos comparados. */
	public record Janela(LocalDateTime inicioAntes, LocalDateTime publicadaEm, LocalDateTime fimDepois) {

		public static Janela de(LocalDateTime publicadaEm, int dias) {
			return new Janela(publicadaEm.minusDays(dias), publicadaEm, publicadaEm.plusDays(dias));
		}

	}

	/** Totais dos dois períodos, somando todos os canais. */
	public record Totais(int qtdAntes, int qtdDepois, BigDecimal receitaAntes, BigDecimal receitaDepois) {
	}

	// ------------------------------------------------------------------ vendas

	/**
	 * Vendas do produto principal na loja-alvo, separadas por canal. Sempre traz os canais que o tipo da loja
	 * permite (RN16), mesmo sem venda, para a tela mostrar o zero.
	 */
	public List<VendasCanal> vendasPorCanal(Campanha c, Janela janela) {
		String sql = """
				select v.canal,
				       coalesce(sum(i.quantidade) filter (where v.data_hora < :publicacao), 0) as qtd_antes,
				       coalesce(sum(i.quantidade) filter (where v.data_hora >= :publicacao), 0) as qtd_depois,
				       coalesce(sum(i.quantidade * i.preco_unitario - i.desconto)
				                filter (where v.data_hora < :publicacao), 0) as receita_antes,
				       coalesce(sum(i.quantidade * i.preco_unitario - i.desconto)
				                filter (where v.data_hora >= :publicacao), 0) as receita_depois
				from venda v
				join item_venda i on i.venda_id = v.id
				where v.loja_id = :loja and i.produto_id = :produto and v.status <> 'CANCELADA'
				  and v.data_hora >= :inicio and v.data_hora < :fim
				group by v.canal
				""";
		MapSqlParameterSource parametros = new MapSqlParameterSource()
				.addValue("loja", c.getLoja().getId())
				.addValue("produto", c.getProduto().getId())
				.addValue("inicio", janela.inicioAntes())
				.addValue("publicacao", janela.publicadaEm())
				.addValue("fim", janela.fimDepois());

		// EnumMap mantém a ordem do enum: balcão antes de online
		Map<CanalVenda, VendasCanal> porCanal = new EnumMap<>(CanalVenda.class);
		for (CanalVenda canal : canaisDaLoja(c.getLoja().getTipo())) {
			porCanal.put(canal, new VendasCanal(canal, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO));
		}
		jdbc.query(sql, parametros, rs -> {
			CanalVenda canal = CanalVenda.valueOf(rs.getString("canal"));
			porCanal.put(canal, new VendasCanal(canal, rs.getInt("qtd_antes"), rs.getInt("qtd_depois"),
					rs.getBigDecimal("receita_antes"), rs.getBigDecimal("receita_depois")));
		});
		return List.copyOf(porCanal.values());
	}

	public static Totais somar(List<VendasCanal> porCanal) {
		int qtdAntes = 0;
		int qtdDepois = 0;
		BigDecimal receitaAntes = BigDecimal.ZERO;
		BigDecimal receitaDepois = BigDecimal.ZERO;
		for (VendasCanal v : porCanal) {
			qtdAntes += v.qtdAntes();
			qtdDepois += v.qtdDepois();
			receitaAntes = receitaAntes.add(v.receitaAntes());
			receitaDepois = receitaDepois.add(v.receitaDepois());
		}
		return new Totais(qtdAntes, qtdDepois, receitaAntes.setScale(2), receitaDepois.setScale(2));
	}

	private static List<CanalVenda> canaisDaLoja(TipoLoja tipo) {
		return switch (tipo) {
			case FISICA -> List.of(CanalVenda.BALCAO);
			case ONLINE -> List.of(CanalVenda.ONLINE);
			case MISTA -> List.of(CanalVenda.BALCAO, CanalVenda.ONLINE);
		};
	}

	/**
	 * Variação percentual de depois sobre antes, com uma casa. Sem vendas antes não há base para comparar:
	 * devolve nulo (a tela mostra "sem vendas antes").
	 */
	public static BigDecimal variacao(BigDecimal antes, BigDecimal depois) {
		if (antes.signum() == 0) {
			return null;
		}
		return depois.subtract(antes).multiply(BigDecimal.valueOf(100)).divide(antes, 1, RoundingMode.HALF_UP);
	}

	// ------------------------------------------------------------------ resposta

	/** Monta a resposta com os totais gravados, a divisão por canal e os avisos calculados agora. */
	public ResultadoCampanhaResponse resposta(ResultadoCampanha r) {
		Campanha c = r.getCampanha();
		Janela janela = Janela.de(c.getPublicadaEm(), r.getJanelaDias());
		List<VendasCanal> porCanal = vendasPorCanal(c, janela);
		Totais agora = somar(porCanal);
		boolean desatualizado = agora.qtdAntes() != r.getQtdAntes() || agora.qtdDepois() != r.getQtdDepois()
				|| agora.receitaAntes().compareTo(r.getReceitaAntes()) != 0
				|| agora.receitaDepois().compareTo(r.getReceitaDepois()) != 0;
		return new ResultadoCampanhaResponse(r.getJanelaDias(), janela.inicioAntes(), janela.publicadaEm(),
				janela.fimDepois(), r.getQtdAntes(), r.getQtdDepois(), r.getReceitaAntes(), r.getReceitaDepois(),
				variacao(BigDecimal.valueOf(r.getQtdAntes()), BigDecimal.valueOf(r.getQtdDepois())),
				variacao(r.getReceitaAntes(), r.getReceitaDepois()), r.getCalculadoEm(), porCanal,
				avisos(c, janela), desatualizado);
	}

	// ------------------------------------------------------------------ avisos (RN27)

	/**
	 * RN27: o resultado indica associação, não causalidade. Estes avisos apontam, com os dados do próprio ERP,
	 * outros fatores do período que podem explicar a variação.
	 */
	public List<String> avisos(Campanha c, Janela janela) {
		List<String> avisos = new ArrayList<>();
		avisos.addAll(campanhasSobrepostas(c, janela));
		String promocao = promocaoEmUmSoPeriodo(c.getProduto(), janela);
		if (promocao != null) {
			avisos.add(promocao);
		}
		String saldo = saldoZerado(c, janela);
		if (saldo != null) {
			avisos.add(saldo);
		}
		return avisos;
	}

	/** Outra campanha publicada do mesmo produto, na mesma loja, dentro do período medido. */
	List<String> campanhasSobrepostas(Campanha c, Janela janela) {
		String sql = """
				select id, publicada_em from campanha
				where produto_id = :produto and loja_id = :loja and status = 'PUBLICADA' and id <> :id
				  and publicada_em >= :inicio and publicada_em < :fim
				order by publicada_em
				""";
		MapSqlParameterSource parametros = new MapSqlParameterSource()
				.addValue("produto", c.getProduto().getId())
				.addValue("loja", c.getLoja().getId())
				.addValue("id", c.getId())
				.addValue("inicio", janela.inicioAntes())
				.addValue("fim", janela.fimDepois());
		return jdbc.query(sql, parametros, (rs, linha) -> "A campanha nº " + rs.getLong("id")
				+ ", do mesmo produto nesta loja, foi publicada em "
				+ rs.getTimestamp("publicada_em").toLocalDateTime().format(DATA_HORA)
				+ ", dentro do período medido: parte das vendas pode ter vindo dela.");
	}

	/**
	 * A promoção do produto valeu em só um dos dois períodos: a diferença de preço pode explicar parte da
	 * variação. O sistema guarda uma promoção por vez no produto (a atual); uma promoção substituída depois
	 * não aparece aqui.
	 */
	static String promocaoEmUmSoPeriodo(Produto p, Janela janela) {
		if (p.getPromocaoInicio() == null) {
			return null;
		}
		// Períodos em dias: o fim de cada um é exclusivo, então o último dia é o do instante anterior
		boolean antes = promocaoNoPeriodo(p, janela.inicioAntes().toLocalDate(),
				janela.publicadaEm().minusNanos(1).toLocalDate());
		boolean depois = promocaoNoPeriodo(p, janela.publicadaEm().toLocalDate(),
				janela.fimDepois().minusNanos(1).toLocalDate());
		if (antes == depois) {
			return null;
		}
		return "O produto esteve em promoção (" + reais(p.getPrecoPromocional()) + ", de "
				+ p.getPromocaoInicio().format(DATA) + " a " + p.getPromocaoFim().format(DATA) + ") só no período "
				+ (depois ? "depois" : "antes") + " da publicação: a diferença de preço pode explicar parte da variação.";
	}

	private static boolean promocaoNoPeriodo(Produto p, LocalDate primeiroDia, LocalDate ultimoDia) {
		return !p.getPromocaoInicio().isAfter(ultimoDia) && !p.getPromocaoFim().isBefore(primeiroDia);
	}

	/**
	 * O produto ficou sem saldo na loja-alvo em algum momento da janela: faltou produto para vender. O saldo
	 * de cada momento é reconstruído do saldo atual voltando pelas movimentações (saldo no início da janela =
	 * saldo atual − tudo o que entrou e saiu desde então).
	 */
	String saldoZerado(Campanha c, Janela janela) {
		MapSqlParameterSource parametros = new MapSqlParameterSource()
				.addValue("produto", c.getProduto().getId())
				.addValue("loja", c.getLoja().getId())
				.addValue("inicio", janela.inicioAntes());
		List<Integer> saldoAtual = jdbc.queryForList(
				"select quantidade from estoque where produto_id = :produto and loja_id = :loja", parametros,
				Integer.class);
		if (saldoAtual.isEmpty()) {
			return "O produto não tem estoque registrado nesta loja: não havia saldo para vender no período medido.";
		}
		record Movimento(LocalDateTime dataHora, int quantidade) {
		}
		List<Movimento> movimentos = jdbc.query("""
				select data_hora, quantidade from movimentacao_estoque
				where produto_id = :produto and loja_id = :loja and data_hora >= :inicio
				order by data_hora, id
				""", parametros, (rs, linha) -> new Movimento(rs.getTimestamp("data_hora").toLocalDateTime(),
				rs.getInt("quantidade")));

		int saldo = saldoAtual.getFirst() - movimentos.stream().mapToInt(Movimento::quantidade).sum();
		boolean zerouAntes = saldo <= 0;
		LocalDateTime primeiroZero = zerouAntes ? janela.inicioAntes() : null;
		boolean zerouDepois = false;
		boolean publicacaoConferida = false;
		for (Movimento m : movimentos) {
			if (!m.dataHora().isBefore(janela.fimDepois())) {
				break;
			}
			// Ao passar da publicação, o saldo que vinha de antes vale no começo do período depois
			if (!publicacaoConferida && !m.dataHora().isBefore(janela.publicadaEm())) {
				publicacaoConferida = true;
				if (saldo <= 0) {
					zerouDepois = true;
				}
			}
			saldo += m.quantidade();
			if (saldo <= 0) {
				if (primeiroZero == null) {
					primeiroZero = m.dataHora();
				}
				if (m.dataHora().isBefore(janela.publicadaEm())) {
					zerouAntes = true;
				} else {
					zerouDepois = true;
				}
			}
		}
		// Sem movimento depois da publicação, o saldo do fim do período antes vale o período depois inteiro
		if (!publicacaoConferida && saldo <= 0) {
			zerouDepois = true;
		}
		if (!zerouAntes && !zerouDepois) {
			return null;
		}
		String periodo = zerouAntes && zerouDepois ? "nos dois períodos"
				: zerouAntes ? "no período antes da publicação" : "no período depois da publicação";
		return "O produto ficou sem saldo nesta loja " + periodo + " (a primeira vez em "
				+ primeiroZero.format(DATA_HORA) + "): faltou produto para vender, e isso reduz as vendas medidas.";
	}

	private static String reais(BigDecimal valor) {
		return NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(valor);
	}

}
